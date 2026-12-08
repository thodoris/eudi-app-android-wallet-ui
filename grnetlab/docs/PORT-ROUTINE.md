# The port routine

This is how our series moves onto a new upstream release (ADR-0001), with
`grnetlab/tools/port.py`. Its `--help` lists every command, the recovery steps and the exit
codes. It uses git only and never runs Gradle, so it runs anywhere; CI builds and tests the
result. Steps marked **(maintainer)** need the repository owner's rights.

## Setup (once per clone)
The routine fetches release tags from a remote named `upstream`, which is fetch-only:
```
git remote add upstream https://github.com/eu-digital-identity-wallet/eudi-app-android-wallet-ui.git
git remote set-url --push upstream no_push
```
`git remote -v` then shows `upstream ... (push)` as `no_push`.

## Before
- Every `feat/` branch on origin is merged into a release branch, or named with
  `--parked <branch>`. A parked branch is moved onto the new release by hand after the port
  (`git rebase --onto`).
  - Merged means that a release branch on origin has each commit, by history or by content
    (`git cherry`). Every release branch counts, so work merged into an older release still
    counts after a port has folded it.
  - Branches deleted on origin are pruned first.
- The new release tag:
  `git fetch --no-tags upstream tag 'Wallet/Demo_Version=<version>-Demo_Build=<n>'`.
- A clean working tree. The routine fetches origin itself and works from origin's release
  branch, never the local one. It refuses to start if the local branch differs from origin's.

## Run
```
python3 grnetlab/tools/port.py start 'Wallet/Demo_Version=<version>-Demo_Build=<n>'
```
1. **Checks:**
   - origin's newest `grnetlab/<version>` and its tip (recorded as the old tip), and no open
     work;
   - a straight series in which every commit has a `Patch:` line;
   - a release that comes after the current base, still has every upstream file we change,
     and adds nothing inside our own paths. A renamed hook file is named, so
     `upstream-paths.toml` can follow it.
2. **Tidy:** the series is sorted by kind (hooks, platform, pilots, derived, lab), and the
   commits of one `Patch:` id are folded into one.
   - A commit never moves past one that touches the same file, so the tidy cannot conflict.
     The report says which commits stayed apart, and why.
   - Proven: the tidied series gives the same tree as the old tip.
3. **Move:** `git rebase` of the tidied series onto the release, in a new branch
   `port/<version>`. The settings are fixed, so the user's git configuration cannot change it.
4. **Proofs** (the gate). Each is PASS, FAIL, SKIP or NO ANSWER, and only PASS counts:
   - one commit for one commit, and every `Patch:` id still there (or retired on purpose);
   - our own files byte-identical after every commit;
   - each commit changes upstream files as it did before;
   - each upstream file we change is the new release's text plus exactly our lines, with none
     of upstream's lost (this catches a wrong conflict resolution);
   - every other path is the new release's.
5. **Reports** (not a gate; read them):
   - the tidy's notes;
   - the watched upstream paths that changed, each with what of ours depends on it;
   - hook anchors that are not on exactly one line;
   - files that a remembered resolution resolved;
   - the range-diff of the series.
6. **The port commit** (`port: the series onto <tag>`, `Patch: upstream-base`). It holds the
   new base in `grnetlab/upstream-base.toml`, the line `Ported-From: <old tip>`, and any
   `Parked:` and `Retired:` lines.
   - It is made only on `port/<version>`, with no other changes in the working tree, and it
     changes only the base file.
   - A proof checks that commit itself.

## A conflict (exit 3)
The move stops at the commit that does not apply and lists its files. The `zdiff3` markers
also show upstream's old text.
1. Keep upstream's new lines and add ours back.
2. `git add` each file.
3. Run `port.py continue`.

A file marked "rerere filled it in" was resolved from git's memory of an earlier resolution:
read it before `git add`. The proofs then check the resolution.

A commit that became empty means upstream already has the change. Run `port.py abort`, then
`start` again with `--retire <patch-id>=<reason>` (hooks and lab experiments only).

If git refuses to begin the move (exit 2, git's own message shown), nothing moved. For
example, an untracked file sits where the release adds one. Run `port.py abort`, remove the
cause, then `start` again.

## Publish
`python3 grnetlab/tools/port.py publish` runs the proofs again, checks that origin's old
release branch has not moved since the start, and prints the steps:
1. Push the release tag to origin.
2. **(maintainer)** Create the new release branch `grnetlab/<version>` at the tag (from the
   tag, in the browser, if the push is refused).
3. Run the reviewer agent, then push `port/<version>`.
4. **(maintainer)** Merge the pull request from `port/<version>` into `grnetlab/<version>`
   with the ruleset's bypass, after its checks and a phone check.
5. **(maintainer)** Create the tag `grnetlab/<version>-r1`, switch the default branch, and set
   the branch rule of the environment `grnetlab-pr` (COMMITS.md).
6. Run `python3 grnetlab/tools/port.py check --late`. It lists anything merged into the old
   release after the start; move each onto the new release as a `feat/` branch.

## When something goes wrong
- `port.py abort` undoes the run here: the rebase, the local `port/` branch, the state file.
  Origin is never touched. Then `start` again.
- `port.py check` runs the proofs again at any time after the move.
- The old tip is in `.git/grnetlab-port/state.json` and, once committed, in the port commit's
  `Ported-From:` line.
- Exit codes:

  | Code | Meaning |
  | --- | --- |
  | 0 | done |
  | 1 | a proof failed |
  | 2 | cannot run |
  | 3 | stopped at a conflict |
  | 4 | incomplete: a proof is SKIP or NO ANSWER, never a PASS |

## Rehearse
`port.py dry-run --onto <tag or commit> [--keep <empty folder>]` does the whole port in a
throwaway clone. It leaves this repository as it was: no branch, no state, no remembered
resolutions.

With `--keep`, a conflict can be resolved in the kept clone; then run `port.py continue` there.

A dry run onto a commit that is not a release tag (upstream's `main`) makes no port commit.
