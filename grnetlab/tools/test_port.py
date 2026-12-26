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
"""End-to-end tests for port.py, on throwaway repositories: an upstream release 44 with our
series on it (pushed to a bare "origin"), and an upstream release 45 to port to.

Run: python3 -m unittest grnetlab/tools/test_port.py -v
Each test builds its repositories in a temporary folder; git's global and system settings are
switched off, so the tests do not depend on the machine.
"""

import contextlib
import importlib.util
import io
import os
import re
import subprocess
import sys
import tempfile
import time
import unittest
from pathlib import Path
from unittest import mock

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("port", HERE / "port.py")
port = importlib.util.module_from_spec(spec)
spec.loader.exec_module(port)
gitio = importlib.import_module("portlib.gitio")  # port.py put HERE on sys.path
state = importlib.import_module("portlib.state")
steps = importlib.import_module("portlib.steps")
ExitCode = port.ExitCode
TidyPlan = importlib.import_module("portlib.model").TidyPlan

T44 = "Wallet/Demo_Version=2026.12.44-Demo_Build=44"
T45 = "Wallet/Demo_Version=2026.12.45-Demo_Build=45"
RELEASE = "grnetlab/2026.12.44"
PORT_BRANCH = "port/2026.12.45"

ANCHOR = 'rootProject.name = "EUDI Wallet"'
HOOK_LINE = 'includeBuild("grnetlab/build-logic") // grnetlab:H1'
SETTINGS_44 = f'pluginManagement {{}}\n{ANCHOR}\ninclude(":app")\n'
GITIGNORE_44 = "build/\n.kotlin/*"  # upstream's has no newline at the end
DEVBOX_BLOCK = "# grnetlab: devbox\n.env\n\n"

PATHS_TOML = f"""[own]
paths = ["grnetlab/**", "CLAUDE.md", ".github/workflows/grnetlab-*.yml"]
[[hook]]
id = "H1"
path = "settings.gradle.kts"
anchor = '{ANCHOR}'
budget = 2
status = "in"
[[edit]]
path = ".gitignore"
budget = 3
[[watch]]
path = "core/Api.kt"
ours = "the adapter"
"""

BASE_TOML = """# The upstream release under our series; port.py rewrites it.
base_tag = "{tag}"
base_commit_id = "{sha}"
"""

GIT_ENV = {
    "GIT_AUTHOR_NAME": "Test", "GIT_AUTHOR_EMAIL": "test@example.invalid",
    "GIT_COMMITTER_NAME": "Test", "GIT_COMMITTER_EMAIL": "test@example.invalid",
    "GIT_CONFIG_GLOBAL": os.devnull, "GIT_CONFIG_NOSYSTEM": "1",
}


class PortTest(unittest.TestCase):
    """The repositories: origin.git (bare) and work, a clone with upstream's tags."""

    def setUp(self):
        self._env = {k: os.environ.get(k) for k in GIT_ENV}
        os.environ.update(GIT_ENV)
        self._cwd = os.getcwd()
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)
        self.origin = self.root / "origin.git"
        self.work = self.root / "work"
        subprocess.run(["git", "init", "-q", "--bare", "-b", "main", str(self.origin)], check=True)
        self.work.mkdir()
        self.git("init", "-q", "-b", "upstream")
        self.git("remote", "add", "origin", str(self.origin))
        self.u44 = self.commit("upstream 44", **{"settings.gradle.kts": SETTINGS_44,
                                                 ".gitignore": GITIGNORE_44,
                                                 "core/Api.kt": "interface Api\n",
                                                 "core/Foo.kt": "class Foo\n"})
        self.git("tag", T44)

    def tearDown(self):
        os.chdir(self._cwd)
        self._tmp.cleanup()
        for k, v in self._env.items():
            if v is None:
                os.environ.pop(k, None)
            else:
                os.environ[k] = v

    # --- building the repositories -------------------------------------------------------------

    def git(self, *args: str, cwd: Path | None = None, check: bool = True) -> str:
        r = subprocess.run(["git", *args], cwd=cwd or self.work, capture_output=True, text=True)
        if check and r.returncode != 0:
            raise AssertionError(f"git {' '.join(args)}: {r.stderr}")
        return r.stdout.strip()

    def write(self, files: dict[str, str | None], cwd: Path | None = None) -> None:
        for path, text in files.items():
            p = (cwd or self.work) / path
            if text is None:
                p.unlink()
                continue
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(text)

    def commit(self, message: str, cwd: Path | None = None, **files: str | None) -> str:
        self.write(files, cwd)
        self.git("add", "-A", cwd=cwd)
        self.git("commit", "-q", "--allow-empty", "-m", message, cwd=cwd)
        return self.git("rev-parse", "HEAD", cwd=cwd)

    def make_series(self, tidy: bool = False) -> str:
        """Our release 44: a hook, an edit, platform code with a later fix, a lab experiment;
        or (tidy) the same already in the series order, which the tidy leaves as it is."""
        self.git("checkout", "-q", "-b", RELEASE, self.u44)
        paths = ("guard: paths\n\nPatch: guard-paths", {
            "grnetlab/upstream-paths.toml": PATHS_TOML,
            "grnetlab/upstream-base.toml": BASE_TOML.format(tag=T44, sha=self.u44)})
        if not tidy:
            self.commit(paths[0], **paths[1])
        self.commit("hook: H1\n\nPatch: hook-h1\nHook: H1", **{
            "settings.gradle.kts": SETTINGS_44.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}")})
        self.commit("meta: devbox lines\n\nPatch: meta-devbox",
                    **{".gitignore": DEVBOX_BLOCK + GITIGNORE_44})
        if tidy:
            self.commit(paths[0], **paths[1])
        self.commit("feature: a-core\n\nPatch: a-core", **{"grnetlab/platform/a-core/A.kt": "class A\n"})
        self.commit("lab: x\n\nPatch: lab-x", **{"grnetlab/lab/x/X.kt": "class X\n"})
        if not tidy:
            self.commit("feature: a-core: a fix\n\nPatch: a-core",
                        **{"grnetlab/platform/a-core/A.kt": "class A(val b: Int)\n"})
        tip = self.git("rev-parse", "HEAD")
        self.git("push", "-q", "origin", f"{RELEASE}:refs/heads/{RELEASE}")
        self.git("fetch", "-q", "origin")
        self.git("branch", "-q", "--set-upstream-to", f"origin/{RELEASE}")
        return tip

    def make_45(self, **files: str | None) -> str:
        """Upstream's release 45 on top of 44, made aside, so the working tree stays on ours."""
        side = self.root / "upstream"
        self.git("worktree", "add", "-q", "--detach", str(side), self.u44)
        sha = self.commit("upstream 45", cwd=side, **files)
        self.git("worktree", "remove", "--force", str(side))
        self.git("tag", T45, sha)
        return sha

    def port(self, *args: str, cwd: Path | None = None) -> tuple[int, str]:
        os.chdir(cwd or self.work)
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = port.main(list(args))
        return code, out.getvalue() + err.getvalue()

    def show(self, rev: str, path: str) -> str:
        return self.git("show", f"{rev}:{path}")

    def state(self, cwd: Path | None = None):
        return state.load(Path(self.git("rev-parse", "--absolute-git-dir", cwd=cwd)))

    def push_feat(self, name: str, base: str, message: str, **files: str) -> str:
        self.git("checkout", "-q", "-b", name, base)
        sha = self.commit(message, **files)
        self.git("push", "-q", "origin", name)
        self.git("checkout", "-q", RELEASE)
        return sha

    def merge_the_port(self) -> None:
        """What the maintainer's merge leaves: the new release branch with the port commit."""
        self.git("push", "-q", "origin", f"{PORT_BRANCH}:refs/heads/grnetlab/2026.12.45")

    def copy_of_port(self) -> Path:
        """The running port's own copy of the tools (in the git folder)."""
        return self.work / ".git" / "grnetlab-port" / "tools" / "port.py"

    def resolve_settings(self, text: str) -> None:
        self.write({"settings.gradle.kts": text})
        self.git("add", "settings.gradle.kts")


class CleanMoveTest(PortTest):
    def test_a_port_moves_tidies_proves_and_commits(self):
        old_tip = self.make_series()
        u45 = self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n",
                              ".gitignore": GITIGNORE_44 + "\n.idea/"})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("tidy: 6 commits -> 5; same tree (proven)", out)
        self.assertNotIn("FAIL", out)

        subjects = self.git("log", "--format=%s", f"{u45}..{PORT_BRANCH}").splitlines()
        self.assertEqual(subjects, [f"port: the series onto {T45}", "lab: x", "feature: a-core",
                                    "guard: paths", "meta: devbox lines", "hook: H1"])
        message = self.git("log", "-1", "--format=%B", PORT_BRANCH)
        self.assertIn(f"Ported-From: {old_tip}", message)
        self.assertIn("Patch: upstream-base", message)
        base = self.show(PORT_BRANCH, "grnetlab/upstream-base.toml")
        self.assertIn(f'base_tag = "{T45}"', base)
        self.assertIn(f'base_commit_id = "{u45}"', base)
        self.assertTrue(base.startswith("# The upstream release"))
        self.assertEqual(self.show(PORT_BRANCH, "core/Foo.kt"), "class Foo(val x: Int)")
        self.assertEqual(self.show(PORT_BRANCH, ".gitignore"),
                         (DEVBOX_BLOCK + GITIGNORE_44 + "\n.idea/").strip())
        self.assertEqual(self.show(PORT_BRANCH, "grnetlab/platform/a-core/A.kt"),
                         "class A(val b: Int)")
        # The old release is untouched, here and on origin.
        self.assertEqual(self.git("rev-parse", RELEASE), old_tip)
        self.assertEqual(self.git("rev-parse", RELEASE, cwd=self.origin), old_tip)
        self.assertEqual(self.state().phase, "committed")

        code, out = self.port("check")
        self.assertEqual(code, ExitCode.DONE, out)
        code, out = self.port("publish")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("the old release branch did not move", out)
        self.assertIn(f"git push origin 'refs/tags/{T45}'", out)
        self.assertIn(f"the pull request from {PORT_BRANCH} into grnetlab/2026.12.45", out)
        self.assertIn("origin is not on GitHub", out)  # a local folder here
        # What cannot be undone comes after the port branch, its build and the phone check.
        order = [f"git push -u origin {PORT_BRANCH}", "'Before the phone check'", f"'refs/tags/{T45}'",
                 ":refs/heads/grnetlab/2026.12.45", "the pull request from", "git tag -a",
                 f"from {RELEASE} to grnetlab/2026.12.45", "environment grnetlab-pr", "check --late"]
        self.assertEqual(sorted(order, key=out.index), order, out)
        # The tag's command, run as printed after the merge, marks the new release branch's tip.
        self.merge_the_port()
        tag = next(line for line in out.splitlines() if "git tag -a" in line)
        for command in tag.split("the maintainer: ")[1].split(" && "):
            self.git(*command.split()[1:])
        self.assertEqual(self.git("rev-parse", "grnetlab/2026.12.45-r1^{commit}", cwd=self.origin),
                         self.git("rev-parse", PORT_BRANCH))

    def test_a_series_too_long_for_one_pull_request_is_published_as_two_halves(self):
        self.make_series()
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        series = self.git("rev-list", "--reverse", f"{T45}..{PORT_BRANCH}").splitlines()
        with mock.patch.object(steps, "MERGE_LIMIT", len(series)):
            _, out = self.port("publish")
        self.assertIn(f"the pull request from {PORT_BRANCH} into", out)
        self.assertNotIn(f"{PORT_BRANCH}-1", out)

        with mock.patch.object(steps, "MERGE_LIMIT", len(series) - 1):
            code, out = self.port("publish")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertNotIn("the pull request from", out)
        # The printed commands, run as they are with the merge that GitHub does in between.
        commands = [line.strip().removeprefix("after that merge: ") for line in out.splitlines()]
        cut = next(c for c in commands if c.startswith("git branch "))
        move = next(c for c in commands if c.startswith("git fetch ") and "rebase --onto" in c)
        self.git(*cut.split()[1:])
        half = self.git("rev-list", "--count", f"{T45}..{PORT_BRANCH}-1")
        self.assertEqual(int(half), len(series) // 2)
        self.git("push", "-q", "origin", f"{PORT_BRANCH}-1:refs/heads/grnetlab/2026.12.45")
        for command in move.split(" && "):
            self.git(*command.split()[1:])
        self.git("diff", "--exit-code", PORT_BRANCH, f"{PORT_BRANCH}-2")
        rest = self.git("rev-list", "--count", f"origin/grnetlab/2026.12.45..{PORT_BRANCH}-2")
        self.assertEqual(int(half) + int(rest), len(series))

    def test_watched_paths_and_the_summary_are_reported(self):
        self.make_series()
        self.make_45(**{"core/Api.kt": "interface Api { fun x() }\n"})
        summary = self.root / "summary.md"
        code, out = self.port("start", T45, "--summary", str(summary))
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("core/Api.kt: changed - ours: the adapter", out)
        md = summary.read_text()
        self.assertIn("| every other path is the new release's | PASS |", md)
        self.assertIn("range-diff", md)
        self.assertIn("\nrange-diff (for reading):\n", out)  # in a terminal too

    def test_a_refused_run_says_why_in_the_summary(self):
        self.make_series()
        self.make_45(**{"CLAUDE.md": "upstream's\n"})
        summary = self.root / "summary.md"
        code, out = self.port("dry-run", "--onto", T45, "--summary", str(summary))
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        md = summary.read_text()
        self.assertIn("**port: cannot run (exit 2)**", md)
        self.assertIn("CLAUDE.md: the new release has a file in our own paths", md)

    def test_no_answer_and_a_bug_say_so_in_the_summary(self):
        self.make_series()
        cases = ((port.NoAnswer("origin did not answer"), "**port: NO ANSWER (exit 4)**"),
                 (RuntimeError("a bug"), "**port: stopped on an unexpected error (exit 4)**"))
        for i, (error, title) in enumerate(cases):
            summary = self.root / f"summary-{i}.md"
            with mock.patch.object(port.steps, "dry_run", side_effect=error):
                got, out = self.port("dry-run", "--onto", T44, "--summary", str(summary))
            self.assertEqual(got, ExitCode.INCOMPLETE, out)
            self.assertIn(title, summary.read_text())

    def test_a_summary_that_cannot_be_written_never_changes_the_exit_code(self):
        self.make_series()
        self.make_45(**{"CLAUDE.md": "upstream's\n"})
        missing = self.root / "no-such-folder" / "summary.md"
        code, out = self.port("dry-run", "--onto", T45, "--summary", str(missing))
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)  # the refusal, not a second error
        self.assertIn("cannot write", out)
        code, out = self.port("dry-run", "--onto", T44, "--summary", str(missing))
        self.assertEqual(code, ExitCode.DONE, out)  # a passing run stays a pass
        self.assertIn("cannot write", out)

    def test_a_series_in_order_is_moved_as_it_is(self):
        old_tip = self.make_series(tidy=True)
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("tidy: 5 commits -> 5; same tree (proven)", out)
        self.assertEqual(self.state().tidy_tip, old_tip)  # no commit rewritten by the tidy

    def test_the_user_s_rebase_settings_change_nothing(self):
        self.make_series(tidy=True)  # so a branch can point at a commit the move rewrites
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        inside = self.git("rev-parse", f"{RELEASE}~1")
        self.git("branch", "feat/pointing-inside", inside)
        self.git("config", "rebase.updateRefs", "true")
        self.git("config", "rebase.autoSquash", "true")
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertEqual(self.git("rev-parse", "feat/pointing-inside"), inside)


class TidyProofTest(PortTest):
    def test_a_tidy_that_would_change_the_tree_is_refused_before_anything_moves(self):
        old_tip = self.make_series()
        self.make_45()
        real = port.steps.plan.tidy

        def drops_the_last_commit(series, cfg):
            good = real(series, cfg)
            return TidyPlan(steps=good.steps[:-1], notes=good.notes)

        with mock.patch.object(port.steps.plan, "tidy", drops_the_last_commit):
            code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("does not give the same tree", out)
        self.assertIsNone(self.state())
        self.assertEqual(self.git("branch", "--list", "port/*"), "")
        self.assertEqual(self.git("rev-parse", "HEAD"), old_tip)


class ConflictTest(PortTest):
    def setUp(self):
        super().setUp()
        self.old_tip = self.make_series()
        # Upstream changes the line right after our hook: the move stops there.
        self.settings_45 = SETTINGS_44.replace('include(":app")', 'include(":app", ":new")')
        self.make_45(**{"settings.gradle.kts": self.settings_45})

    def test_a_conflict_stops_and_a_right_resolution_passes(self):
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CONFLICT, out)
        self.assertIn("settings.gradle.kts", out)
        self.assertIn("port.py continue", out)

        code, out = self.port("continue")  # nothing resolved yet
        self.assertEqual(code, ExitCode.CONFLICT, out)
        self.assertIn("still in conflict", out)

        self.resolve_settings(self.settings_45.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}"))
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertEqual(self.state().phase, "committed")

    def test_continue_from_the_run_s_copy_while_the_tools_are_not_checked_out(self):
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CONFLICT, out)
        copy = self.copy_of_port()
        self.assertIn(f"then: python3 {copy} continue", out)
        self.assertFalse((self.work / "grnetlab" / "tools").exists())  # as in a real hook conflict
        self.resolve_settings(self.settings_45.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}"))
        run = subprocess.run([sys.executable, str(copy), "continue"], cwd=self.work,
                             capture_output=True, text=True, timeout=300)
        self.assertEqual(run.returncode, ExitCode.DONE, run.stdout + run.stderr)
        self.assertEqual(self.state().phase, "committed")

    def test_abort_from_the_run_s_copy_removes_the_copy(self):
        self.port("start", T45)
        run = subprocess.run([sys.executable, str(self.copy_of_port()), "abort"], cwd=self.work,
                             capture_output=True, text=True, timeout=300)
        self.assertEqual(run.returncode, ExitCode.DONE, run.stdout + run.stderr)
        self.assertFalse((self.work / ".git" / "grnetlab-port").exists())
        self.assertEqual(self.git("rev-parse", "HEAD"), self.old_tip)

    def test_a_resolution_that_keeps_upstream_s_old_line_fails(self):
        self.port("start", T45)
        self.resolve_settings(SETTINGS_44.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}"))
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.FAILED, out)
        self.assertIn("loses upstream lines", out)
        self.assertNotEqual(self.state().phase, "committed")
        self.assertEqual(self.git("log", "-1", "--format=%s", PORT_BRANCH), "lab: x")
        self.assertIn(f"no port commit. next: `python3 {self.copy_of_port()} abort`, then `start`",
                      out)
        self.assertIn("(PORT-ROUTINE.md, 'A proof fails')", out)

    # Each proof's wiring in steps.py, end to end: one wrong move, and that proof's own FAIL.

    def assert_proof_failed(self, out: str, proof: str, note: str) -> None:
        self.assertRegex(out, rf"FAIL +{re.escape(proof)}\n( +- .*\n)*? +- .*{re.escape(note)}")

    def test_a_skipped_commit_fails_the_count_and_the_patch_ids(self):
        self.port("start", T45)
        self.git("rebase", "--skip")  # drops the hook commit; git applies the rest
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.FAILED, out)
        self.assert_proof_failed(out, "one commit for one commit", "a commit was dropped or added")
        self.assert_proof_failed(out, "every Patch id survived", "lost: hook-h1")
        self.assertNotEqual(self.state().phase, "committed")

    def test_a_file_of_ours_added_in_a_resolution_fails_our_files_proof(self):
        self.port("start", T45)
        self.write({"grnetlab/x.txt": "not in the series\n"})
        self.git("add", "grnetlab/x.txt")
        self.resolve_settings(self.settings_45.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}"))
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.FAILED, out)
        self.assert_proof_failed(out, "our own files are byte-identical", "grnetlab/x.txt added")

    def test_an_unlisted_upstream_file_changed_in_a_resolution_fails_two_proofs(self):
        self.port("start", T45)
        self.write({"core/Foo.kt": "class Foo(val changed: Int)\n"})
        self.git("add", "core/Foo.kt")
        self.resolve_settings(self.settings_45.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}"))
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.FAILED, out)
        self.assert_proof_failed(out, "each commit changes upstream files as before",
                                 "core/Foo.kt added now, not before")
        self.assert_proof_failed(out, "every other path is the new release's",
                                 "core/Foo.kt: differs from the new release")

    def test_a_resolution_that_drops_an_upstream_line_fails_per_commit_too(self):
        self.port("start", T45)
        dropped = self.settings_45.replace("pluginManagement {}\n", "")
        self.resolve_settings(dropped.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}"))
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.FAILED, out)
        self.assert_proof_failed(out, "each commit changes upstream files as before",
                                 "removed now, not before: 'pluginManagement {}'")
        self.assert_proof_failed(out, "upstream files carry exactly our lines",
                                 "loses upstream lines")

    def test_a_remembered_wrong_resolution_is_shown_and_still_fails(self):
        self.port("start", T45)
        self.resolve_settings(SETTINGS_44.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}"))
        self.port("continue")
        code, out = self.port("abort")
        self.assertEqual(code, ExitCode.DONE, out)

        code, out = self.port("start", T45)  # rerere replays the wrong resolution, unstaged
        self.assertEqual(code, ExitCode.CONFLICT, out)
        self.assertIn("settings.gradle.kts   (rerere filled it in: read it; if it is wrong, "
                      "`git rerere forget settings.gradle.kts` first", out)
        self.git("add", "settings.gradle.kts")
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.FAILED, out)
        self.assertIn("Files a remembered resolution (rerere) resolved", out)

    def test_a_corrected_remembered_resolution_is_remembered_once_forgotten(self):
        right = self.settings_45.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}")
        wrong = SETTINGS_44.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}")
        self.port("start", T45)
        self.resolve_settings(wrong)
        self.port("continue")
        self.port("abort")
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CONFLICT, out)
        self.assertEqual((self.work / "settings.gradle.kts").read_text(), wrong)
        self.git("rerere", "forget", "settings.gradle.kts")  # as the output and the doc say
        self.resolve_settings(right)
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.DONE, out)
        self.port("abort")
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CONFLICT, out)
        self.assertEqual((self.work / "settings.gradle.kts").read_text(), right)

    def test_abort_with_an_unreadable_state_file_names_the_branch_left(self):
        self.port("start", T45)
        (self.work / ".git" / "grnetlab-port" / "state.json").write_text("{not json")
        code, out = self.port("abort")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("unreadable", out)
        self.assertEqual(self.git("symbolic-ref", "--short", "HEAD"), PORT_BRANCH)
        self.assertIn(f"the local branch(es) {PORT_BRANCH} stay: `git switch {RELEASE}`, then "
                      f"`git branch -D {PORT_BRANCH}` before the next `start`", out)
        self.git("switch", "-q", RELEASE)  # the commands it names work
        self.git("branch", "-D", PORT_BRANCH)
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CONFLICT, out)

    def test_abort_puts_everything_back(self):
        self.port("start", T45)
        code, out = self.port("abort")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertEqual(self.git("symbolic-ref", "--short", "HEAD"), RELEASE)
        self.assertEqual(self.git("rev-parse", "HEAD"), self.old_tip)
        self.assertEqual(self.git("branch", "--list", PORT_BRANCH), "")
        self.assertIsNone(self.state())
        self.assertEqual(self.git("status", "--porcelain"), "")
        code, out = self.port("abort")
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)

    def test_a_second_start_is_refused_while_a_port_runs(self):
        self.port("start", T45)
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("already running", out)

    def test_check_waits_for_the_move(self):
        self.port("start", T45)
        code, out = self.port("check")
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("continue", out)


class PreflightTest(PortTest):
    def test_upstream_renamed_a_hook_file(self):
        self.make_series()
        self.make_45(**{"settings.gradle.kts": None, "settings.gradle": SETTINGS_44})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("settings.gradle.kts: gone from the new release (renamed to settings.gradle",
                      out)
        self.assertIn("(PORT-ROUTINE.md, 'A hook file upstream renamed')", out)
        self.assertIsNone(self.state())
        self.assertEqual(self.git("branch", "--list", PORT_BRANCH), "")

    def test_a_renamed_hook_file_the_series_does_not_change_is_only_reported(self):
        self.make_series()
        self.make_45(**{"settings.gradle.kts": None, "settings.gradle": SETTINGS_44})
        code, out = self.port("start", T45, "--retire", "hook-h1=upstream renamed the file")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("settings.gradle.kts: gone from the new release (renamed to settings.gradle); "
                      "the series does not change it", out)

    def test_upstream_added_a_file_in_our_own_paths(self):
        self.make_series()
        self.make_45(**{"CLAUDE.md": "upstream's\n"})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("CLAUDE.md: the new release has a file in our own paths", out)
        self.assertIn("(PORT-ROUTINE.md, 'A file upstream adds in our own paths')", out)

    def test_a_merge_commit_in_the_series_is_refused(self):
        self.make_series()
        self.git("checkout", "-q", "-b", "side", f"{RELEASE}~1")
        self.commit("feature: side\n\nPatch: side", **{"grnetlab/side": "x\n"})
        self.git("checkout", "-q", RELEASE)
        self.git("merge", "-q", "--no-ff", "-m", "merge\n\nPatch: side", "side")
        self.git("push", "-q", "origin", RELEASE)
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("straight line", out)

    def test_a_local_release_branch_behind_origin_is_fine(self):
        old_tip = self.make_series()
        self.git("reset", "-q", "--hard", f"{RELEASE}~1")
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertEqual(self.state().old_tip, old_tip)  # origin's tip, not the local one

    def test_a_local_release_branch_with_its_own_commits_is_refused(self):
        self.make_series()
        self.commit("feature: local only\n\nPatch: local", **{"grnetlab/local": "x\n"})
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn(f"has 1 commit(s) that origin's does not (`git log origin/{RELEASE}..{RELEASE}`)",
                      out)
        self.assertIn(f"`git checkout --detach` then `git branch -f {RELEASE} origin/{RELEASE}`", out)
        self.assertIsNone(self.state())

    def test_a_dirty_tree_is_refused(self):
        self.make_series()
        self.make_45()
        self.write({"core/Foo.kt": "changed\n"})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("uncommitted", out)

    def test_a_tag_that_is_not_here_says_how_to_fetch_it(self):
        self.make_series()
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn(f"git fetch --no-tags upstream tag '{T45}'", out)

    def test_open_work_on_origin_must_be_merged_or_parked(self):
        self.make_series()
        self.git("checkout", "-q", "-b", "feat/open", RELEASE)
        self.commit("feature: open\n\nPatch: open", **{"grnetlab/open": "x\n"})
        self.git("push", "-q", "origin", "feat/open")
        self.git("checkout", "-q", RELEASE)
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("feat/open: 1 commit(s) not in any release", out)
        code, out = self.port("start", T45, "--parked", "feat/open")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("Parked: feat/open", self.git("log", "-1", "--format=%B", PORT_BRANCH))

    def test_work_merged_into_an_older_release_is_not_open(self):
        # Release 43 had feat/old merged; release 44 has the same work folded into another
        # commit, so by content only release 43 has it.
        self.make_series()
        sha = self.push_feat("feat/old", self.u44, "feature: old\n\nPatch: a-core",
                             **{"grnetlab/old": "x\n"})
        self.git("push", "-q", "origin", f"{sha}:refs/heads/grnetlab/2026.12.43")
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.DONE, out)

    def test_an_unmerged_fix_with_a_known_patch_id_is_open(self):
        self.make_series()
        self.push_feat("feat/fix", RELEASE, "feature: a-core: another fix\n\nPatch: a-core",
                       **{"grnetlab/platform/a-core/A.kt": "class A(val b: Long)\n"})
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("feat/fix: 1 commit(s) not in any release", out)

    def test_a_branch_deleted_on_origin_is_not_open_work(self):
        self.make_series()
        self.push_feat("feat/gone", RELEASE, "feature: gone\n\nPatch: gone", **{"grnetlab/g": "x\n"})
        self.git("fetch", "-q", "origin")
        self.git("branch", "-q", "-D", "feat/gone", cwd=self.origin)  # deleted by someone else
        self.assertTrue(self.git("rev-parse", "-q", "--verify", "refs/remotes/origin/feat/gone"))
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.DONE, out)

    def test_a_move_git_refuses_to_begin_shows_git_s_own_words(self):
        self.make_series()
        self.make_45(**{"core/New.kt": "class New\n"})
        self.write({"core/New.kt": "mine, not tracked\n"})  # where the release adds a file
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("the move did not begin; git said:", out)
        self.assertIn("core/New.kt", out)
        self.assertNotIn("became empty", out)
        code, out = self.port("abort")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertEqual(self.git("branch", "--list", PORT_BRANCH), "")


class PortCommitTest(PortTest):
    """The port commit holds only the base file, on the port branch; a proof checks it."""

    def setUp(self):
        super().setUp()
        self.make_series()
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})

    def start_with_a_failed_proof(self) -> None:
        failed = port.steps.proofs.Proof("a proof", port.steps.Status.FAIL, ("made to fail",))
        with mock.patch.object(port.steps.proofs, "others_untouched", return_value=failed):
            code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.FAILED, out)
        self.assertEqual(self.state().phase, "moving")

    def test_continue_refuses_another_branch_and_a_dirty_index(self):
        self.start_with_a_failed_proof()
        self.git("checkout", "-q", RELEASE)
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn(f"the port commit goes on {PORT_BRANCH}, but {RELEASE} is checked out", out)
        self.assertEqual(self.git("rev-parse", RELEASE), self.git("rev-parse", f"origin/{RELEASE}"))

        self.git("checkout", "-q", PORT_BRANCH)
        self.write({"core/Foo.kt": "class Foo(val y: Int)\n"})
        self.git("add", "core/Foo.kt")
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("uncommitted changes", out)

        self.git("reset", "-q", "--hard")
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("PASS       the port commit changes only the base file", out)
        self.assertEqual(self.git("show", "--format=", "--name-only", PORT_BRANCH),
                         "grnetlab/upstream-base.toml")

    def test_a_refused_port_commit_puts_the_base_file_back(self):
        hook = self.work / ".git" / "hooks" / "pre-commit"
        hook.write_text("#!/bin/sh\necho refused by a hook >&2\nexit 1\n")
        hook.chmod(0o755)
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("refused by a hook", out)
        self.assertEqual(self.git("status", "--porcelain"), "")
        self.assertEqual(self.state().phase, "moving")
        hook.unlink()
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.DONE, out)

    def test_a_port_commit_stopped_at_the_time_limit_puts_the_base_file_back(self):
        hook = self.work / ".git" / "hooks" / "pre-commit"
        hook.write_text("#!/bin/sh\nsleep 5\n")
        hook.chmod(0o755)
        with mock.patch.object(port.steps, "COMMIT_TIMEOUT", 1):
            code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.INCOMPLETE, out)
        self.assertIn("NO ANSWER: the port commit did not finish within 1 s", out)
        self.assertIn("index.lock", out)
        time.sleep(5)  # the hook ends by itself
        self.assertEqual(self.git("status", "--porcelain"), "")
        self.assertEqual(self.state().phase, "moving")
        code, out = self.port("continue")  # git's locks are still there
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("git's index is locked", out)
        hook.unlink()
        for lock in (self.work / ".git").glob("*.lock"):
            lock.unlink()
        code, out = self.port("continue")
        self.assertEqual(code, ExitCode.DONE, out)

    def test_abort_keeps_a_port_branch_with_fixes_origin_does_not_have(self):
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        self.commit("feature: a-core: follows upstream\n\nPatch: a-core",
                    **{"grnetlab/platform/a-core/A.kt": "class A(val b: Int, val c: Int)\n"})
        code, out = self.port("abort")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn(f"kept the local branch {PORT_BRANCH}", out)
        self.assertIn("feature: a-core: follows upstream", out)
        self.assertTrue(self.git("rev-parse", "-q", "--verify", PORT_BRANCH))
        self.assertIsNone(self.state())

    def test_abort_keeps_a_port_branch_whose_port_commit_was_rewritten(self):
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        self.git("commit", "-q", "--amend", "-m", "port: rewritten\n\nPatch: upstream-base")
        code, out = self.port("abort")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn(f"kept the local branch {PORT_BRANCH}", out)
        self.assertTrue(self.git("rev-parse", "-q", "--verify", PORT_BRANCH))

    def test_fix_commits_after_the_port_commit_are_listed_not_proven(self):
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        self.commit("feature: a-core: follows upstream\n\nPatch: a-core",
                    **{"grnetlab/platform/a-core/A.kt": "class A(val b: Int, val c: Int)\n"})
        for command in ("check", "publish"):
            code, out = self.port(command)
            self.assertEqual(code, ExitCode.DONE, out)
            self.assertIn("Commits after the port commit", out)
            self.assertIn("feature: a-core: follows upstream", out)
            self.assertIn("PASS       the port commit changes only the base file", out)

    def test_a_port_commit_without_its_ported_from_line_fails_the_check(self):
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        self.git("commit", "-q", "--amend", "-m", "port: rewritten\n\nPatch: upstream-base")
        code, out = self.port("check")
        self.assertEqual(code, ExitCode.FAILED, out)
        self.assertIn("not exactly one commit with `Ported-From:", out)

    def test_a_port_commit_that_changes_more_fails_the_check(self):
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        self.write({"core/Foo.kt": "class Foo(val y: Int)\n"})
        self.git("commit", "-q", "-a", "--amend", "--no-edit")
        code, out = self.port("check")
        self.assertEqual(code, ExitCode.FAILED, out)
        self.assertIn("core/Foo.kt: changed by the port commit", out)


class RetireTest(PortTest):
    def test_a_hook_upstream_took_stops_the_move_and_retire_drops_it(self):
        self.make_series()
        self.make_45(**{"settings.gradle.kts": SETTINGS_44.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}")})
        code, out = self.port("start", T45)
        self.assertEqual(code, ExitCode.CONFLICT, out)
        self.assertIn("upstream may already have this change", out)
        self.assertIn("The previous cherry-pick is now empty", out)  # git's own words
        self.port("abort")

        code, out = self.port("start", T45, "--retire", "hook-h1=upstream 45 has it")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("retired: hook-h1", out)
        message = self.git("log", "-1", "--format=%B", PORT_BRANCH)
        self.assertIn("Retired: hook-h1 (upstream 45 has it)", message)

    def test_a_commit_that_needs_a_retired_one_is_named(self):
        self.make_series()
        self.commit("feature: a-core uses X\n\nPatch: a-core-x",
                    **{"grnetlab/lab/x/X.kt": "class X(val a: A)\n"})
        self.git("push", "-q", "origin", RELEASE)
        self.make_45()
        code, out = self.port("start", T45, "--retire", "lab-x=dropped")
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("feature: a-core uses X does not apply where the plan puts it (it changes "
                      "what a retired commit changed: retire its Patch id too", out)
        self.assertIsNone(self.state())

    def test_retire_names_an_id_of_the_series(self):
        self.make_series()
        self.make_45()
        code, out = self.port("start", T45, "--retire", "nope=x")
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)
        self.assertIn("no such Patch id", out)
        self.assertIsNone(self.state())


class OriginTest(PortTest):
    def setUp(self):
        super().setUp()
        self.old_tip = self.make_series()
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})

    def push_late_commit(self) -> str:
        other = self.root / "other"
        self.git("clone", "-q", "-b", RELEASE, str(self.origin), str(other), cwd=self.root)
        sha = self.commit("feature: late\n\nPatch: late", cwd=other, **{"grnetlab/late": "x\n"})
        self.git("push", "-q", "origin", RELEASE, cwd=other)
        return sha

    def test_origin_moved_before_publish(self):
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        self.push_late_commit()
        code, out = self.port("publish")
        self.assertEqual(code, ExitCode.FAILED, out)
        self.assertIn("the port started from", out)
        self.assertNotIn("git push", out)

    def test_check_late_before_the_merge_is_not_a_pass(self):
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        code, out = self.port("check", "--late")
        self.assertEqual(code, ExitCode.INCOMPLETE, out)
        self.assertIn("SKIP       the port is not merged", out)
        self.assertIsNotNone(self.state())

    def test_check_late_lists_work_that_reached_the_old_branch(self):
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        self.merge_the_port()
        self.push_late_commit()
        code, out = self.port("check", "--late")
        self.assertEqual(code, ExitCode.FAILED, out)
        self.assertIn("feature: late", out)
        self.assertIsNotNone(self.state())

    def test_late_work_moved_onto_the_new_release_lets_the_port_end(self):
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        late = self.push_late_commit()
        self.merge_the_port()
        self.git("fetch", "-q", "origin")
        self.git("checkout", "-q", "-b", "feat/late", PORT_BRANCH)
        self.git("cherry-pick", late)  # as the routine says, then merged
        self.git("push", "-q", "origin", "feat/late:grnetlab/2026.12.45")
        code, out = self.port("check", "--late")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("the port is finished", out)

    def test_check_late_that_passes_after_the_merge_ends_the_port(self):
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        self.merge_the_port()
        code, out = self.port("check", "--late")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("the port is finished", out)
        self.assertIsNone(self.state())
        code, out = self.port("check")
        self.assertEqual(code, ExitCode.CANNOT_RUN, out)

    def test_no_answer_from_origin_is_neither_pass_nor_fail(self):
        self.git("config", "remote.origin.uploadpack", "sleep 5; git-upload-pack")
        with mock.patch.object(gitio, "NETWORK_TIMEOUT", 1):
            began = time.monotonic()
            code, out = self.port("start", T45)
            self.assertLess(time.monotonic() - began, 4, "the time limit did not hold")
        self.assertEqual(code, ExitCode.INCOMPLETE, out)
        self.assertIn("NO ANSWER", out)
        self.assertIsNone(self.state())

    def test_no_answer_at_publish(self):
        self.assertEqual(self.port("start", T45)[0], ExitCode.DONE)
        self.git("config", "remote.origin.uploadpack", "sleep 5; git-upload-pack")
        with mock.patch.object(gitio, "NETWORK_TIMEOUT", 1):
            code, out = self.port("publish")
        self.assertEqual(code, ExitCode.INCOMPLETE, out)
        self.assertIn("NO ANSWER", out)


class DryRunTest(PortTest):
    def test_a_dry_run_leaves_the_repository_as_it_was(self):
        self.make_series()
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        refs = self.git("for-each-ref")
        code, out = self.port("dry-run", "--onto", T45)
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn(f"port dry run {RELEASE} -> {T45}", out)
        self.assertEqual(self.git("for-each-ref"), refs)
        self.assertIsNone(self.state())
        self.assertFalse((self.work / ".git" / "rr-cache").exists())

    def test_a_dry_run_says_when_a_port_is_due(self):
        self.make_series()
        summary = self.root / "summary.md"
        code, out = self.port("dry-run", "--onto", self.u44, "--summary", str(summary))
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertNotIn("Port due", out)
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        code, out = self.port("dry-run", "--onto", self.u44, "--summary", str(summary))
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn(f"Port due: upstream released {T45} (our base: {T44})", out)
        self.assertIn(f"**Port due: upstream released {T45}", summary.read_text())

    def test_a_dry_run_onto_a_commit_that_is_not_a_tag_makes_no_port_commit(self):
        self.make_series()
        u45 = self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        self.git("tag", "-d", T45)
        code, out = self.port("dry-run", "--onto", u45)
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIn("none: the target is not a release tag", out)

    def test_a_kept_dry_run_stops_at_a_conflict_and_continues_there(self):
        self.make_series()
        settings_45 = SETTINGS_44.replace('include(":app")', 'include(":app", ":new")')
        self.make_45(**{"settings.gradle.kts": settings_45})
        keep = self.root / "kept"
        code, out = self.port("dry-run", "--onto", T45, "--keep", str(keep))
        self.assertEqual(code, ExitCode.CONFLICT, out)
        self.assertIn(f"kept: {keep}", out)
        self.write({"settings.gradle.kts": settings_45.replace(ANCHOR, f"{ANCHOR}\n{HOOK_LINE}")},
                   cwd=keep)
        self.git("add", "settings.gradle.kts", cwd=keep)
        code, out = self.port("continue", cwd=keep)
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertIsNone(self.state())  # the real repository knows nothing of it

    def test_a_round_trip_gives_back_the_same_tree(self):
        old_tip = self.make_series()
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        there, back = self.root / "there", self.root / "back"
        code, out = self.port("dry-run", "--onto", T45, "--keep", str(there))
        self.assertEqual(code, ExitCode.DONE, out)
        code, out = self.port("dry-run", "--onto", T44, "--from", "port/dry-run", "--keep",
                              str(back), cwd=there)  # from inside the kept clone
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertEqual(self.git("rev-parse", "HEAD^{tree}", cwd=back),
                         self.git("rev-parse", f"{old_tip}^{{tree}}"))

    def test_a_relative_keep_folder_is_where_the_user_ran_the_command(self):
        self.make_series()
        self.make_45(**{"core/Foo.kt": "class Foo(val x: Int)\n"})
        code, out = self.port("dry-run", "--onto", T45, "--keep", "../../kept",
                              cwd=self.work / "core")
        self.assertEqual(code, ExitCode.DONE, out)
        self.assertTrue((self.root / "kept" / ".git").is_dir(), out)


if __name__ == "__main__":
    unittest.main()
