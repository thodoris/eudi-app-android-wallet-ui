# Commits, pull requests and the series

How a change reaches a `grnetlab/<version>` branch, and what each commit must carry. The guard
checks all of it (checks G2 and G8 in [ARCHITECTURE.md](ARCHITECTURE.md)).

## How a change gets in
1. Work on a branch `feat/<topic>`, made from the current `grnetlab/<version>`.
2. Push it. When its CI starts, the workflow `grnetlab-open-pr.yml` opens its pull request into
   the default branch (the current `grnetlab/<version>`) (`grnetlab/tools/open_pr.py`). It runs
   as the default branch has it, with a token kept in the environment `grnetlab-pr`
   (`GRNETLAB_PR_TOKEN`: this repository only, contents and pull requests).
3. The required checks run: `build-and-test` (on the push, once per commit), `guard-pr`,
   `guard-base`.
4. A routine change merges by itself when they are green (auto-merge, "Rebase and merge"), so
   history stays a straight line. If they are already green when the opener runs, the opener
   merges it itself, after reading all three as passed on the commit it judged. Auto-merge is
   on only while the default branch requires those three checks. Each push, and each re-run of
   a push's CI, turns it back on: to hold a routine PR, close it and push no more to the branch
   (the next push opens a new PR).
5. Three kinds of change do not merge by themselves: the guard reports WAIT, `guard-base` fails,
   and the maintainer merges the PR with the ruleset's bypass after checking the other checks
   (the opener also leaves auto-merge off for them; see ADR-0003, Consequences).
   The same holds for a G3 or G6 WAIT, which only `guard-base` holds (the opener judges G8
   only, so auto-merge may be on). The three kinds:
   - a change to the checks: the guard and its tools (`grnetlab/tools/`), its configuration
     (`grnetlab/upstream-paths.toml`, `grnetlab/upstream-base.toml`, `grnetlab/quality/`),
     CI's build switches (`grnetlab/ci/`), our build rules (`grnetlab/build-logic/`,
     `grnetlab/gradle/settings.gradle.kts`),
     workflows, `.claude/`, the code rules in `CLAUDE.md`, `.pre-commit-config.yaml`,
     `.secrets.baseline` (the guard's `CHECK_FILES`);
   - a new upstream file, or a hook over its line budget;
   - a new library.

Nobody pushes to `grnetlab/*` directly: a GitHub ruleset refuses it, for everyone (the
maintainer's bypass applies to pull requests only). Only rebase
merges are allowed, force-pushes and deletions are refused, and tags `grnetlab/*` and `Wallet/*`
(upstream's releases) cannot be moved or deleted.

`feat/*` and `port/*` branches may be rebased and force-pushed; `grnetlab/*` never.

Setup, once (ADR-0003):
- a fine-grained token (this repository only, Contents and Pull requests: Read and write, one
  year);
- an environment `grnetlab-pr` (Settings, Environments) whose only deployment branch is the
  current release branch, named exactly (for example `grnetlab/2026.12.44`, a branch rule, not
  a pattern), holding the token under the name `GRNETLAB_PR_TOKEN` (not a repository secret);
- "Allow auto-merge" ticked in the repository's General settings;
- the ruleset of `grnetlab/*`: requiring `build-and-test`, `guard-pr` and `guard-base`, with
  "Do not require status checks on creation" ticked; bypass list: Repository admin, "For pull
  requests only".

The token expires after a year: the workflow then fails with a message that names it, and the
maintainer makes a new token the same way and saves it in the environment under the same name.
At each port, once the new `grnetlab/<version>` is the default branch: replace the branch in the
environment's rule with the new one. Until then pull requests do not open themselves (the
workflow's run says the branch may not use the environment).

## Commit message
```
<prefix>: <what changed, in plain words>

<why, if it is not obvious>

Patch: <slug>
```

### Prefixes
| Prefix | For |
| --- | --- |
| `hook:` | a change in an upstream file (one hook per commit) |
| `build:` | our Gradle scripts, build logic and version list |
| `profile:` | profiles and the profile switch |
| `trust:` | trust lists, anchors, verification |
| `setup:` | the menus, Settings and diagnostics |
| `brand:` | name, icon, logo, Greek |
| `platform:` | other code of ours that no prefix above fits |
| `guard:` | the guard, its configuration, detekt, `.claude/` |
| `ci:` | GitHub Actions workflows |
| `port:` | the port commit, which `port.py` makes (the series onto a new upstream release) |
| `docs:` | documentation |
| `meta:` | devbox and repository files |

### Lines at the end
| Line | On | Meaning |
| --- | --- | --- |
| `Patch: <slug>` | every commit | stable id of the change; survives every rebase, unlike the commit id. Lowercase words with hyphens. A later fix to the same change reuses its id; the next port folds them into one commit |
| `Hook: H<n>` | `hook:` commits | which hook of `upstream-paths.toml` |
| `Upstream-Status: <text>` | `hook:` commits | `ours only`, `offered upstream <link>`, `accepted upstream <link>` |
| `Origin: <link>` | derived features | the pull request or commit the feature was studied from |
| `Experiment: review at next port` | lab commits | reminds the port to keep or drop it |
| `Ported-From: <old tip>` | the port commit | the series' tip before the port; `check` and `publish` find the port commit by it |
| `Parked: <branch>` | the port commit | a `feat/` branch left out of the port on purpose (`--parked`) |
| `Retired: <id> (<reason>)` | the port commit | a `Patch:` id dropped on purpose (`--retire`) |

Every commit has exactly one parent: no merge commits.

### References
Documents cite a change by its `Patch:` id plus a tag (`grnetlab/<version>-r<n>`), or by its
pull request number; never by a bare commit id, which changes at every rebase and port.

## The series
`git log --oneline <base tag>..grnetlab/<version>` lists everything we change, in this order:
1. hooks;
2. platform;
3. pilots;
4. derived;
5. lab.

Small fixes are folded into the commit they belong to at the next port, so the series stays short.
Between two ports, the port commit (`port:`, `Patch: upstream-base`) and the changes merged
since sit on top of the list; the next port puts each in its place.

## Tags
Annotated tags `grnetlab/<version>-r<n>` mark each port result and each state checked on a
phone. They are never moved.
