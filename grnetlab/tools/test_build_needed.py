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
"""Tests for build_needed.py.

Run: python3 -m unittest grnetlab/tools/test_build_needed.py
"""

from __future__ import annotations

import contextlib
import importlib.util
import io
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location("build_needed",
                                              Path(__file__).with_name("build_needed.py"))
build_needed = importlib.util.module_from_spec(spec)
sys.modules["build_needed"] = build_needed
spec.loader.exec_module(build_needed)

A, B = "a" * 40, "b" * 40
FEAT = {"EVENT": "push", "HEAD_SHA": B, "REF_NAME": "feat/x",
        "DEFAULT_BRANCH": "grnetlab/2026.12.44"}
RELEASE = {"EVENT": "push", "HEAD_SHA": B, "REF_NAME": "grnetlab/2026.12.44"}


def files(*paths):
    return lambda spec: list(paths)


class Paths(unittest.TestCase):
    def test_outside_the_app_build(self):
        for path in ("README.md", "grnetlab/docs/adr/0004-x.md", "grnetlab/docs/notes.txt",
                     "grnetlab/tools/guard.py", "grnetlab/tools/test_guard.py",
                     "grnetlab/quality/detekt.yml", ".claude/hooks/grnetlab_hooks.py",
                     ".github/workflows/grnetlab-guard-base.yml",
                     ".github/workflows/grnetlab-drift.yml",
                     "grnetlab/tools/portlib/steps.py",
                     ".devbox", "CLAUDE.md", ".gitignore", "grnetlab/tools/detekt.sh"):
            self.assertFalse(build_needed.needs_build(path), path)

    def test_inside_the_app_build(self):
        for path in ("app/src/main/java/A.kt", "grnetlab/m/src/test/java/TestA.kt",
                     "build.gradle.kts", "gradle/libs.versions.toml",
                     "grnetlab/ci/abi-arm64.init.gradle",
                     ".github/workflows/grnetlab-ci.yml", "grnetlab/gradle/grnetlab.versions.toml",
                     "grnetlab/upstream-paths.toml", "grnetlab/upstream-base.toml",
                     "grnetlab/gradle/settings.gradle.kts",
                     "grnetlab/build-logic/convention/build.gradle.kts",
                     "app/src/main/res/values/strings.xml", "grnetlab/docs-not/x.kt",
                     "app/src/grnetlab/assets/terms.md", "grnetlab/m/src/main/res/raw/a.md",
                     "grnetlab/tools/generator.kts", "grnetlab/tools/data.json"):
            self.assertTrue(build_needed.needs_build(path), path)


class Decide(unittest.TestCase):
    def test_docs_only_feat_push_skips(self):
        build, why = build_needed.decide(FEAT, files("grnetlab/docs/adr/0003.md", "README.md"))
        self.assertFalse(build, why)

    def test_one_code_file_builds(self):
        build, why = build_needed.decide(FEAT, files("README.md", "app/src/main/java/A.kt"))
        self.assertTrue(build)
        self.assertIn("app/src/main/java/A.kt", why)

    def test_range(self):
        seen = []
        build_needed.decide(FEAT, lambda spec: seen.append(spec) or ["README.md"])
        self.assertEqual(seen, [f"origin/grnetlab/2026.12.44...{B}"])

    def test_pull_request_event_is_no_longer_compared_and_builds(self):
        env = {"EVENT": "pull_request", "HEAD_SHA": B, "PR_BASE_SHA": A}
        build, why = build_needed.decide(env, files("README.md"))
        self.assertTrue(build)
        self.assertIn("always builds", why)

    def test_release_push_always_builds(self):
        build, why = build_needed.decide(RELEASE, files("README.md"))
        self.assertTrue(build)
        self.assertIn("always builds", why)

    def test_doubt_builds(self):
        cases = [
            ({"EVENT": "workflow_dispatch", "HEAD_SHA": B}, files("README.md")),
            ({**FEAT, "REF_NAME": "port/x"}, files("README.md")),
            ({**FEAT, "HEAD_SHA": "HEAD"}, files("README.md")),
            ({**FEAT, "DEFAULT_BRANCH": "main"}, files("README.md")),
            (FEAT, lambda spec: None),
            (FEAT, files()),
            (FEAT, files(*["README.md"] * (build_needed.MAX_FILES + 1))),
        ]
        for env, files_of in cases:
            build, why = build_needed.decide(env, files_of)
            self.assertTrue(build, (env, why))


class Main(unittest.TestCase):
    """main() is the contract with the workflow: build=true or build=false in GITHUB_OUTPUT."""

    def run_main(self, env, files_of):
        tmp = Path(tempfile.mkdtemp(prefix="build-needed-out-"))
        self.addCleanup(shutil.rmtree, tmp, True)
        out = tmp / "output"
        old_env, old_files = dict(os.environ), build_needed.changed_files
        os.environ.clear()
        os.environ.update({**env, "GITHUB_OUTPUT": str(out)})
        build_needed.changed_files = files_of
        old_argv, sys.argv = sys.argv, ["build_needed.py"]
        try:
            with contextlib.redirect_stdout(io.StringIO()) as printed:
                code = build_needed.main()
        finally:
            os.environ.clear()
            os.environ.update(old_env)
            build_needed.changed_files = old_files
            sys.argv = old_argv
        return code, out.read_text(), printed.getvalue()

    def test_writes_false_for_docs_only(self):
        code, out, printed = self.run_main(FEAT, files("README.md"))
        self.assertEqual((code, out), (0, "build=false\n"))
        self.assertIn("No build:", printed)

    def test_writes_true_for_code(self):
        code, out, printed = self.run_main(FEAT, files("app/src/main/java/A.kt"))
        self.assertEqual((code, out), (0, "build=true\n"))
        self.assertIn("Build:", printed)


class Git(unittest.TestCase):
    """changed_files on a real repository."""

    def test_changed_files(self):
        tmp = Path(tempfile.mkdtemp(prefix="build-needed-"))
        self.addCleanup(shutil.rmtree, tmp, True)
        env = {**os.environ, "GIT_AUTHOR_NAME": "t", "GIT_AUTHOR_EMAIL": "t@example.org",
               "GIT_COMMITTER_NAME": "t", "GIT_COMMITTER_EMAIL": "t@example.org"}

        def git(*args):
            return subprocess.run(["git", *args], cwd=tmp, env=env, check=True,
                                  capture_output=True, text=True).stdout.strip()

        git("init", "-q")
        (tmp / "README.md").write_text("one\n")
        git("add", "-A")
        git("commit", "-q", "-m", "one")
        base = git("rev-parse", "HEAD")
        (tmp / "README.md").write_text("two\n")
        (tmp / "docs").mkdir()
        (tmp / "docs" / "x.md").write_text("x\n")
        git("add", "-A")
        git("commit", "-q", "-m", "two")
        head = git("rev-parse", "HEAD")
        old = os.getcwd()
        os.chdir(tmp)
        try:
            self.assertEqual(sorted(build_needed.changed_files(f"{base}..{head}")),
                             ["README.md", "docs/x.md"])
            self.assertIsNone(build_needed.changed_files(f"{'c' * 40}..{head}"))
        finally:
            os.chdir(old)

    def test_git_timeout_is_not_known(self):
        def slow(*args, **kwargs):
            raise subprocess.TimeoutExpired("git", 120)
        old, build_needed.subprocess.run = build_needed.subprocess.run, slow
        try:
            self.assertIsNone(build_needed.changed_files("a..b"))
        finally:
            build_needed.subprocess.run = old


if __name__ == "__main__":
    unittest.main()
