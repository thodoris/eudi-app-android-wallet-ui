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
"""Tests for guard.py: each check passes a clean change and refuses a deliberate violation.

Run: python3 -m unittest grnetlab/tools/test_guard.py -v
Each test builds a throwaway git repository (an "upstream" commit, our release commit with
grnetlab/upstream-paths.toml and grnetlab/upstream-base.toml, then the change under test) in a
temporary folder.
"""

import contextlib
import importlib.util
import io
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("guard", HERE / "guard.py")
guard = importlib.util.module_from_spec(spec)
sys.modules["guard"] = guard
spec.loader.exec_module(guard)

HEADER = """/*
 * Copyright (c) 2026 GRNET
 *
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
 * Commission - subsequent versions of the EUPL (the "Licence").
 */
"""

UPSTREAM_FILES = {
    "settings.gradle.kts": ('pluginManagement {}\nrootProject.name = "EUDI Wallet"\ninclude(":app")\n'
                            'include(":core")\ninclude(":a")\ninclude(":b")\ninclude(":c")\n'),
    "app/build.gradle.kts": "plugins {}\nandroid {}\n",
    "core/src/main/java/Foo.kt": "package eu.europa.ec\nclass Foo\n",
    ".gitignore": "build/\n.kotlin/*",
}

BASE_TOML = """base_tag = "T1"
base_commit_id = "{base}"
"""

PATHS_TOML = """[own]
paths = ["grnetlab/**", "app/src/grnetlab/**", "CLAUDE.md", ".github/workflows/grnetlab-*.yml"]
[[hook]]
id = "H1"
path = "settings.gradle.kts"
anchor = 'rootProject.name = "EUDI Wallet"'
budget = 2
status = "planned"
[[edit]]
path = ".gitignore"
budget = 3
"""

GOOD_MSG = "docs: a change\n\nPatch: a-change\n"
GIT_ENV = {
    "GIT_AUTHOR_NAME": "Test", "GIT_AUTHOR_EMAIL": "test@example.invalid",
    "GIT_COMMITTER_NAME": "Test", "GIT_COMMITTER_EMAIL": "test@example.invalid",
    "GIT_CONFIG_GLOBAL": os.devnull, "GIT_CONFIG_NOSYSTEM": "1",
}


class Repo:
    def __init__(self, root: Path):
        self.root = root

    def git(self, *args: str) -> str:
        return subprocess.run(["git", *args], cwd=self.root, check=True, capture_output=True,
                              text=True).stdout.strip()

    def write(self, path: str, text: str) -> None:
        p = self.root / path
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text)

    @staticmethod
    def path_of(key: str) -> str:
        """grnetlab__m__A_kt -> grnetlab/m/A.kt: '__' is '/', the last '_' is '.'."""
        *dirs, name = key.split("__")
        if "_" in name:
            i = name.rindex("_")
            name = name[:i] + "." + name[i + 1:]
        return "/".join([*dirs, name])

    def commit(self, msg: str = GOOD_MSG, **files: str) -> str:
        for key, text in files.items():
            self.write(self.path_of(key), text)
        self.git("add", "-A")
        self.git("commit", "-q", "--allow-empty", "-m", msg)
        return self.git("rev-parse", "HEAD")


class GuardTest(unittest.TestCase):
    def setUp(self):
        self._env = {k: os.environ.get(k) for k in GIT_ENV}
        os.environ.update(GIT_ENV)
        self._cwd = os.getcwd()
        self._tmp = tempfile.TemporaryDirectory()
        self.repo = Repo(Path(self._tmp.name))
        self.repo.git("init", "-q", "-b", "main")
        for path, text in UPSTREAM_FILES.items():
            self.repo.write(path, text)
        self.upstream = self.repo.commit("upstream release")
        self.repo.git("tag", "T1")
        self.repo.write("grnetlab/upstream-paths.toml", PATHS_TOML)
        self.repo.write("grnetlab/upstream-base.toml", BASE_TOML.format(base=self.upstream))
        self.release = self.repo.commit("guard: paths\n\nPatch: paths\n")

    def tearDown(self):
        os.chdir(self._cwd)
        self._tmp.cleanup()
        for k, v in self._env.items():
            if v is None:
                os.environ.pop(k, None)
            else:
                os.environ[k] = v

    def guard(self, *extra: str, only: str = "", base: str | None = None) -> tuple[int, str]:
        os.chdir(self.repo.root)
        args = ["--base", base or self.release, *extra]
        if only:
            args += ["--only", only]
        out = io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(out):
            code = guard.run(args)
        return code, out.getvalue()

    def status(self, check: str, output: str) -> str:
        for line in output.splitlines():
            parts = line.split()
            if len(parts) >= 2 and parts[1] == check:
                return parts[0]
        self.fail(f"{check} not in output:\n{output}")

    # --- the default base ---
    def test_default_base_is_the_newest_release_branch(self):
        os.chdir(self.repo.root)
        for version in ("2026.12.9", "2026.12.44", "2026.12.44-old"):
            self.repo.git("update-ref", f"refs/remotes/origin/grnetlab/{version}", self.release)
        self.assertEqual(guard.default_base(), "origin/grnetlab/2026.12.44")

    def test_default_base_on_a_port_branch_is_its_upstream_release_tag(self):
        os.chdir(self.repo.root)
        self.repo.git("update-ref", "refs/remotes/origin/grnetlab/2026.12.44", self.release)
        self.repo.git("checkout", "-q", "-b", "port/2026.12.45")
        with self.assertRaisesRegex(guard.GuardError, "no upstream release tag"):
            guard.default_base()
        tag = "Wallet/Demo_Version=2026.12.45-Demo_Build=45"
        new_release = self.repo.commit("upstream release 45")
        self.repo.git("tag", tag, new_release)
        self.repo.commit()
        self.repo.git("tag", "grnetlab/2026.12.45-r1")  # nearer HEAD, but not a release tag
        with self.assertRaisesRegex(guard.GuardError, "a port is in progress"):
            guard.default_base()  # the base file still names the old release
        self.repo.commit("port: the series onto 45\n\nPatch: upstream-base\n",
                         **{"grnetlab__upstream-base_toml": BASE_TOML.format(base=new_release)})
        self.assertEqual(guard.default_base(), tag)

    # --- G1 ---
    def test_g1_our_folder_passes(self):
        self.repo.commit(grnetlab__x__README_md="ours\n")
        code, out = self.guard(only="G1")
        self.assertEqual(self.status("G1", out), "PASS", out)
        self.assertEqual(code, 0)

    def test_g1_upstream_file_fails(self):
        self.repo.commit(core__src__main__java__Foo_kt="package eu.europa.ec\nclass Foo2\n")
        code, out = self.guard(only="G1")
        self.assertEqual(self.status("G1", out), "FAIL", out)
        self.assertIn("upstream file changed", out)
        self.assertEqual(code, 1)

    def test_g1_new_file_in_upstream_area_fails(self):
        self.repo.commit(core__src__main__java__Bar_kt="class Bar\n")
        _, out = self.guard(only="G1")
        self.assertIn("new file outside our folders", out)

    def test_g1_hook_with_marker_passes(self):
        text = UPSTREAM_FILES["settings.gradle.kts"].replace(
            'rootProject.name = "EUDI Wallet"\n',
            'rootProject.name = "EUDI Wallet"\napply(from = "grnetlab/gradle/settings.gradle.kts") // grnetlab:H1\n')
        self.repo.write("settings.gradle.kts", text)
        self.repo.commit("hook: apply our settings\n\nPatch: h1\nHook: H1\nUpstream-Status: ours only\n")
        _, out = self.guard(only="G1")
        self.assertEqual(self.status("G1", out), "PASS", out)

    def test_g1_hook_without_marker_fails(self):
        text = UPSTREAM_FILES["settings.gradle.kts"].replace(
            'rootProject.name = "EUDI Wallet"\n', 'rootProject.name = "EUDI Wallet"\napply(from = "x")\n')
        self.repo.write("settings.gradle.kts", text)
        self.repo.commit()
        _, out = self.guard(only="G1")
        self.assertIn("lacks the marker grnetlab:H1", out)

    def test_g1_hook_at_end_of_file_fails(self):
        self.repo.write("settings.gradle.kts", UPSTREAM_FILES["settings.gradle.kts"] + "apply(from = \"x\") // grnetlab:H1\n")
        self.repo.commit()
        _, out = self.guard(only="G1")
        self.assertIn("at the end of the file", out)

    def test_g1_hook_editing_a_line_fails(self):
        self.repo.write("settings.gradle.kts", UPSTREAM_FILES["settings.gradle.kts"].replace(
            'include(":core")', 'include(":core") // grnetlab:H1'))
        self.repo.commit()
        _, out = self.guard(only="G1")
        self.assertIn("edits upstream lines", out)

    def test_g1_hook_away_from_its_anchor_fails(self):
        self.repo.write("settings.gradle.kts", UPSTREAM_FILES["settings.gradle.kts"].replace(
            'include(":b")\n', 'include(":b")\napply(from = "x") // grnetlab:H1\n'))
        self.repo.commit()
        _, out = self.guard(only="G1")
        self.assertIn("no block of H1 is next to its anchor", out)

    def test_g1_hook_whose_anchor_is_gone_or_twice_fails(self):
        for anchor, lines in (('include(":gone")', 0), ('include(":a")', 2)):
            with self.subTest(anchor):
                base = self.repo.git("rev-parse", "HEAD")
                toml = PATHS_TOML.replace(
                    """anchor = 'rootProject.name = "EUDI Wallet"'""", f"anchor = '{anchor}'")
                block = 'apply(from = "x") // grnetlab:H1\n' if lines == 0 else '// grnetlab:H1\ninclude(":a")\n'
                text = UPSTREAM_FILES["settings.gradle.kts"].replace(
                    'include(":app")\n', 'include(":app")\n' + block)
                self.repo.write("settings.gradle.kts", text)
                self.repo.commit(**{"grnetlab__upstream-paths_toml": toml})
                _, out = self.guard(only="G1", base=base)
                self.assertIn(f"is on {lines} lines, not one", out)
                self.repo.write("settings.gradle.kts", UPSTREAM_FILES["settings.gradle.kts"])
                self.repo.commit(**{"grnetlab__upstream-paths_toml": PATHS_TOML})

    def test_g1_hook_over_budget_fails(self):
        extra = "".join(f"// grnetlab:H1 line {i}\n" for i in range(3))
        self.repo.write("settings.gradle.kts", UPSTREAM_FILES["settings.gradle.kts"].replace(
            'rootProject.name = "EUDI Wallet"\n', 'rootProject.name = "EUDI Wallet"\n' + extra))
        self.repo.commit()
        _, out = self.guard(only="G1")
        self.assertIn("budget 2", out)

    def test_g1_hook_marked_in_keeps_its_marker(self):
        text = UPSTREAM_FILES["settings.gradle.kts"].replace(
            'rootProject.name = "EUDI Wallet"\n',
            'rootProject.name = "EUDI Wallet"\napply(from = "x") // grnetlab:H1\n')
        toml = PATHS_TOML.replace('status = "planned"', 'status = "in"')
        self.repo.commit(**{"grnetlab__upstream-paths_toml": toml, "settings.gradle_kts": text})
        _, out = self.guard(only="G1")
        self.assertEqual(self.status("G1", out), "PASS", out)
        # A port that resolves the hook's conflict to upstream's side leaves the file unchanged.
        self.repo.commit(**{"settings.gradle_kts": UPSTREAM_FILES["settings.gradle.kts"]})
        _, out = self.guard(only="G1")
        self.assertEqual(self.status("G1", out), "FAIL", out)
        self.assertIn("settings.gradle.kts: H1 is marked in, but no line has its marker grnetlab:H1", out)

    def test_g1_hook_upstream_took_passes_once_its_entries_leave_the_list(self):
        text = UPSTREAM_FILES["settings.gradle.kts"].replace(
            'rootProject.name = "EUDI Wallet"\n',
            'rootProject.name = "EUDI Wallet"\napply(from = "x") // grnetlab:H1\n')
        toml = PATHS_TOML.replace('status = "planned"', 'status = "in"')
        self.repo.commit(**{"grnetlab__upstream-paths_toml": toml, "settings.gradle_kts": text})
        # A port retired the hook (--retire): its file is upstream's again, the list still has it.
        self.repo.commit(**{"settings.gradle_kts": UPSTREAM_FILES["settings.gradle.kts"]})
        _, out = self.guard(only="G1")
        self.assertEqual(self.status("G1", out), "FAIL", out)
        self.assertIn("upstream took the hook and the port retired it (remove its entries from "
                      "upstream-paths.toml)", out)
        start, end = toml.index("[[hook]]"), toml.index("[[edit]]")
        self.repo.commit(**{"grnetlab__upstream-paths_toml": toml[:start] + toml[end:]})
        _, out = self.guard(only="G1")
        self.assertEqual(self.status("G1", out), "PASS", out)

    def test_g1_hook_marked_in_before_its_commit_says_to_mark_it_planned(self):
        # On a feat/ branch, the list may mark a hook in before the commit that adds its lines.
        toml = PATHS_TOML.replace('status = "planned"', 'status = "in"')
        self.repo.commit(**{"grnetlab__upstream-paths_toml": toml})
        _, out = self.guard(only="G1")
        self.assertEqual(self.status("G1", out), "FAIL", out)
        self.assertIn("its commit is not there yet (mark it planned until then)", out)

    def test_g1_hook_marked_in_with_only_another_hooks_marker_fails(self):
        text = UPSTREAM_FILES["settings.gradle.kts"].replace(
            'rootProject.name = "EUDI Wallet"\n',
            'rootProject.name = "EUDI Wallet"\napply(from = "x") // grnetlab:H10\n')
        toml = PATHS_TOML.replace('status = "planned"', 'status = "in"')
        self.repo.commit(**{"grnetlab__upstream-paths_toml": toml, "settings.gradle_kts": text})
        _, out = self.guard(only="G1")
        self.assertIn("settings.gradle.kts: H1 is marked in, but no line has its marker grnetlab:H1", out)

    def test_g1_hook_marked_in_whose_file_is_missing_fails(self):
        toml = PATHS_TOML.replace('status = "planned"', 'status = "in"').replace(
            'path = "settings.gradle.kts"', 'path = "gone.gradle.kts"')
        self.repo.commit(**{"grnetlab__upstream-paths_toml": toml})
        _, out = self.guard(only="G1")
        self.assertEqual(self.status("G1", out), "FAIL", out)
        self.assertIn("gone.gradle.kts: H1 is marked in, but the file is missing", out)

    def test_g1_planned_hook_needs_no_marker(self):
        self.repo.commit(grnetlab__x__README_md="ours\n")
        _, out = self.guard(only="G1")
        self.assertEqual(self.status("G1", out), "PASS", out)
        self.assertNotIn("marked in", out)

    def test_g1_edit_within_budget_passes(self):
        self.repo.commit(_gitignore="build/\n.kotlin/*\n.env\n")
        _, out = self.guard(only="G1")
        self.assertEqual(self.status("G1", out), "PASS", out)

    def test_g1_own_path_that_exists_upstream_fails(self):
        toml = PATHS_TOML.replace('"CLAUDE.md"', '"CLAUDE.md", "app/build.gradle.kts"')
        self.repo.commit(**{"grnetlab__upstream-paths_toml": toml, "app__build.gradle_kts": "changed\n"})
        _, out = self.guard(only="G1")
        self.assertIn("listed as ours but exists upstream", out)

    def test_base_lines_in_the_paths_file_are_refused(self):
        self.repo.commit(**{"grnetlab__upstream-paths_toml":
                            BASE_TOML.format(base=self.upstream) + PATHS_TOML})
        code, out = self.guard(only="G1")
        self.assertEqual(code, 2, out)
        self.assertIn("belong in grnetlab/upstream-base.toml", out)

    def test_g1_wrong_base_tag_fails(self):
        self.repo.git("tag", "-f", "T1", self.release)
        _, out = self.guard(only="G1")
        self.assertIn("base_tag T1", out)

    # --- G2 ---
    def test_g2_port_and_platform_prefixes_pass(self):
        self.repo.commit("port: the series onto T2\n\nPorted-From: abc\nPatch: upstream-base\n")
        self.repo.commit("platform: the wiring point\n\nPatch: wiring-point\n")
        _, out = self.guard(only="G2")
        self.assertEqual(self.status("G2", out), "PASS", out)

    def test_g2_good_commit_passes(self):
        self.repo.commit()
        _, out = self.guard(only="G2")
        self.assertEqual(self.status("G2", out), "PASS", out)

    def test_g2_bad_subject_fails(self):
        self.repo.commit("Update things\n\nPatch: x\n")
        _, out = self.guard(only="G2")
        self.assertIn("subject must start", out)

    def test_g2_missing_patch_fails(self):
        self.repo.commit("docs: no patch line\n")
        _, out = self.guard(only="G2")
        self.assertIn("no 'Patch: <slug>'", out)

    def test_g2_hook_lines_required(self):
        self.repo.commit("hook: something\n\nPatch: h\n")
        _, out = self.guard(only="G2")
        self.assertIn("without 'Hook: H<n>'", out)
        self.assertIn("without 'Upstream-Status:'", out)

    def test_g2_merge_commit_fails(self):
        self.repo.git("switch", "-q", "-c", "side")
        self.repo.commit(grnetlab__a="a\n")
        self.repo.git("switch", "-q", "-")
        self.repo.commit(grnetlab__b="b\n")
        self.repo.git("merge", "-q", "--no-ff", "-m", "docs: merge\n\nPatch: m", "side")
        _, out = self.guard(only="G2")
        self.assertIn("2 parents", out)

    # --- G3 ---
    def test_g3_suppress_waits_for_the_maintainer(self):
        self.repo.commit(grnetlab__m__src__main__A_kt='@Suppress("x")\nclass A\n')
        code, out = self.guard(only="G3")
        self.assertEqual(self.status("G3", out), "WAIT", out)
        self.assertEqual(code, 0)
        code, out = self.guard("--ci", only="G3")
        self.assertEqual(code, 1)
        self.assertIn("ruleset bypass", out)

    def test_g3_ignores_markdown(self):
        self.repo.commit(grnetlab__docs__X_md="Never use @Suppress.\n")
        _, out = self.guard(only="G3")
        self.assertEqual(self.status("G3", out), "PASS", out)

    def test_g3_deleted_test_waits(self):
        self.repo.commit(grnetlab__m__src__test__ATest_kt="class ATest\n")
        base = self.repo.git("rev-parse", "HEAD")
        (self.repo.root / "grnetlab/m/src/test/ATest.kt").unlink()
        self.repo.commit()
        _, out = self.guard(only="G3", base=base)
        self.assertIn("test file deleted", out)

    def test_g3_or_true_in_workflow_waits(self):
        self.repo.commit(**{".github__workflows__grnetlab-ci_yml": "run: ./check || true\n"})
        _, out = self.guard(only="G3")
        self.assertIn("|| true", out)

    def test_g3_file_level_suppress_waits(self):
        self.repo.commit(grnetlab__m__src__main__A_kt='@file:Suppress("x")\npackage a\n')
        _, out = self.guard(only="G3")
        self.assertEqual(self.status("G3", out), "WAIT", out)
        self.assertIn("adds @Suppress", out)

    def test_g3_gradle_switches_that_weaken_checks_wait(self):
        lines = {
            "warnings as errors off": "compilerOptions.allWarningsAsErrors.set(false)",
            "warnings suppressed": 'freeCompilerArgs.add("-nowarn")',
            "ignoreFailures": "tasks.test { ignoreFailures = true }",
            "abortOnError off": "lint { abortOnError = false }",
            "a Kover rule": "rule { minBound(10) }",
            "a task turned off": "tasks.named(\"grnetlabCheck\") { enabled = false }",
            "an exclusion": "tasks.test { filter { excludeTestsMatching(\"*Slow*\") } }",
        }
        for name, line in lines.items():
            with self.subTest(name):
                base = self.repo.git("rev-parse", "HEAD")
                self.repo.commit(**{"grnetlab__platform__x-core__build.gradle_kts": line + "\n"})
                _, out = self.guard(only="G3", base=base)
                self.assertIn(f"adds {name}", out)

    def test_g3_more_ways_to_turn_a_check_off_wait(self):
        for line in ('freeCompilerArgs.add("-Xwarning-level=DEPRECATION:disabled")',
                     "tasks.test { onlyIf { false } }", "kover { filters { excludes { classes(\"*\") } } }",
                     'tasks.test { exclude("**/Slow*") }'):
            with self.subTest(line):
                base = self.repo.git("rev-parse", "HEAD")
                self.repo.commit(**{"grnetlab__gradle__app.gradle_kts": line + "\n"})
                _, out = self.guard(only="G3", base=base)
                self.assertEqual(self.status("G3", out), "WAIT", out)

    def test_g3_gradle_patterns_apply_to_build_logic_not_app_code(self):
        self.repo.commit(**{"grnetlab__build-logic__c__src__main__kotlin__R_kt": "rule { minBound(80) }\n"})
        _, out = self.guard(only="G3")
        self.assertIn("adds a Kover rule", out)
        base = self.repo.git("rev-parse", "HEAD")
        self.repo.commit(grnetlab__m__src__main__A_kt="val minValue = 3\nval ignoreFailures = 1\n")
        _, out = self.guard(only="G3", base=base)
        self.assertEqual(self.status("G3", out), "PASS", out)

    # --- G4 ---
    def test_g4_header_and_package_pass(self):
        self.repo.commit(grnetlab__m__src__main__A_kt=HEADER + "package gr.grnet.eudiwallet.m\nclass A\n")
        _, out = self.guard(only="G4")
        self.assertEqual(self.status("G4", out), "PASS", out)

    def test_g4_missing_header_and_wrong_package_fail(self):
        self.repo.commit(grnetlab__m__src__main__A_kt="package eu.europa.ec\nclass A\n")
        _, out = self.guard(only="G4")
        self.assertIn("no EUPL-1.2 header", out)
        self.assertIn("package is not gr.grnet.eudiwallet", out)

    # --- G5 ---
    def test_g5_run_blocking_in_main_fails(self):
        self.repo.commit(grnetlab__m__src__main__A_kt="fun a() = runBlocking { }\n")
        _, out = self.guard(only="G5")
        self.assertIn("runBlocking", out)
        self.assertEqual(self.status("G5", out), "FAIL", out)

    def test_g5_service_locator_fails(self):
        self.repo.commit(grnetlab__m__src__main__A_kt="class A : KoinComponent { val b: B by inject() }\n")
        _, out = self.guard(only="G5")
        self.assertIn("KoinComponent", out)
        self.assertIn("inject()", out)

    def test_g5_tests_and_comments_allowed(self):
        self.repo.commit(grnetlab__m__src__test__ATest_kt="fun t() = runBlocking { }\n",
                         grnetlab__m__src__main__B_kt="// never runBlocking here\nclass B\n")
        _, out = self.guard(only="G5")
        self.assertEqual(self.status("G5", out), "PASS", out)

    # --- G6 ---
    def test_g6_code_without_test_waits(self):
        self.repo.commit(grnetlab__m__src__main__A_kt="class A\n")
        _, out = self.guard(only="G6")
        self.assertEqual(self.status("G6", out), "WAIT", out)

    def test_g6_code_with_test_passes(self):
        self.repo.commit(grnetlab__m__src__main__A_kt="class A\n", grnetlab__m__src__test__ATest_kt="class ATest\n")
        _, out = self.guard(only="G6")
        self.assertEqual(self.status("G6", out), "PASS", out)

    # --- G7 ---
    def test_g7_skips_when_head_is_not_checked_out(self):
        change = self.repo.commit(grnetlab__x="x\n")
        self.repo.git("checkout", "-q", self.release)
        _, out = self.guard("--head", change, only="G7")
        self.assertEqual(self.status("G7", out), "SKIP", out)

    # --- G8 ---
    def test_g8_check_file_waits(self):
        self.repo.commit(CLAUDE_md="rules\n")
        _, out = self.guard(only="G8")
        self.assertEqual(self.status("G8", out), "WAIT", out)
        self.assertIn("a change to the checks", out)

    def test_g8_base_file_is_a_check_file(self):
        self.repo.commit(**{"grnetlab__upstream-base_toml":
                            BASE_TOML.format(base=self.upstream) + "# moved\n"})
        _, out = self.guard(only="G8")
        self.assertEqual(self.status("G8", out), "WAIT", out)
        self.assertIn("grnetlab/upstream-base.toml: a change to the checks", out)

    def test_g8_new_hook_and_budget_raise_wait(self):
        toml = PATHS_TOML.replace("budget = 3", "budget = 9")
        toml += '[[hook]]\nid = "H9"\npath = "core/src/main/java/Foo.kt"\nbudget = 1\n'
        self.repo.commit(**{"grnetlab__upstream-paths_toml": toml})
        _, out = self.guard(only="G8")
        self.assertIn("a new upstream file", out)
        self.assertIn("budget raised 3 -> 9", out)

    def test_g8_new_library_waits(self):
        self.repo.commit(**{"grnetlab__m__build.gradle_kts": 'dependencies { implementation("com.example:lib:1.0") }\n'})
        _, out = self.guard(only="G8")
        self.assertIn("a new library", out)

    def test_g8_flagged_change_fails_in_ci_and_no_label_helps(self):
        self.repo.commit(CLAUDE_md="rules\n")
        code, out = self.guard("--ci", only="G8")
        self.assertEqual((self.status("G8", out), code), ("WAIT", 1), out)
        with self.assertRaises(SystemExit) as refused:  # no such option: a label cannot help
            self.guard("--labels", "ok-to-merge", "--ci", only="G8")
        self.assertEqual(refused.exception.code, 2)

    def test_g8_build_rules_and_ci_switches_are_check_files(self):
        for path in ("grnetlab__build-logic__convention__build.gradle_kts",
                     "grnetlab__ci__abi_gradle", "grnetlab__gradle__settings.gradle_kts"):
            with self.subTest(path):
                base = self.repo.git("rev-parse", "HEAD")
                self.repo.commit(**{path: "x\n"})
                _, out = self.guard(only="G8", base=base)
                self.assertEqual(self.status("G8", out), "WAIT", out)
                self.assertIn("a change to the checks", out)

    def test_g8_module_build_file_is_routine(self):
        self.repo.commit(**{"grnetlab__platform__x-adapter__build.gradle_kts": 'dependencies { implementation(project(":x-core")) }\n'})
        _, out = self.guard(only="G8")
        self.assertEqual(self.status("G8", out), "PASS", out)

    def test_g8_plain_code_passes(self):
        self.repo.commit(grnetlab__m__src__main__A_kt="class A\n")
        _, out = self.guard(only="G8")
        self.assertEqual(self.status("G8", out), "PASS", out)

    # --- A2 ---
    def test_a2_adapter_using_upstream_screens_fails(self):
        self.repo.commit(**{
            "grnetlab__platform__x-adapter__src__main__A_kt":
                "package gr.grnet.eudiwallet.x\nimport eu.europa.ec.commonfeature.ui.Foo\n",
            "grnetlab__platform__x-adapter__src__main__B_kt":
                "val f = eu.europa.ec.dashboardfeature.Bar()\n"})
        _, out = self.guard(only="A2")
        self.assertEqual(self.status("A2", out), "FAIL", out)
        self.assertIn("A.kt:2: eu.europa.ec.commonfeature", out)
        self.assertIn("B.kt:1: eu.europa.ec.dashboardfeature", out)

    def test_a2_logic_imports_screens_tests_and_comments_pass(self):
        self.repo.commit(**{
            "grnetlab__platform__x-adapter__src__main__A_kt":
                "import eu.europa.ec.uilogic.config.ConfigUILogic\n// not eu.europa.ec.commonfeature\n",
            "grnetlab__platform__x-adapter__src__test__ATest_kt": "import eu.europa.ec.commonfeature.X\n",
            "grnetlab__platform__x-feature__src__main__S_kt": "import eu.europa.ec.commonfeature.X\n"})
        _, out = self.guard(only="A2")
        self.assertEqual(self.status("A2", out), "PASS", out)

    # --- whole run ---
    def test_clean_change_passes_everything_but_g7(self):
        self.repo.commit(grnetlab__m__src__main__A_kt=HEADER + "package gr.grnet.eudiwallet.m\nclass A\n",
                         grnetlab__m__src__test__ATest_kt=HEADER + "package gr.grnet.eudiwallet.m\nclass ATest\n")
        code, out = self.guard("--ci", only="G1,G2,G3,G4,G5,G6,G8,A2")
        self.assertEqual(code, 0, out)


if __name__ == "__main__":
    unittest.main()
