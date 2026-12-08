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
"""The guard: checks a change against the fork's rules (grnetlab/docs/ARCHITECTURE.md).

It reads only git objects (commits, trees, diffs), grnetlab/upstream-paths.toml and
grnetlab/upstream-base.toml as found in the change itself, so it can check a pull request
without running any of its code. Only G7 reads the working tree, and only when HEAD is the
commit checked out.

Each check prints one line: PASS, FAIL, WAIT (only the maintainer may merge it, with the
ruleset's bypass) or SKIP (did not run; never counts as PASS). Exit code 1 if any check FAILs,
or WAITs with --ci: in CI a WAIT fails the required check, so such a change does not merge by
itself, auto-merge included (see ADR-0003, Consequences).
"""

from __future__ import annotations

import argparse
import fnmatch
import os
import re
import shutil
import subprocess
import sys
import tomllib
from dataclasses import dataclass, field

PATHS_FILE = "grnetlab/upstream-paths.toml"
BASE_FILE = "grnetlab/upstream-base.toml"  # base_tag, base_commit_id: changed only by a port
BYPASS = "the maintainer merges it (ruleset bypass)"

PREFIXES = ("hook", "build", "platform", "profile", "trust", "setup", "brand", "guard", "ci",
            "port", "docs", "meta")
SUBJECT_RE = re.compile(r"^(?:(?:fixup|squash|amend)! )?(" + "|".join(PREFIXES) + r"): \S")
PATCH_RE = re.compile(r"^Patch: ([a-z0-9]+(?:-[a-z0-9]+)*)$", re.M)
HOOK_RE = re.compile(r"^Hook: (H\d+)$", re.M)
UPSTREAM_STATUS_RE = re.compile(r"^Upstream-Status: \S", re.M)

# Paths whose change is a change to the checks (G8 kind 1, G3): the guard and its tools, CI's
# build switches, our build rules (the build logic and the settings script that includes it).
CHECK_FILES = (
    "grnetlab/tools/**",
    "grnetlab/quality/**",
    "grnetlab/ci/**",
    "grnetlab/build-logic/**",
    "grnetlab/gradle/settings.gradle.kts",
    PATHS_FILE,
    BASE_FILE,
    ".github/workflows/**",
    ".claude/**",
    "CLAUDE.md",
    ".pre-commit-config.yaml",
    ".secrets.baseline",
)

# Added lines that weaken a check (G3).
WEAKENING = (
    ("@Suppress", re.compile(r"@(?:[a-z]+:)?Suppress(?:Lint|Warnings)?\b")),
    ("@Ignore/@Disabled", re.compile(r"@(?:Ignore|Disabled)\b")),
    ("ktlint-disable", re.compile(r"ktlint-disable")),
    ("noinspection", re.compile(r"noinspection")),
    ("tools:ignore", re.compile(r"tools:ignore")),
    ("pragma: allowlist", re.compile(r"pragma: allowlist")),
    ("continue-on-error", re.compile(r"continue-on-error:\s*true")),
    ("|| true", re.compile(r"\|\|\s*true\b")),
)
# Added lines in Gradle files (build scripts, gradle.properties, our build logic) that turn off
# a check of the build: compiler warnings as errors, test or lint failures, a Kover rule (any
# change to a bound counts: lowered or not, the maintainer reads it).
GRADLE_WEAKENING = (
    ("warnings as errors off", re.compile(
        r"\b(?:allWarningsAsErrors|warningsAsErrors)\b\s*(?:=|\.set\(|\()\s*false")),
    ("warnings suppressed", re.compile(
        r"\bsuppressWarnings\b\s*(?:=|\.set\(|\()\s*true|-nowarn\b|-Xsuppress-warning"
        r"|-Xwarning-level=\S*:disabled")),
    ("a task turned off", re.compile(r"\b(?:enabled|isEnabled)\s*(?:=|\.set\()\s*false|\bonlyIf\b")),
    ("an exclusion", re.compile(r"\bexcludeTestsMatching\b|\bexclude\s*\(|\bexcludes\s*[.{(+]")),
    ("ignoreFailures", re.compile(r"\b(?:is)?[iI]gnoreFailures\b")),
    ("abortOnError off", re.compile(r"\b(?:is)?[aA]bortOnError\b\s*(?:=|\.set\(|\()\s*false")),
    ("a Kover rule", re.compile(
        r"\b(?:minBound|maxBound|minValue|maxValue|warningInsteadOfFailure|disabledForAll)\b")),
)
GRADLE_FILE = re.compile(r"(\.gradle(\.kts)?|(^|/)gradle\.properties)$|^grnetlab/build-logic/")
BASELINE_FILE = re.compile(r"(^|/)[^/]*baseline[^/]*\.(xml|json|txt)$", re.I)

# Calls not allowed in our main code (G5).
FORBIDDEN = (
    ("runBlocking", re.compile(r"\brunBlocking\b")),
    ("GlobalScope", re.compile(r"\bGlobalScope\b")),
    ("KoinComponent", re.compile(r"\bKoinComponent\b")),
    ("inject()", re.compile(r"\bby\s+inject\b|\binject<")),
    ("KoinPlatform", re.compile(r"\bKoinPlatform\b|\bGlobalContext\b")),
)

HEADER_COPYRIGHT = re.compile(r"Copyright \(c\) 20\d\d GRNET")
HEADER_LICENCE = re.compile(r"Licensed under the EUPL, Version 1\.2")
PACKAGE_RE = re.compile(r"^package\s+gr\.grnet\.eudiwallet(\.|\s|$)", re.M)
TEST_DIR_RE = re.compile(r"/src/(test|androidTest)[^/]*/")
# Upstream's screen code: the packages of its *-feature modules (A2).
UPSTREAM_SCREENS_RE = re.compile(r"\beu\.europa\.ec\.[a-z]*feature\b")
COORDINATE_RE = re.compile(r"[\"'][\w.\-]+:[\w.\-]+:[\w.\-+]+[\"']")


class GuardError(Exception):
    pass


RELEASE_TAG_GLOB = "Wallet/Demo_Version=*"  # upstream's release tags


def git(*args: str, check: bool = True) -> str:
    result = subprocess.run(["git", *args], capture_output=True, text=True)
    if check and result.returncode != 0:
        raise GuardError(f"git {' '.join(args)}: {result.stderr.strip()}")
    return result.stdout


def glob_to_re(pattern: str) -> re.Pattern[str]:
    out, i = "", 0
    while i < len(pattern):
        if pattern.startswith("**", i):
            out, i = out + ".*", i + 2
        elif pattern[i] == "*":
            out, i = out + "[^/]*", i + 1
        elif pattern[i] == "?":
            out, i = out + "[^/]", i + 1
        else:
            out, i = out + re.escape(pattern[i]), i + 1
    return re.compile("^" + out + "$")


def matches(path: str, patterns) -> bool:
    return any(glob_to_re(p).match(path) for p in patterns)


@dataclass
class Result:
    check: str
    title: str
    status: str = "PASS"
    notes: list[str] = field(default_factory=list)

    def fail(self, note: str) -> None:
        self.status = "FAIL"
        self.notes.append(note)

    def skip(self, note: str) -> None:
        if self.status == "PASS":
            self.status = "SKIP"
        self.notes.append(note)


@dataclass
class Change:
    """The change under check: the PR range base..head, and the whole series since upstream."""

    base: str
    head: str
    config: dict
    upstream_base: str

    def commits(self) -> list[str]:
        return git("rev-list", "--reverse", f"{self.base}..{self.head}").split()

    def changed(self, since: str | None = None) -> list[tuple[str, str]]:
        """(status, path) changed between `since` (default: PR base) and head."""
        since = since or git("merge-base", self.base, self.head).strip()
        out = git("diff", "--no-renames", "--name-status", since, self.head)
        rows = []
        for line in out.splitlines():
            status, path = line.split("\t", 1)
            rows.append((status[0], path))
        return rows

    def added_lines(self, path: str) -> list[str]:
        since = git("merge-base", self.base, self.head).strip()
        out = git("diff", "--no-renames", "-U0", since, self.head, "--", path)
        return [l[1:] for l in out.splitlines() if l.startswith("+") and not l.startswith("+++")]

    def show(self, rev: str, path: str) -> str | None:
        result = subprocess.run(["git", "show", f"{rev}:{path}"], capture_output=True, text=True)
        return result.stdout if result.returncode == 0 else None

    def is_own(self, path: str) -> bool:
        return matches(path, self.config.get("own", {}).get("paths", []))


def load_config(head: str) -> dict:
    """upstream-paths.toml, with base_tag and base_commit_id from upstream-base.toml."""
    config = {}
    for name in (PATHS_FILE, BASE_FILE):
        text = subprocess.run(["git", "show", f"{head}:{name}"], capture_output=True, text=True)
        if text.returncode != 0:
            raise GuardError(f"{name} not found at {head}")
        try:
            data = tomllib.loads(text.stdout)
        except tomllib.TOMLDecodeError as e:
            raise GuardError(f"{name}: {e}") from e
        if name == BASE_FILE:
            data = {k: data[k] for k in ("base_tag", "base_commit_id") if k in data}
        elif "base_tag" in data or "base_commit_id" in data:
            raise GuardError(f"{PATHS_FILE}: base_tag and base_commit_id belong in {BASE_FILE}")
        config.update(data)
    return config


# --- G1: upstream files ------------------------------------------------------------------------


def check_g1(ch: Change) -> Result:
    r = Result("G1", "upstream files change only as upstream-paths.toml allows")
    base = ch.upstream_base
    if subprocess.run(["git", "merge-base", "--is-ancestor", base, ch.head]).returncode != 0:
        r.fail(f"base_commit_id {base[:12]} is not an ancestor of the change")
        return r
    tag = ch.config.get("base_tag")
    if tag:
        tag_commit = subprocess.run(["git", "rev-parse", "-q", "--verify", f"refs/tags/{tag}^{{commit}}"],
                                    capture_output=True, text=True).stdout.strip()
        if not tag_commit:
            r.notes.append(f"base_tag {tag} not in this clone; not compared with base_commit_id")
        elif tag_commit != base:
            r.fail(f"base_tag {tag} is {tag_commit[:12]}, not base_commit_id {base[:12]}")

    allowed = {}
    for kind in ("hook", "edit"):
        for entry in ch.config.get(kind, []):
            allowed.setdefault(entry["path"], []).append((kind, entry))
    for status, path in ch.changed(since=base):
        in_base = ch.show(base, path) is not None
        if ch.is_own(path):
            if in_base:
                r.fail(f"{path}: listed as ours but exists upstream")
            continue
        if path not in allowed:
            what = "new file outside our folders" if not in_base else "upstream file changed"
            r.fail(f"{path}: {what}, not listed as a hook or edit")
            continue
        for kind, entry in allowed[path]:
            check_budget(ch, r, path, kind, entry)
    check_hooks_in(ch, r)
    return r


def check_hooks_in(ch: Change, r: Result) -> None:
    """Each hook marked `in` keeps its marker in its file. A hook whose lines were all lost (a
    conflict resolved to upstream's side at a port, a revert) leaves its file unchanged, so the
    checks above never see it; this one does, for every hook alike."""
    for entry in ch.config.get("hook", []):
        if entry.get("status") != "in":
            continue
        name, path = entry["id"], entry["path"]
        text = ch.show(ch.head, path)
        if text is None:
            r.fail(f"{path}: {name} is marked in, but the file is missing")
        elif not re.search(rf"grnetlab:{re.escape(name)}\b", text):
            r.fail(f"{path}: {name} is marked in, but no line has its marker grnetlab:{name}: "
                   "its commit is not there yet (mark it planned until then), its lines were "
                   "lost (put them back), or upstream took the hook and the port retired it "
                   "(remove its entries from upstream-paths.toml)")


def check_budget(ch: Change, r: Result, path: str, kind: str, entry: dict) -> None:
    budget = int(entry.get("budget", 0))
    numstat = git("diff", "--no-renames", "--numstat", ch.upstream_base, ch.head, "--", path).split()
    used = int(numstat[0]) + int(numstat[1]) if numstat and numstat[0] != "-" else 0
    name = entry.get("id", kind)
    if used > budget:
        r.fail(f"{path}: {name} changes {used} lines, budget {budget}")
    if kind != "hook":
        return
    marker = f"grnetlab:{entry['id']}"
    diff = git("diff", "--no-renames", "-U0", ch.upstream_base, ch.head, "--", path)
    base_text = ch.show(ch.upstream_base, path) or ""
    base_lines = len(base_text.splitlines())
    blocks = []  # (first line, line count) of each block in the changed file
    for hunk in re.split(r"(?m)^(?=@@ )", diff):
        m = re.match(r"@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@", hunk)
        if not m:
            continue
        start, count = int(m.group(1)), int(m.group(2) or "1")
        blocks.append((int(m.group(3)), int(m.group(4) or "1")))
        if marker not in hunk:
            r.fail(f"{path}: a block of {name} lacks the marker {marker}")
        if count == 0 and start >= base_lines:
            r.fail(f"{path}: {name} adds lines at the end of the file")
        if count > 0:
            r.fail(f"{path}: {name} edits upstream lines (hooks only add lines)")
    check_anchor(ch, r, path, name, entry.get("anchor"), blocks)


ANCHOR_REACH = 2  # lines between a hook's anchor and the nearest line of one of its blocks


def check_anchor(ch: Change, r: Result, path: str, name: str, anchor: str | None,
                 blocks: list[tuple[int, int]]) -> None:
    """A changed hook file keeps its anchor as exactly one whole line, with a block of the hook
    next to it. A port where upstream moved or dropped the anchor fails here."""
    if not anchor or not blocks:
        return
    lines = (ch.show(ch.head, path) or "").splitlines()
    found = [n for n, line in enumerate(lines, 1) if line.strip() == anchor.strip()]
    if len(found) != 1:
        r.fail(f"{path}: the anchor of {name} ({anchor}) is on {len(found)} lines, not one")
        return
    at = found[0]
    if not any(first <= at + ANCHOR_REACH and first + count - 1 >= at - ANCHOR_REACH
               for first, count in blocks if count > 0):
        r.fail(f"{path}: no block of {name} is next to its anchor ({anchor}, line {at})")


# --- G2: commits -------------------------------------------------------------------------------


def check_g2(ch: Change) -> Result:
    r = Result("G2", "commit prefix and lines; one parent per commit")
    commits = ch.commits()
    if not commits:
        r.skip("no commits in the range")
        return r
    for c in commits:
        parents = git("rev-list", "--parents", "-n", "1", c).split()[1:]
        msg = git("log", "-1", "--format=%B", c)
        subject = msg.splitlines()[0] if msg else ""
        short = f"{c[:8]} {subject[:60]}"
        if len(parents) != 1:
            r.fail(f"{short}: {len(parents)} parents (merge commits are not allowed)")
        if not SUBJECT_RE.match(subject):
            r.fail(f"{short}: subject must start with one of {', '.join(p + ':' for p in PREFIXES)}")
        if not PATCH_RE.search(msg):
            r.fail(f"{short}: no 'Patch: <slug>' line (lowercase words with hyphens)")
        if re.match(r"^(?:(?:fixup|squash|amend)! )?hook:", subject):
            if not HOOK_RE.search(msg):
                r.fail(f"{short}: hook commit without 'Hook: H<n>'")
            if not UPSTREAM_STATUS_RE.search(msg):
                r.fail(f"{short}: hook commit without 'Upstream-Status:'")
    return r


# --- G3: weakening a check ---------------------------------------------------------------------


def check_g3(ch: Change) -> Result:
    r = Result("G3", "no weakened checks (suppressions, ignores, build switches, baselines, deleted tests)")
    found = []
    for status, path in ch.changed():
        if status == "D" and TEST_DIR_RE.search("/" + path) and (ch.is_own(path)):
            found.append(f"{path}: test file deleted")
        if status != "D" and BASELINE_FILE.search(path):
            found.append(f"{path}: baseline file added or changed")
        if status == "D" or path.endswith(".md") or path.startswith("grnetlab/tools/"):
            continue  # documentation and the guard itself name these words; G8 holds guard changes
        patterns = WEAKENING + (GRADLE_WEAKENING if GRADLE_FILE.search(path) else ())
        for line in ch.added_lines(path):
            for name, rx in patterns:
                if rx.search(line):
                    found.append(f"{path}: adds {name}: {line.strip()[:80]}")
    if found:
        r.status = "WAIT"
        r.notes += found
        r.notes.append(BYPASS)
    return r


# --- G4: headers and package -------------------------------------------------------------------


def check_g4(ch: Change) -> Result:
    r = Result("G4", "licence header and package in new Kotlin files")
    for status, path in ch.changed():
        if status != "A" or not ch.is_own(path) or not path.endswith((".kt", ".kts")):
            continue
        text = ch.show(ch.head, path) or ""
        head = "\n".join(text.splitlines()[:20])
        if not (HEADER_COPYRIGHT.search(head) and HEADER_LICENCE.search(head)):
            r.fail(f"{path}: no EUPL-1.2 header with 'Copyright (c) <year> GRNET'")
        if path.endswith(".kt") and not PACKAGE_RE.search(text):
            r.fail(f"{path}: package is not gr.grnet.eudiwallet")
    return r


# --- G5: forbidden calls -----------------------------------------------------------------------


def check_g5(ch: Change) -> Result:
    r = Result("G5", "no runBlocking, GlobalScope, KoinComponent, inject(), KoinPlatform in our code")
    files = git("ls-tree", "-r", "--name-only", ch.head).splitlines()
    for path in files:
        if not path.endswith(".kt") or not ch.is_own(path) or TEST_DIR_RE.search("/" + path):
            continue
        text = ch.show(ch.head, path) or ""
        for n, line in enumerate(text.splitlines(), 1):
            if line.lstrip().startswith(("//", "*", "/*")):
                continue
            for name, rx in FORBIDDEN:
                if rx.search(line):
                    r.fail(f"{path}:{n}: {name}")
    return r


# --- A2: adapters and upstream's screens -------------------------------------------------------


def check_a2(ch: Change) -> Result:
    r = Result("A2", "adapters never use upstream's screen code (eu.europa.ec.*feature)")
    files = git("ls-tree", "-r", "--name-only", ch.head).splitlines()
    for path in files:
        module = module_of(path)
        if (not path.endswith(".kt") or not ch.is_own(path) or module is None
                or not module.endswith("-adapter") or TEST_DIR_RE.search("/" + path)):
            continue
        text = ch.show(ch.head, path) or ""
        for n, line in enumerate(text.splitlines(), 1):
            if line.lstrip().startswith(("//", "*", "/*")):
                continue
            m = UPSTREAM_SCREENS_RE.search(line)
            if m:
                r.fail(f"{path}:{n}: {m.group(0)} (screen code belongs in a -feature module)")
    return r


# --- G6: tests with code -----------------------------------------------------------------------


def module_of(path: str) -> str | None:
    return path.split("/src/", 1)[0] if "/src/" in path else None


def check_g6(ch: Change) -> Result:
    r = Result("G6", "changed code comes with changed or new tests")
    code, tests = {}, set()
    for status, path in ch.changed():
        if not ch.is_own(path) or not path.endswith(".kt"):
            continue
        module = module_of(path)
        if module is None:
            continue
        if TEST_DIR_RE.search("/" + path):
            tests.add(module)
        elif status != "D":
            code.setdefault(module, []).append(path)
    missing = [m for m in code if m not in tests]
    if missing:
        r.status = "WAIT"
        r.notes += [f"{m}: code changed, no test changed" for m in missing]
        r.notes.append(BYPASS)
    return r


# --- G7: secrets -------------------------------------------------------------------------------


def check_g7(ch: Change) -> Result:
    r = Result("G7", "no secrets (pre-commit: detect-private-key, detect-secrets)")
    if git("rev-parse", "HEAD").strip() != git("rev-parse", ch.head).strip():
        r.skip("the checked change is not the commit checked out; runs in the pull_request workflow")
        return r
    if not shutil.which("pre-commit"):
        r.skip("pre-commit is not installed")
        return r
    paths = [p for s, p in ch.changed() if s != "D"]
    if not paths:
        return r
    for hook in ("detect-private-key", "detect-secrets"):
        result = subprocess.run(["pre-commit", "run", hook, "--files", *paths],
                                capture_output=True, text=True)
        if result.returncode != 0:
            r.fail(f"{hook} failed:\n" + (result.stdout + result.stderr).strip()[-1500:])
    return r


# --- G8: changes only the maintainer merges ----------------------------------------------------


def check_g8(ch: Change) -> Result:
    r = Result("G8", "the three kinds of change only the maintainer merges")
    reasons = []
    for status, path in ch.changed():
        if matches(path, CHECK_FILES):
            reasons.append(f"{path}: a change to the checks")
    old = ch.show(git("merge-base", ch.base, ch.head).strip(), PATHS_FILE)
    if old is not None:
        try:
            before = tomllib.loads(old)
        except tomllib.TOMLDecodeError:
            before = {}
        for kind in ("hook", "edit"):
            prev = {(e.get("id"), e["path"]): int(e.get("budget", 0)) for e in before.get(kind, [])}
            for e in ch.config.get(kind, []):
                key = (e.get("id"), e["path"])
                if key not in prev:
                    reasons.append(f"{e['path']}: a new upstream file ({kind} {e.get('id', '')})".rstrip())
                elif int(e.get("budget", 0)) > prev[key]:
                    reasons.append(f"{e['path']}: budget raised {prev[key]} -> {e.get('budget')}")
    for status, path in ch.changed():
        if status == "D" or not ch.is_own(path):
            continue
        lines = ch.added_lines(path)
        if path.startswith("grnetlab/gradle/") and path.endswith(".toml"):
            section = None
            for line in (ch.show(ch.head, path) or "").splitlines():
                m = re.match(r"^\s*\[(\w+)\]", line)
                if m:
                    section = m.group(1)
                elif section in ("libraries", "plugins") and line in lines and "=" in line:
                    reasons.append(f"{path}: a new library: {line.strip()[:80]}")
        elif path.endswith(".gradle.kts"):
            for line in lines:
                if COORDINATE_RE.search(line):
                    reasons.append(f"{path}: a new library: {line.strip()[:80]}")
    if reasons:
        r.status = "WAIT"
        r.notes += sorted(set(reasons))
        r.notes.append(BYPASS)
    return r


CHECKS = {
    "G1": check_g1, "G2": check_g2, "G3": check_g3, "G4": check_g4,
    "G5": check_g5, "G6": check_g6, "G7": check_g7, "G8": check_g8, "A2": check_a2,
}


def default_base() -> str:
    """The newest origin/grnetlab/<version>. On a port/ branch, the upstream release tag under
    HEAD instead (the port's new base), so that only our series is checked, not the upstream
    commits between the two releases (grnetlab/docs/PORT-ROUTINE.md)."""
    branch = git("symbolic-ref", "-q", "--short", "HEAD", check=False).strip()
    if branch.startswith("port/"):
        tag = git("describe", "--tags", "--abbrev=0", "--match", RELEASE_TAG_GLOB, "HEAD",
                  check=False).strip()
        if not tag:
            raise GuardError(f"on {branch}: no upstream release tag ({RELEASE_TAG_GLOB}) under "
                             f"HEAD; give --base")
        named = load_config("HEAD").get("base_commit_id")
        if named != git("rev-parse", f"{tag}^{{commit}}").strip():
            # Before the port commit the base file names the old release, and every upstream
            # change between the two releases would read as ours.
            raise GuardError(f"on {branch}: a port is in progress ({BASE_FILE} does not name "
                             f"{tag} yet): the port routine's `check` proves it; the guard runs "
                             f"once the port commit is made")
        return tag
    refs = git("for-each-ref", "--format=%(refname:short)", "refs/remotes/origin/grnetlab/").split()
    releases = [r for r in refs if re.fullmatch(r"origin/grnetlab/\d{4}\.\d{2}\.\d+", r)]
    if not releases:
        raise GuardError("no origin/grnetlab/<version> branch found; give --base")
    releases.sort(key=lambda r: [int(x) for x in r.rsplit("/", 1)[1].split(".")])
    return releases[-1]


def run(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        prog="guard.py",
        description="Check a change against the fork's rules (grnetlab/docs/ARCHITECTURE.md, "
                    "'Checks'). Reads git objects only; runs no code from the change.",
        epilog="Examples:\n"
               "  python3 grnetlab/tools/guard.py                 # this branch against its default base\n"
               "  python3 grnetlab/tools/guard.py --only G1,G2    # some checks\n"
               "  python3 grnetlab/tools/guard.py --base <sha> --head <sha> --ci\n"
               "Results: PASS; FAIL (fix it); WAIT (only the maintainer merges it, with the ruleset's\n"
               "bypass; fails with --ci); SKIP (did not run; never a PASS).\n"
               "The tests are in grnetlab/tools/test_guard.py.",
        formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--base", help="PR base (default: the newest origin/grnetlab/<version>; on a "
                                        "port/ branch, the upstream release tag under it, and before "
                                        "its port commit the guard stops: a port is in progress)")
    parser.add_argument("--head", default="HEAD", help="the change to check (default: HEAD)")
    parser.add_argument("--only", default="", help="comma-separated check ids (default: all)")
    parser.add_argument("--ci", action="store_true", help="WAIT counts as failure")
    parser.add_argument("--summary", help="also write a Markdown table to this file")
    args = parser.parse_args(argv)

    try:
        os.chdir(git("rev-parse", "--show-toplevel").strip())
        head = git("rev-parse", "--verify", f"{args.head}^{{commit}}").strip()
        base = git("rev-parse", "--verify", f"{args.base or default_base()}^{{commit}}").strip()
        config = load_config(head)
        upstream = config.get("base_commit_id")
        if not upstream:
            raise GuardError(f"{BASE_FILE}: no base_commit_id")
        upstream = git("rev-parse", "--verify", f"{upstream}^{{commit}}").strip()
        ch = Change(base=base, head=head, config=config, upstream_base=upstream)
    except GuardError as e:
        print(f"guard: {e}", file=sys.stderr)
        return 2

    only = [c.strip().upper() for c in args.only.split(",") if c.strip()] or list(CHECKS)
    print(f"guard: {base[:12]}..{head[:12]}, upstream base {upstream[:12]}")
    results = []
    for cid in only:
        if cid not in CHECKS:
            print(f"guard: unknown check {cid}", file=sys.stderr)
            return 2
        try:
            res = CHECKS[cid](ch)
        except GuardError as e:
            res = Result(cid, "error")
            res.fail(str(e))
        results.append(res)
        print(f"{res.status:4}  {res.check}  {res.title}")
        for note in res.notes:
            for i, line in enumerate(note.splitlines()):
                print(("        - " if i == 0 else "          ") + line)

    failed = [r for r in results if r.status == "FAIL" or (args.ci and r.status == "WAIT")]
    if args.summary:
        with open(args.summary, "a", encoding="utf-8") as f:
            f.write("| Check | Result | Rule |\n| --- | --- | --- |\n")
            for res in results:
                f.write(f"| {res.check} | {res.status} | {res.title} |\n")
            f.write("\nWAIT: only the maintainer merges it (ruleset bypass); SKIP did not run "
                    "and is never a PASS.\n")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(run())
