#!/usr/bin/env python3
#
# Copyright (c) 2026 GRNET
#
# Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
# Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
# except in compliance with the Licence.
#
# You may obtain a copy of the Licence at:
# https://joinup.ec.europa.eu/software/page/eupl
#
# Unless required by applicable law or agreed to in writing, software distributed under
# the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
# ANY KIND, either express or implied. See the Licence for the specific language
# governing permissions and limitations under the Licence.
#
"""Does this CI run need the Gradle build (APK and unit tests)?

Runs in .github/workflows/grnetlab-ci.yml before the build. When every changed file is one
the app build never reads (NO_BUILD below: documentation, the guard and its tests, the session
hooks, the other workflows), the job skips Gradle and still passes, so the required check
build-and-test reports and the PR opener (which starts with this workflow) still runs. Any
doubt means a build: another event, a push outside feat/, a git error, an empty or too large
diff.

What is compared:
- pull_request: the pull request's base commit ... its head (merge base);
- push to feat/*: the default branch ... the pushed commit (the whole branch);
- push to grnetlab/* (a merge) and anything else (workflow_dispatch): always a build, so the
  release branch's tip is always built and keeps its APK (a skipped run there could hide an
  earlier merge whose run was cancelled or failed).

Environment: EVENT, HEAD_SHA, PR_BASE_SHA, REF_NAME, DEFAULT_BRANCH, optional
GITHUB_OUTPUT (gets build=true or build=false). Prints the reason; exit code 0.
"""

from __future__ import annotations

import os
import re
import subprocess
import sys

# Paths the app build never reads. Kotlin tests, Gradle files, grnetlab/ci/ and
# grnetlab-ci.yml itself are not here: a change to them builds.
NO_BUILD_SUFFIXES = (".md",)  # Markdown anywhere except under a src/ folder (assets, res)
NO_BUILD_PREFIXES = (
    "grnetlab/docs/",     # design notes, ADRs
    "grnetlab/quality/",  # detekt's configuration (guard-pr)
    ".claude/",           # session hooks, the reviewer agent and their tests (guard-pr)
)
# The guard, the PR opener, detekt.sh and their Python tests (guard-pr): only these kinds of
# file, so that a helper of another kind the build might call from there still builds.
TOOLS_PREFIX, TOOLS_SUFFIXES = "grnetlab/tools/", (".py", ".sh", ".md")
NO_BUILD_FILES = (
    "grnetlab/upstream-paths.toml",
    ".github/workflows/grnetlab-guard.yml",
    ".github/workflows/grnetlab-guard-base.yml",
    ".github/workflows/grnetlab-open-pr.yml",
    ".pre-commit-config.yaml",
    ".secrets.baseline",
    ".devbox",
    ".gitignore",
    "grnetlab/.gitignore",
)
MAX_FILES = 2000
SHA_RE = re.compile(r"^[0-9a-f]{40}$")


def needs_build(path: str) -> bool:
    in_src = path.startswith("src/") or "/src/" in path
    if path.endswith(NO_BUILD_SUFFIXES) and not in_src:
        return False
    if path.startswith(TOOLS_PREFIX) and path.endswith(TOOLS_SUFFIXES):
        return False
    return not (path.startswith(NO_BUILD_PREFIXES) or path in NO_BUILD_FILES)


def changed_files(spec: str) -> list[str] | None:
    """Files changed in a git range ("a...b" or "a..b"); None when git fails."""
    try:
        result = subprocess.run(["git", "diff", "--name-only", "--no-renames", spec, "--"],
                                capture_output=True, text=True, timeout=120)
    except (OSError, subprocess.TimeoutExpired):
        return None
    if result.returncode != 0:
        return None
    return [line for line in result.stdout.splitlines() if line]


def range_of(env: dict) -> tuple[str | None, str]:
    """The git range to compare, or (None, why a build is needed anyway)."""
    event, head = env.get("EVENT", ""), env.get("HEAD_SHA", "")
    if not SHA_RE.match(head):
        return None, f"no valid head commit ({head!r})"
    if event == "pull_request":
        base = env.get("PR_BASE_SHA", "")
        return (f"{base}...{head}", "") if SHA_RE.match(base) else (None, "no valid PR base")
    if event == "push":
        ref = env.get("REF_NAME", "")
        if not ref.startswith("feat/"):
            return None, f"a push to {ref!r} always builds"
        default = env.get("DEFAULT_BRANCH", "")
        if not re.fullmatch(r"grnetlab/[0-9.]+", default):
            return None, f"unexpected default branch {default!r}"
        return f"origin/{default}...{head}", ""
    return None, f"event {event!r} always builds"


def decide(env: dict, files_of=None) -> tuple[bool, str]:
    spec, why = range_of(env)
    if spec is None:
        return True, why
    files = (files_of or changed_files)(spec)
    if files is None:
        return True, f"git could not compare {spec}"
    if not files:
        return True, f"no changed files in {spec}"
    if len(files) > MAX_FILES:
        return True, f"{len(files)} changed files"
    build = [f for f in files if needs_build(f)]
    if build:
        return True, f"{len(build)} of {len(files)} changed files need the build, e.g. {build[0]}"
    return False, f"all {len(files)} changed files are outside the app build ({spec})"


def main() -> int:
    if sys.argv[1:]:
        print(__doc__)
        return 2
    build, why = decide(dict(os.environ))
    print(("Build: " if build else "No build: ") + why)
    out = os.environ.get("GITHUB_OUTPUT")
    if out:
        with open(out, "a", encoding="utf-8") as f:
            f.write(f"build={'true' if build else 'false'}\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
