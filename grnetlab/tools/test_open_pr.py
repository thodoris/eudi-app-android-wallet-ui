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
"""Tests for open_pr.py with a fake GitHub API.

Run: python3 -m unittest grnetlab/tools/test_open_pr.py
"""

from __future__ import annotations

import importlib.util
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location("open_pr", Path(__file__).with_name("open_pr.py"))
open_pr = importlib.util.module_from_spec(spec)
sys.modules["open_pr"] = open_pr
spec.loader.exec_module(open_pr)

REPO = "thodoris/eudi-app-android-wallet-ui"
ENV = {"REPO": REPO, "HEAD_REPO": REPO, "BRANCH": "feat/topic", "BASE": "grnetlab/2026.12.44",
       "HEAD_SHA": "b" * 40, "GITHUB_TOKEN": "read-token", "PR_TOKEN": "write-token"}


def routine(env):
    return False, ""


def flagged(env):
    return True, ".github/workflows/x.yml: a change to the checks"


def unknown(env):
    return None, "the guard did not run"


def run_opener(env, fake, classify=routine):
    return open_pr.run(env, fake, classify)


AUTO_ON_PR = {"number": 4, "node_id": "PR_4", "auto_merge": {"merge_method": "rebase"}}
RULES_READY = [{"type": "required_status_checks", "parameters": {"required_status_checks": [
    {"context": c} for c in ("build-and-test", "guard-pr", "guard-base")]}}]


def commit(subject: str, sha: str = "a" * 40) -> dict:
    return {"sha": sha, "commit": {"message": f"{subject}\n\nbody\n\nPatch: x"}}


def runs(**states) -> dict:
    """check-runs answer: name=conclusion, or name=[conclusion, ...] for several runs."""
    out = [{"name": n, "status": "completed", "conclusion": c}
           for n, cs in states.items() for c in (cs if isinstance(cs, list) else [cs])]
    return {"total_count": len(out), "check_runs": out}


ALL_GREEN = runs(**{"build-and-test": "success", "guard-pr": "success", "guard-base": "success"})
CLEAN = {"errors": [{"message": "Pull request Pull request is in clean status"}]}


class FakeApi:
    def __init__(self, open_prs=None, commits=None, rules=None, graphql=None, fail=None,
                 check_runs=None, merge=None):
        self.open_prs = open_prs or []
        self.commits = [commit("docs: one")] if commits is None else commits
        self.rules = RULES_READY if rules is None else rules
        self.graphql = graphql or {"data": {}}
        self.fail = fail or {}
        self.check_runs = ALL_GREEN if check_runs is None else check_runs
        self.merge = {"merged": True, "sha": "c" * 40} if merge is None else merge
        self.calls = []

    def __call__(self, method, path, token, body=None):
        self.calls.append((method, path, token, body))
        for prefix, status in self.fail.items():
            if path.startswith(prefix):
                raise open_pr.ApiError(status, "refused")
        if method == "GET" and "/pulls?" in path:
            return self.open_prs
        if "/compare/" in path:
            return {"commits": self.commits}
        if method == "POST" and path.endswith("/pulls"):
            return {"number": 5, "node_id": "PR_node", "html_url": "https://example/pull/5",
                    "head": {"sha": "b" * 40}, "auto_merge": None}
        if "/rules/branches/" in path:
            return self.rules
        if path == "/graphql":
            return self.graphql
        if method == "GET" and "/check-runs" in path:
            return self.check_runs
        if method == "PUT" and path.endswith("/merge"):
            return self.merge
        raise AssertionError(path)

    def merges(self):
        return [c for c in self.calls if c[0] == "PUT" and c[1].endswith("/merge")]

    def posts(self, path_end):
        return [c for c in self.calls if c[0] == "POST" and c[1].endswith(path_end)]


class OpenPr(unittest.TestCase):
    def test_opens_pr_and_turns_on_auto_merge(self):
        fake = FakeApi()
        code, lines = run_opener(ENV, fake)
        self.assertEqual(code, 0, lines)
        (_, _, token, body), = fake.posts("/pulls")
        self.assertEqual(token, "write-token")
        self.assertEqual((body["head"], body["base"], body["title"]),
                         ("feat/topic", "grnetlab/2026.12.44", "docs: one"))
        (_, _, token, gql), = fake.posts("/graphql")
        self.assertEqual((token, gql["variables"]["id"]), ("write-token", "PR_node"))
        self.assertIn("REBASE", gql["query"])
        self.assertIn("expectedHeadOid: $head", gql["query"])
        self.assertEqual(gql["variables"]["head"], "b" * 40)

    def test_reads_use_the_read_token(self):
        fake = FakeApi()
        run_opener(ENV, fake)
        for method, path, token, _ in fake.calls:
            if method == "GET":
                self.assertEqual(token, "read-token", path)

    def test_title_of_several_commits(self):
        fake = FakeApi(commits=[commit("guard: a", "1" * 40), commit("ci: b", "2" * 40)])
        run_opener(ENV, fake)
        body = fake.posts("/pulls")[0][3]
        self.assertEqual(body["title"], "guard: a (+1 more)")
        self.assertIn("- ci: b (22222222)", body["body"])
        self.assertIn("ruleset bypass", body["body"])

    def test_existing_pr_is_not_opened_again(self):
        fake = FakeApi(open_prs=[{"number": 4, "node_id": "PR_4", "auto_merge": None}])
        code, lines = run_opener(ENV, fake)
        self.assertEqual(code, 0)
        self.assertEqual(fake.posts("/pulls"), [])
        self.assertEqual(fake.posts("/graphql")[0][3]["variables"]["id"], "PR_4")

    def test_no_auto_merge_without_required_checks(self):
        rules = [{"type": "required_status_checks", "parameters": {"required_status_checks": [
            {"context": "build-and-test"}]}}, {"type": "pull_request"}]
        fake = FakeApi(rules=rules)
        code, lines = run_opener(ENV, fake)
        self.assertEqual(code, 0)
        self.assertEqual(fake.posts("/graphql"), [])
        self.assertIn("guard-pr, guard-base", lines[-1])

    def test_no_auto_merge_when_rules_cannot_be_read(self):
        fake = FakeApi(fail={f"/repos/{REPO}/rules/": 403})
        code, lines = run_opener(ENV, fake)
        self.assertEqual(code, 0)
        self.assertEqual(fake.posts("/graphql"), [])
        self.assertIn("could not be read", lines[-1])

    def test_auto_merge_error_fails(self):
        fake = FakeApi(graphql={"errors": [{"message": "Resource not accessible by personal "
                                                       "access token"}]})
        code, lines = run_opener(ENV, fake)
        self.assertEqual(code, 1)
        self.assertIn("Resource not accessible", lines[-1])
        self.assertIn("Contents: Read and write", lines[-1])

    def test_already_green_routine_pr_is_merged_pinned_to_the_judged_commit(self):
        fake = FakeApi(graphql=CLEAN)
        code, lines = run_opener(ENV, fake)
        self.assertEqual(code, 0, lines)
        self.assertIn("Merged (rebase) through the REST API", lines[-1])
        (_, path, token, body), = fake.merges()
        self.assertEqual((path, token), (f"/repos/{REPO}/pulls/5/merge", "write-token"))
        self.assertEqual(body, {"merge_method": "rebase", "sha": "b" * 40})
        reads = [c for c in fake.calls if "/check-runs" in c[1]]
        self.assertEqual([(c[1], c[2]) for c in reads],
                         [(f"/repos/{REPO}/commits/{'b' * 40}/check-runs?filter=all&per_page=100", "read-token")])

    def test_already_green_pr_is_not_merged_unless_every_required_check_passed(self):
        cases = {
            "guard-base failed": runs(**{"build-and-test": "success", "guard-pr": "success",
                                         "guard-base": "failure"}),
            "a same-named pass does not hide a failure": runs(**{
                "build-and-test": "success", "guard-pr": "success",
                "guard-base": ["failure", "success"]}),
            "a check missing": runs(**{"build-and-test": "success", "guard-pr": "success"}),
            "a check still running": {"total_count": 3, "check_runs": [
                {"name": "build-and-test", "status": "in_progress", "conclusion": None},
                {"name": "guard-pr", "status": "completed", "conclusion": "success"},
                {"name": "guard-base", "status": "completed", "conclusion": "success"}]},
            "more runs than one page": {**ALL_GREEN, "total_count": 101},
        }
        for name, answer in cases.items():
            with self.subTest(name):
                fake = FakeApi(graphql=CLEAN, check_runs=answer)
                code, lines = run_opener(ENV, fake)
                self.assertEqual((code, fake.merges()), (0, []), lines)
                self.assertIn("Not merged", lines[-1])

    def test_already_green_pr_is_not_merged_when_checks_cannot_be_read(self):
        fake = FakeApi(graphql=CLEAN, fail={f"/repos/{REPO}/commits/": 403})
        code, lines = run_opener(ENV, fake)
        self.assertEqual((code, fake.merges()), (0, []), lines)
        self.assertIn("could not be read", lines[-1])

    def test_rest_merge_refused_names_both_token_permissions(self):
        fake = FakeApi(graphql=CLEAN, fail={f"/repos/{REPO}/pulls/5/merge": 403})
        code, lines = run_opener(ENV, fake)
        self.assertEqual(code, 1, lines)
        self.assertIn("Contents: Read and write and Pull requests: Read and write", lines[-1])

    def test_rest_merge_after_the_head_moved_is_left_to_the_next_run(self):
        fake = FakeApi(graphql=CLEAN, fail={f"/repos/{REPO}/pulls/5/merge": 409})
        code, lines = run_opener(ENV, fake)
        self.assertEqual(code, 0, lines)
        self.assertIn("head moved", lines[-1])

    def test_rest_merge_not_done_fails(self):
        fake = FakeApi(graphql=CLEAN, merge={"merged": False, "message": "no"})
        self.assertEqual(run_opener(ENV, fake)[0], 1)

    def test_flagged_green_pr_is_never_merged(self):
        fake = FakeApi(graphql=CLEAN)
        code, lines = run_opener(ENV, fake, flagged)
        self.assertEqual((code, fake.merges(), fake.posts("/graphql")), (0, [], []), lines)

    def test_clean_status_with_another_error_still_fails(self):
        fake = FakeApi(graphql={"errors": [{"message": "Pull request is in clean status"},
                                           {"message": "Something else"}]})
        self.assertEqual(run_opener(ENV, fake)[0], 1)

    def test_auto_merge_already_on_is_left_alone(self):
        fake = FakeApi(open_prs=[AUTO_ON_PR])
        code, lines = run_opener(ENV, fake)
        self.assertEqual((code, fake.posts("/graphql")), (0, []))
        self.assertIn("already on", lines[-1])

    def test_flagged_change_gets_no_auto_merge(self):
        fake = FakeApi()
        code, lines = run_opener(ENV, fake, flagged)
        self.assertEqual(code, 0)
        self.assertEqual(len(fake.posts("/pulls")), 1)  # the PR is still opened
        self.assertEqual(fake.posts("/graphql"), [])
        self.assertIn("ruleset bypass", lines[-1])
        self.assertIn("a change to the checks", lines[-1])

    def test_unknown_counts_as_flagged(self):
        for classify in (unknown, lambda env: (_ for _ in ()).throw(OSError("git missing"))):
            fake = FakeApi()
            code, lines = run_opener(ENV, fake, classify)
            self.assertEqual((code, fake.posts("/graphql")), (0, []))
            self.assertIn("not known to be routine", lines[-1])

    def test_auto_merge_turned_off_when_a_push_makes_the_pr_flagged(self):
        fake = FakeApi(open_prs=[AUTO_ON_PR])
        code, lines = run_opener(ENV, fake, flagged)
        self.assertEqual(code, 0, lines)
        (_, _, token, gql), = fake.posts("/graphql")
        self.assertIn("disablePullRequestAutoMerge", gql["query"])
        self.assertEqual(token, "write-token")
        self.assertIn("turned off", lines[-1])

    def test_failure_to_turn_auto_merge_off_fails(self):
        fake = FakeApi(open_prs=[AUTO_ON_PR],
                       graphql={"errors": [{"message": "nope"}]})
        self.assertEqual(run_opener(ENV, fake, flagged)[0], 1)

    def test_the_pr_head_is_judged_not_the_event_commit(self):
        seen = []

        def record(env):
            seen.append(env["HEAD_SHA"])
            return False, ""
        newer = "c" * 40
        fake = FakeApi(open_prs=[{"number": 4, "node_id": "PR_4", "auto_merge": None,
                                  "head": {"sha": newer}}])
        code, lines = run_opener(ENV, fake, record)
        self.assertEqual(code, 0, lines)
        self.assertEqual(seen, [newer])
        self.assertEqual(fake.posts("/graphql")[0][3]["variables"]["head"], newer)
        self.assertIn("judging the head", lines[1])

    def test_stale_run_cannot_enable_auto_merge_for_a_flagged_head(self):
        def by_commit(env):
            return (env["HEAD_SHA"] == "c" * 40), "a change to the checks"
        fake = FakeApi(open_prs=[{"number": 4, "node_id": "PR_4", "auto_merge": None,
                                  "head": {"sha": "c" * 40}}])
        # The event is for the older routine commit b...; the head is the flagged c...
        code, lines = run_opener(ENV, fake, by_commit)
        self.assertEqual((code, fake.posts("/graphql")), (0, []))
        self.assertIn("Auto-merge stays off", lines[-1])

    def test_expired_token_names_the_secret(self):
        code, lines = run_opener(ENV, FakeApi(fail={f"/repos/{REPO}/pulls": 401}))
        self.assertEqual(code, 1)
        self.assertIn("GRNETLAB_PR_TOKEN is wrong or expired", lines[-1])

    def test_existing_pr_search_is_limited_to_the_base(self):
        fake = FakeApi()
        run_opener(ENV, fake)
        search = [c[1] for c in fake.calls if "/pulls?" in c[1]][0]
        self.assertIn("&base=grnetlab%2F2026.12.44", search)

    def test_skips(self):
        for env, why in (({**ENV, "HEAD_REPO": "someone/else"}, "push came from"),
                         ({**ENV, "BRANCH": "grnetlab/2026.12.44"}, "not a feat/"),
                         ({**ENV, "BRANCH": "feat/$(id)"}, "not a feat/"),
                         ({**ENV, "BRANCH": "main"}, "not a feat/")):
            fake = FakeApi()
            code, lines = run_opener(env, fake)
            self.assertEqual((code, fake.calls), (0, []), env)
            self.assertIn(why, lines[0])

    def test_branch_without_commits_skipped(self):
        fake = FakeApi(commits=[])
        code, lines = run_opener(ENV, fake)
        self.assertEqual(code, 0)
        self.assertEqual(fake.posts("/pulls"), [])

    def test_missing_token_fails(self):
        code, lines = run_opener({**ENV, "PR_TOKEN": ""}, FakeApi())
        self.assertEqual(code, 1)
        self.assertIn("GRNETLAB_PR_TOKEN", lines[0])

    def test_unexpected_default_branch_fails(self):
        code, _ = run_opener({**ENV, "BASE": "main"}, FakeApi())
        self.assertEqual(code, 1)

    def test_open_failure_fails(self):
        code, lines = run_opener(ENV, FakeApi(fail={f"/repos/{REPO}/pulls": 403}))
        self.assertEqual(code, 1)
        self.assertIn("could not find or open", lines[-1])

    def test_branch_names_are_encoded_in_paths(self):
        fake = FakeApi()
        run_opener(ENV, fake)
        paths = [c[1] for c in fake.calls]
        self.assertTrue(any("head=thodoris%3Afeat%2Ftopic" in p for p in paths), paths)
        self.assertTrue(any(p.endswith("/rules/branches/grnetlab%2F2026.12.44") for p in paths))


GIT_ENV = {"GIT_AUTHOR_NAME": "t", "GIT_AUTHOR_EMAIL": "t@example.org",
           "GIT_COMMITTER_NAME": "t", "GIT_COMMITTER_EMAIL": "t@example.org",
           "GIT_CONFIG_GLOBAL": os.devnull, "GIT_CONFIG_NOSYSTEM": "1"}


class Api(unittest.TestCase):
    def test_network_error_becomes_api_error(self):
        old = os.environ.get("GITHUB_API_URL")
        os.environ["GITHUB_API_URL"] = "http://127.0.0.1:9"
        try:
            with self.assertRaises(open_pr.ApiError):
                open_pr.api("GET", "/x", "token")
        finally:
            if old is None:
                os.environ.pop("GITHUB_API_URL")
            else:
                os.environ["GITHUB_API_URL"] = old


class GuardG8(unittest.TestCase):
    """guard_g8 on real repositories: the pushed branch is fetched as data and judged by G8."""

    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp(prefix="open-pr-"))
        self.addCleanup(shutil.rmtree, self.tmp, True)
        self.env = {**os.environ, **GIT_ENV}
        self.origin = self.tmp / "origin"
        self.origin.mkdir()
        self.git("init", "-q", "-b", "grnetlab/2026.12.44", cwd=self.origin)
        self.write(self.origin, "README.md", "upstream\n")
        self.git("add", "-A", cwd=self.origin)
        self.git("commit", "-q", "-m", "upstream", cwd=self.origin)
        base = self.git("rev-parse", "HEAD", cwd=self.origin).strip()
        self.write(self.origin, "grnetlab/upstream-paths.toml",
                   '[own]\npaths = ["grnetlab/**", ".github/workflows/grnetlab-*.yml"]\n')
        self.write(self.origin, "grnetlab/upstream-base.toml",
                   f'base_tag = ""\nbase_commit_id = "{base}"\n')
        self.git("add", "-A", cwd=self.origin)
        self.git("commit", "-q", "-m", "guard: paths\n\nPatch: paths", cwd=self.origin)
        self.clone = self.tmp / "clone"
        self.git("clone", "-q", str(self.origin), str(self.clone), cwd=self.tmp)

    def git(self, *args, cwd):
        return subprocess.run(["git", *args], cwd=cwd, env=self.env, check=True,
                              capture_output=True, text=True).stdout

    def write(self, root, rel, text):
        path = root / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)

    def push_branch(self, rel, text):
        self.git("switch", "-q", "-c", "feat/x", cwd=self.origin)
        self.write(self.origin, rel, text)
        self.git("add", "-A", cwd=self.origin)
        self.git("commit", "-q", "-m", "docs: x\n\nPatch: x", cwd=self.origin)
        head = self.git("rev-parse", "HEAD", cwd=self.origin).strip()
        self.git("switch", "-q", "grnetlab/2026.12.44", cwd=self.origin)
        return head

    def classify(self, head, **extra):
        old = os.getcwd()
        os.chdir(self.clone)
        try:
            return open_pr.guard_g8({"BRANCH": "feat/x", "HEAD_SHA": head, **extra})
        finally:
            os.chdir(old)

    def test_routine_change(self):
        head = self.push_branch("grnetlab/notes.txt", "a note\n")
        self.assertEqual(self.classify(head), (False, ""))

    def test_workflow_change_is_flagged(self):
        head = self.push_branch(".github/workflows/grnetlab-ci.yml", "name: x\n")
        flagged, why = self.classify(head)
        self.assertTrue(flagged, why)
        self.assertIn("a change to the checks", why)

    def test_bad_branch_is_not_known(self):
        head = self.push_branch("grnetlab/notes.txt", "a note\n")
        self.assertEqual(self.classify(head, BRANCH="main"),
                         (None, "no valid branch name ('main')"))
        self.assertIsNone(self.classify(head, BRANCH="feat/x --upload-pack=y")[0])

    def test_unknown_commit_is_not_known(self):
        self.push_branch("grnetlab/notes.txt", "a note\n")
        flagged, why = self.classify("c" * 40)
        self.assertIsNone(flagged)


if __name__ == "__main__":
    unittest.main()
