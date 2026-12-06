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
"""Opens the pull request for a pushed feat/ branch and turns on auto-merge for a routine change.

Runs in .github/workflows/grnetlab-open-pr.yml, which GitHub starts (workflow_run) from the
default branch when the CI of a push starts, never from the pushed branch: a branch cannot change
what is done with the token. The token GRNETLAB_PR_TOKEN is an environment secret (environment
grnetlab-pr, whose only deployment branch is the current default branch), so a pushed branch's
own workflows cannot read it.

- The pull request goes from the branch into the default branch (the current grnetlab/<release>),
  titled after the branch's first commit, opened with the token so that the checks run on it (a
  pull request opened with the workflow's own token starts no checks).
- Auto-merge (rebase) is turned on only for a routine change, and only while the default
  branch's rules require the checks in REQUIRED. A flagged change (the default branch's guard,
  G8, run on the pushed commits as data: changes to the checks, a new upstream file, a new
  library) gets no auto-merge, and auto-merge is turned off if a push makes a pull request
  flagged. This is a courtesy, not the safeguard: the required check guard-base always fails
  for a flagged change, and the maintainer merges it with the ruleset's bypass (see ADR-0003,
  Consequences).
- Each push, and each re-run of a push's CI, turns auto-merge back on for a routine pull
  request; to hold one, close it and push no more to the branch (the next push opens a new
  one).
- It judges the pull request's head as it is when it runs; turning auto-merge on fails if the
  head has moved since (expectedHeadOid).
- A routine pull request whose checks finished before it ran (already green) gets no auto-merge:
  GitHub refuses it. The opener then merges it itself (REST, rebase), pinned to the commit it
  judged, and only after it has read every required check as passed on that commit: its token
  acts as the maintainer, who may bypass the rules, so GitHub would not stop a merge past a
  failed check. A check not yet green leaves the pull request open, with exit code 0.

Environment: REPO, HEAD_REPO, BRANCH, HEAD_SHA, BASE, GITHUB_TOKEN (reads; needs Checks: read),
PR_TOKEN (writes), optional GITHUB_API_URL, GITHUB_STEP_SUMMARY. Exit code 1 when something
needed failed.
"""

from __future__ import annotations

import json
import os
import re
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

REQUIRED = ("build-and-test", "guard-pr", "guard-base")
BRANCH_RE = re.compile(r"^feat/[A-Za-z0-9][A-Za-z0-9._/-]*$")
BASE_RE = re.compile(r"^grnetlab/\d{4}\.\d{2}\.\d+$")


class ApiError(Exception):
    def __init__(self, status: int, message: str):
        super().__init__(f"HTTP {status}: {message}")
        self.status = status


def api(method: str, path: str, token: str, body: dict | None = None):
    """One GitHub API call; returns the decoded JSON. Raises ApiError."""
    url = os.environ.get("GITHUB_API_URL", "https://api.github.com") + path
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(url, data=data, method=method, headers={
        "Accept": "application/vnd.github+json",
        "Authorization": f"Bearer {token}",
        "X-GitHub-Api-Version": "2022-11-28",
        "User-Agent": "grnetlab-open-pr",
    })
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            raw = resp.read()
            return json.loads(raw) if raw else None
    except urllib.error.HTTPError as e:
        raise ApiError(e.code, e.read().decode(errors="replace")[:500]) from e
    except (urllib.error.URLError, TimeoutError, json.JSONDecodeError) as e:
        raise ApiError(0, f"{type(e).__name__}: {e}") from e


def q(text: str) -> str:
    return urllib.parse.quote(text, safe="")


def title_of(commits: list[dict]) -> str:
    first = commits[0]["commit"]["message"].splitlines()[0]
    return first if len(commits) == 1 else f"{first} (+{len(commits) - 1} more)"


def body_of(branch: str, commits: list[dict]) -> str:
    lines = [f"Opened automatically when `{branch}` was pushed.", "", "Commits:"]
    lines += [f"- {c['commit']['message'].splitlines()[0]} ({c['sha'][:8]})" for c in commits]
    lines += ["", "Merges itself (rebase) when the required checks pass. Changes to the checks, a "
                  "new upstream file or a new library are merged by the maintainer (ruleset "
                  "bypass)."]
    return "\n".join(lines)


def required_checks(rules: list[dict]) -> set[str]:
    found = set()
    for rule in rules or []:
        if rule.get("type") == "required_status_checks":
            for check in rule.get("parameters", {}).get("required_status_checks", []):
                found.add(check.get("context"))
    return found


def guard_g8(env: dict) -> tuple[bool | None, str]:
    """Is the pushed commit one of the flagged kinds? Runs the default branch's guard (G8) on the
    pushed commits, fetched as data. (True, why) flagged; (False, "") routine; (None, why) when
    it could not tell, which counts as flagged."""
    branch, head = env.get("BRANCH", ""), env.get("HEAD_SHA", "")
    if not re.fullmatch(r"[0-9a-f]{40}", head):
        return None, f"no valid commit id ({head!r})"
    if not BRANCH_RE.match(branch):
        return None, f"no valid branch name ({branch!r})"
    clean = {k: v for k, v in os.environ.items() if k not in ("PR_TOKEN", "GITHUB_TOKEN")}
    fetch = subprocess.run(["git", "fetch", "--no-tags", "origin",
                            f"+refs/heads/{branch}:refs/remotes/pushed/head"],
                           capture_output=True, text=True, timeout=120, env=clean)
    if fetch.returncode != 0 or subprocess.run(["git", "cat-file", "-e", f"{head}^{{commit}}"],
                                               env=clean).returncode:
        return None, "the commit could not be fetched: " + fetch.stderr.strip()[-300:]
    base = subprocess.run(["git", "rev-parse", "HEAD"], capture_output=True, text=True,
                          env=clean).stdout.strip()
    guard = Path(__file__).with_name("guard.py")
    result = subprocess.run([sys.executable, str(guard), "--base", base, "--head", head,
                             "--only", "G8", "--ci"], capture_output=True, text=True, timeout=120,
                            env=clean)
    if result.returncode == 0:
        return False, ""
    if result.returncode == 1:
        notes = [line.strip("- ").strip() for line in result.stdout.splitlines()
                 if line.startswith("        - ")]
        return True, "; ".join(notes) or "flagged by G8"
    return None, "the guard did not run: " + (result.stderr or result.stdout).strip()[-300:]


def graphql(call, token: str, name: str, node_id: str, head: str = "") -> list[str]:
    """Runs enablePullRequestAutoMerge (only for the commit `head`, which was judged) or
    disablePullRequestAutoMerge; returns error messages."""
    variables = {"id": node_id}
    if name.startswith("enable"):
        params = "$id: ID!, $head: GitObjectID!"
        extra = ", mergeMethod: REBASE, expectedHeadOid: $head"
        variables["head"] = head
    else:
        params, extra = "$id: ID!", ""
    mutation = (f"mutation({params}) {{ {name}(input: {{pullRequestId: $id{extra}}}) "
                f"{{ pullRequest {{ number }} }} }}")
    result = call("POST", "/graphql", token, {"query": mutation, "variables": variables})
    return [e.get("message", "") for e in (result or {}).get("errors") or []]


PERMISSIONS = "Contents: Read and write and Pull requests: Read and write"


def token_hint(e: ApiError) -> str:
    if e.status == 401:
        return (" (the token GRNETLAB_PR_TOKEN is wrong or expired: make a new fine-grained token, "
                f"this repository only, {PERMISSIONS}, and "
                "replace the secret in the environment grnetlab-pr)")
    if e.status == 403:
        return f" (the token GRNETLAB_PR_TOKEN needs {PERMISSIONS})"
    return ""


def checks_green(call, token: str, repo: str, head: str) -> tuple[bool, str]:
    """Has every required check passed on `head`? Every run of a required name must have
    succeeded: a same-named passing run does not hide a failed one. This is stricter than
    GitHub, which counts only the latest attempt of a re-run: a check that passed on a re-run
    after failing is left to the maintainer or a new push."""
    try:
        # filter=all: every run, re-runs included, not only the latest of each name.
        result = call("GET", f"/repos/{repo}/commits/{head}/check-runs?filter=all&per_page=100",
                      token)
    except ApiError as e:
        return False, f"the checks of {head[:12]} could not be read ({e})"
    runs = (result or {}).get("check_runs") or []
    if (result or {}).get("total_count", 0) > len(runs):
        return False, f"more check runs on {head[:12]} than one page lists"
    for name in REQUIRED:
        states = [r.get("conclusion") or r.get("status") for r in runs if r.get("name") == name]
        if not states:
            return False, f"{name} has not run on {head[:12]}"
        if any(state != "success" for state in states):
            return False, f"{name} is {', '.join(sorted(set(map(str, states))))} on {head[:12]}"
    return True, ""


def merge_green(call, env: dict, pr: dict, head: str) -> tuple[int, str]:
    """Merges an already-green routine pull request (rebase), pinned to the judged commit."""
    repo, read, write = env.get("REPO", ""), env.get("GITHUB_TOKEN", ""), env.get("PR_TOKEN", "")
    green, why = checks_green(call, read, repo, head)
    if not green:
        return 0, (f"Not merged: the pull request is past auto-merge (its checks had finished) "
                   f"and not green: {why}. It merges by hand (Rebase and merge) once green, or "
                   f"push again")
    try:
        result = call("PUT", f"/repos/{repo}/pulls/{pr['number']}/merge", write,
                      {"merge_method": "rebase", "sha": head})
    except ApiError as e:
        if e.status == 409:
            return 0, (f"Not merged: the head moved after {head[:12]} was judged; the push that "
                       f"moved it runs this again")
        return 1, f"FAIL: the green pull request could not be merged: {e}{token_hint(e)}"
    if not (result or {}).get("merged"):
        return 1, f"FAIL: GitHub did not merge the green pull request: {result}"
    return 0, (f"Merged (rebase) through the REST API: the pull request was already green, so "
               f"auto-merge could not be turned on; {', '.join(REQUIRED)} passed on {head[:12]}")


def run(env: dict, call=api, classify=guard_g8) -> tuple[int, list[str]]:
    """Returns (exit code, report lines)."""
    out = []
    repo, branch, base = env.get("REPO", ""), env.get("BRANCH", ""), env.get("BASE", "")
    if env.get("HEAD_REPO") != repo:
        return 0, [f"SKIP: the push came from {env.get('HEAD_REPO')!r}, not {repo!r}"]
    if not BRANCH_RE.match(branch):
        return 0, [f"SKIP: {branch!r} is not a feat/ branch this workflow opens pull requests for"]
    if not BASE_RE.match(base):
        return 1, [f"FAIL: the default branch {base!r} is not a grnetlab/<release> branch"]
    read, write = env.get("GITHUB_TOKEN", ""), env.get("PR_TOKEN", "")
    if not write:
        return 1, ["FAIL: the secret GRNETLAB_PR_TOKEN of the environment grnetlab-pr is missing "
                   "or empty (setup: grnetlab/docs/COMMITS.md, 'How a change gets in')"]
    owner = repo.split("/")[0]
    try:
        open_prs = call("GET", f"/repos/{repo}/pulls?state=open&head={q(owner + ':' + branch)}"
                               f"&base={q(base)}", read)
        if open_prs:
            pr = open_prs[0]
            out.append(f"Pull request #{pr['number']} is already open for {branch}")
        else:
            compare = call("GET", f"/repos/{repo}/compare/{q(base)}...{q(branch)}", read)
            commits = compare.get("commits", [])
            if not commits:
                return 0, [f"SKIP: {branch} has no commits beyond {base}"]
            pr = call("POST", f"/repos/{repo}/pulls", write, {
                "title": title_of(commits), "body": body_of(branch, commits),
                "head": branch, "base": base})
            out.append(f"Opened pull request #{pr['number']}: {pr.get('html_url', '')}")
    except ApiError as e:
        return 1, out + [f"FAIL: could not find or open the pull request: {e}{token_hint(e)}"]

    # Judge the pull request's head as it is now, not the commit of this event: a re-run of an
    # older CI run, or a later push, must not get the verdict of another commit.
    head = (pr.get("head") or {}).get("sha", "")
    if head and head != env.get("HEAD_SHA"):
        pushed = env.get("HEAD_SHA", "")[:12]
        out.append(f"The pull request's head is {head[:12]}, not the pushed {pushed}: "
                   "judging the head")
    try:
        flagged, why = classify({**env, "HEAD_SHA": head})
    except Exception as e:  # any failure means "not known to be routine"
        flagged, why = None, f"{type(e).__name__}: {e}"
    if flagged is not False:
        what = (f"a flagged change ({why})" if flagged else f"not known to be routine ({why})")
        line = (f"Auto-merge stays off: {what}. The maintainer merges it (ruleset bypass).")
        if pr.get("auto_merge"):
            try:
                errors = graphql(call, write, "disablePullRequestAutoMerge", pr["node_id"])
            except ApiError as e:
                return 1, out + [f"FAIL: auto-merge is on for a flagged change and could not be "
                                 f"turned off: {e}{token_hint(e)}"]
            if errors:
                return 1, out + [f"FAIL: auto-merge is on for a flagged change and could not be "
                                 f"turned off: {'; '.join(errors)}"]
            line = line.replace("stays off", "turned off")
        return 0, out + [line]

    try:
        have = required_checks(call("GET", f"/repos/{repo}/rules/branches/{q(base)}", read))
    except ApiError as e:
        return 0, out + [f"Auto-merge not turned on: the rules of {base} could not be read ({e})"]
    missing = [c for c in REQUIRED if c not in have]
    if missing:
        return 0, out + [f"Auto-merge not turned on: {base} does not require {', '.join(missing)} "
                         f"(Phase 0.5 step 6); merge by hand once green"]
    if pr.get("auto_merge"):
        return 0, out + ["Auto-merge was already on"]
    try:
        errors = graphql(call, write, "enablePullRequestAutoMerge", pr["node_id"], head)
    except ApiError as e:
        return 1, out + [f"FAIL: auto-merge could not be turned on: {e}{token_hint(e)}"]
    if errors and all("clean status" in e for e in errors):
        # GitHub turns auto-merge on only while checks are pending: the pull request's checks
        # have finished (a late re-run, or checks faster than this run).
        code, line = merge_green(call, env, pr, head)
        return code, out + [line]
    if errors:
        hint = (f" (the token GRNETLAB_PR_TOKEN needs {PERMISSIONS})"
                if any("not accessible" in e for e in errors) else "")
        return 1, out + [f"FAIL: auto-merge could not be turned on: {'; '.join(errors)}{hint}"]
    return 0, out + [f"Auto-merge (rebase) is on: it merges when {', '.join(REQUIRED)} pass"]


def main() -> int:
    if sys.argv[1:]:
        print(__doc__)
        return 2
    code, lines = run(dict(os.environ))
    for line in lines:
        print(line)
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as f:
            f.write("\n".join(f"- {line}" for line in lines) + "\n")
    return code


if __name__ == "__main__":
    sys.exit(main())
