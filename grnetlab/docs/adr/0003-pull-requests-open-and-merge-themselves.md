# 0003. Pull requests open and merge themselves; flagged changes are merged by hand

- Status: accepted
- Date: 2026-12-06

## Context
Every change reaches `grnetlab/<version>` by pull request (COMMITS.md). Opening each pull request
by hand cost the maintainer a click per change and once sent one to the wrong repository: for a
fork, GitHub's "new pull request" link points at the original repository. The machine that
pushes the branches keeps a read-only GitHub token on purpose, so it cannot open pull requests.
GitHub starts no checks for a pull request opened with a workflow's own token (docs.github.com,
"Triggering a workflow from a workflow"); a `workflow_run` workflow runs as the default branch
has it and can read secrets ("Events that trigger workflows", workflow_run).

## Decision
- `grnetlab-open-pr.yml` (workflow_run, when the CI of a push to `feat/**` starts) runs
  `grnetlab/tools/open_pr.py` from the default branch. It opens the pull request into the default
  branch with `GRNETLAB_PR_TOKEN`: a fine-grained token for this repository only, Contents and Pull
  requests: Read and write, renewed yearly. (Pull requests alone was refused for turning auto-merge
  on, on the first real run, PR #7.) The token is a secret of the environment `grnetlab-pr`, whose
  only deployment branch is the current default branch, named exactly (a branch rule, not a
  pattern): a repository secret would reach every workflow a pushed branch runs from its own copy,
  and an environment secret reaches only jobs that name the environment on an allowed branch
  ("Deployments and environments"). A pattern such as `grnetlab/*` would let a pushed new
  `grnetlab/x` branch read it; the named branch already exists and changes only by pull request. The
  workflow_run job runs on the default branch. At each port the maintainer puts the new release
  branch in the rule; until then the opener does not run.
- It turns on auto-merge (rebase) only for a routine change, and only while the default branch
  requires `build-and-test`, `guard-pr` and `guard-base`. Routine is decided by the default
  branch's guard (G8) on the pull request's current head, fetched as data; turning auto-merge
  on fails if the head has moved since (`expectedHeadOid`).
- The three flagged kinds (G8: changes to the checks, a new upstream file, a new library), and
  G3 and G6 findings, never merge by themselves: the guard reports WAIT, and in the required
  check `guard-base` (run with `--ci`, as the base branch has it) a WAIT fails. The maintainer
  merges such a pull request with the ruleset's bypass (repository admin, "For pull requests
  only"), after checking that the other checks are green. There is no label: a pushed branch's
  own workflows can give their `GITHUB_TOKEN` write access and add a label, and events made with
  that token start no workflow, so a label cannot be trusted.

## Consequences
- Routine changes need no click; flagged ones need two (tick the bypass, merge). Their checks
  show a failed `guard-base` (WAIT) until then.
- Auto-merge for a flagged change, turned on by anyone or anything, cannot merge it while the
  required check fails (but see the next point). The opener keeps auto-merge off for one as a
  courtesy.
- The bypass skips every rule for that merge: the maintainer reads the checks first.
- Required checks are matched by name (the ruleset pins their source to GitHub Actions, which
  a branch's own workflows also are). A branch's own workflow could add a job, or post a check
  run, named `guard-base` that passes, and turn on auto-merge with its own `GITHUB_TOKEN`.
  Tested on 2026-12-06 (pull request #6, closed unmerged): the branch's own workflow had a job
  `guard-base` that passed ten minutes after the real one failed. GitHub listed both runs as
  required, the rollup stayed FAILURE and the pull request stayed BLOCKED: a same-named passing
  job does not hide the real failure. Not tested, and accepted as a small remaining risk: a
  check run posted through the API instead of a job (expected to behave the same: GitHub
  required both runs of that name in the test), and a G3 or G6 WAIT for which the opener turns
  auto-merge on with the maintainer's own token, a bypass actor (expected to wait for the
  required checks; not observed). If either is ever seen to merge, the guard's verdict moves to
  a GitHub App of the maintainer's, whose key a branch cannot reach, pinned as the required
  check's source.
- A token with write access to contents and pull requests lives in an environment that only
  the current release branch may use, never code from a pull request. It acts as the
  maintainer, a bypass actor. Code holding it could: push to, create and delete branches the
  ruleset does not protect (`main`, `feat/*`, `port/*`), and such a push starts workflows;
  create tags, and delete those outside `grnetlab/*` and `Wallet/*`, publish releases, write files through the
  contents API; open, change and merge pull requests, including past the rules. It cannot push
  to `grnetlab/*` (the bypass is for pull requests only) or change `.github/workflows/` (no
  Workflows permission). Only the opener holds it; the opener calls no merge itself, but the
  auto-merge it turns on merges as the maintainer (the untested case above). Any change to the
  opener is merged by the maintainer.
- A pull request that is already green when the opener runs gets no auto-merge (GitHub refuses
  it), whenever its checks finished first: a late re-run, or a docs-only change whose
  build-and-test skips Gradle and ends in seconds. The opener says so; the maintainer merges it
  by hand or pushes again.
- Each push, and each re-run of a push's CI, turns auto-merge back on for a routine pull
  request: to hold one, close it and push no more to the branch (the next push opens a new
  one). Checks: the base guard, `test_open_pr.py`, `test_guard.py`.

## Alternatives
- A write token on the pushing machine: the machine's read-only rule forbids it.
- Opening pull requests by hand: refused by the maintainer (too many clicks).
- The label `ok-to-merge`, accepted by `guard-base` (the first design): can be forged by a
  pushed branch's own workflow, as above.
- The label, accepted only if the timeline shows the maintainer added it after the last push:
  same clicks, more code in the security path.

## Update 2026-12-06: already-green pull requests, and CI once per commit
- A routine pull request that is already green when the opener runs (its checks finished
  first; GitHub then refuses auto-merge) is merged by the opener itself: `PUT .../merge`,
  rebase, with `sha` pinned to the commit the guard judged. The token acts as a bypass actor, so
  GitHub would not stop that merge past a failed check. The opener therefore first reads the
  commit's check runs (the workflow's own token, `checks: read`). It merges only if each of
  `build-and-test`, `guard-pr` and `guard-base` has run and every run of that name succeeded.
  Otherwise the pull request stays open. A flagged change is never merged this way: G8 judges it
  first, and a G3 or G6 WAIT fails `guard-base`. A refused merge (403) names both permissions the
  token needs. The previous text, "the maintainer merges it by hand", no longer holds; so the
  opener now calls a merge itself.
- `grnetlab-ci.yml` runs on the push only, not also on the pull request: a required check
  matches the commit, so the push's `build-and-test` is the one the pull request needs, and each
  commit builds once. What is given up: the build of the pull request merged with the current
  base. A pull request green on an older base can merge and break the release branch; the
  merge's own push build shows it at once (a push to `grnetlab/*` always builds), and the next
  pull request fixes it. The ruleset does not require branches to be up to date.
