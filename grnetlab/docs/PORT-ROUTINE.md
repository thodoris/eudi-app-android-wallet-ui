# The port routine

This is how our series moves onto a new upstream release (ADR-0001), with
`grnetlab/tools/port.py`. Its `--help` lists every command, the recovery steps and the exit
codes. It uses git only and never runs Gradle, so it runs anywhere; CI builds and tests the
result. Steps marked **(maintainer)** need the repository owner's rights.

## When
- When upstream publishes a new release tag. The weekly drift job says so: its run's summary
  starts with **Port due**.
- The drift job (`.github/workflows/grnetlab-drift.yml`, Mondays 05:00 UTC, and "Run
  workflow" in the Actions tab) rehearses the next port: `port.py dry-run` onto upstream's
  `main`, then CI's build and tests (`grnetlab/ci/build-and-test.sh`) on the result. It
  changes nothing and pushes nothing. A failed scheduled run is mailed to the maintainer; it
  shows early what the next port will meet: a conflict, a proof that fails, a build or a test
  that fails. Its summary also lists the watched paths that changed on upstream's `main`, and
  upstream's new texts that wait for a translation, which are no failure there.
  A green run is not mailed, so "Port due" shows only in the Actions tab. To be mailed each
  new release: **(maintainer, optional)** on upstream's repository, Watch, Custom, Releases.
- **(maintainer)** GitHub keeps scheduled workflows off in a fork until they are turned on:
  Actions tab, "grnetlab drift", "Enable workflow". It turns them off again after 60 days
  without activity in the repository; the same button turns them back on. "Run workflow"
  works either way.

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
  branch, never the local one. A local release branch behind origin's is fine; one with
  commits origin does not have is refused, so they are not left out unnoticed.

## Run
In a terminal or a Claude Code session. While the move is stopped, the working tree holds the
release and the commits moved so far, usually without `.claude/hooks/grnetlab_hooks.py`: the
session hooks then print `grnetlab hooks: SKIP <hook>: ...` and give no help until it is back;
the port's proofs check the result. After `continue` or `abort`, start a new session in this
repository: one whose `.claude/settings.json` went away and came back may go on without its
hooks (not verified; the hooks refuse a reload only while their script is there). `dry-run`
works in a throwaway clone and never touches the working tree.

```
python3 grnetlab/tools/port.py start 'Wallet/Demo_Version=<version>-Demo_Build=<n>'
```
1. **Checks:**
   - origin's newest `grnetlab/<version>` and its tip (recorded as the old tip), and no open
     work;
   - a straight series in which every commit has a `Patch:` line;
   - a release that comes after the current base, still has every upstream file the series
     changes, and adds nothing inside our own paths (see "A hook file upstream renamed" and
     "A file upstream adds in our own paths").
2. **Tidy:** the series is sorted by kind (hooks, platform, pilots, derived, lab), and the
   commits of one `Patch:` id are folded into one.
   - A commit never moves past one that touches the same file, so the tidy cannot conflict.
     The report says which commits stayed apart, and why.
   - Proven: the tidied series gives the same tree as the old tip.
3. **Move:** `git rebase` of the tidied series onto the release, in a new branch
   `port/<version>`. The settings are fixed, so the user's git configuration cannot change it.
   From here on, the run's commands are its own copy of the tools,
   `python3 .git/grnetlab-port/tools/port.py <command>` (the output prints the full path):
   while the move is stopped, the working tree may not have `grnetlab/tools/` yet.
4. **Proofs** (the gate). Each is PASS, FAIL, SKIP or NO ANSWER, and only PASS counts:
   - one commit for one commit, and every `Patch:` id still there (or retired on purpose);
   - our own files byte-identical after every commit;
   - each commit changes upstream files as it did before;
   - each upstream file we change is the new release's text plus exactly our lines, with none
     of upstream's lost (this catches a wrong conflict resolution);
   - every other path is the new release's.

   They check which lines of ours each file has, not where they sit: that our lines are next
   to the anchor and within the budget is the guard's check G1, which runs on the port's pull
   request (`guard-pr`) and is part of the gate.
5. **Reports** (not a gate; read them):
   - the tidy's notes;
   - files listed in `upstream-paths.toml` that the new release no longer has and the series
     does not change (a planned hook, for example);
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
3. Run `python3 .git/grnetlab-port/tools/port.py continue`: the hooks come first in the series,
   so at a conflict `grnetlab/tools/` is usually not in the working tree.

A file marked "rerere filled it in" was resolved from git's memory of an earlier resolution:
read it before `git add`. The proofs then check the resolution. If it is wrong, run
`git rerere forget <file>` before correcting it: git does not record a change to a resolution
it filled in, and would bring the wrong one back at every `start`.

When no file is in conflict, the output shows git's own words. A commit that became empty
means upstream already has the change: do not skip it. Run
`python3 .git/grnetlab-port/tools/port.py abort`, then `start` again with
`--retire <patch-id>=<reason>` (hooks and lab experiments only). A hook retired because upstream
took all of it also leaves the hook list: after the port commit, remove its `[[hook]]` entries
from `upstream-paths.toml` (`Patch: guard-upstream-paths`, see "Fixes during a port") and mark
its row in `ARCHITECTURE.md`'s hook table retired; until then G1 fails, since each hook marked
`in` must keep its marker.

If git refuses to begin the move (exit 2, git's own message shown), nothing moved. For
example, an untracked file sits where the release adds one. Run the copy's `abort`, remove
the cause, then `start` again.

If the port commit is refused (a commit hook, for example), the base file is put back and
the phase stays "moving": fix the cause, then the copy's `continue` again. If it is stopped at
its time limit (exit 4, NO ANSWER), git leaves lock files (`.git/index.lock`,
`.git/next-index-*.lock`), which the output names: when no commit hook runs any more, remove
them, then `continue`.

## A proof fails
No port commit is made, and the output ends with the next step. Each FAIL names the commit and
the file.
- A wrong conflict resolution (the usual cause): run the copy's `abort`, then `start` again. At
  the conflict git fills in the earlier resolution from its memory, marked "rerere filled it
  in": run `git rerere forget <file>`, correct the file, then `git add` it. Without the forget,
  git keeps the wrong resolution and brings it back at every `start`.
- Upstream took some lines of a hook but not all: the right resolution keeps upstream's line,
  so ours is "added before, not now". Run the copy's `abort`, `start` again with
  `--retire <the hook's Patch id>=upstream took part of it`, and after the port commit add the
  rest of the hook back under the same `Patch:` id (see "Fixes during a port").
- A dropped commit ("one commit for one commit", a `Patch:` id lost): a commit was skipped
  during the move. `abort` and `start` again; never skip a commit.

## A hook file upstream renamed
If upstream renames or removes a file the series changes, `start` refuses and names the new
file. The hook cannot follow by itself: the port proves our lines against the old file.
1. `start` again with `--retire <the hook's Patch id>=upstream renamed <file>`. The series then
   moves without the hook.
2. After the port commit, commit the hook again in the new file, together with
   `upstream-paths.toml` naming the new file, under the same `Patch:` id (see "Fixes during a
   port"). CI builds and tests it; the next port puts it back among the hooks.

A listed file that the series does not change (a planned hook) does not stop the port: the
report names it, and `upstream-paths.toml` follows in a later change.

## A file upstream adds in our own paths
If the new release has a file at one of our own paths (`[own]` in `upstream-paths.toml`, for
example `CLAUDE.md` or `.pre-commit-config.yaml`), `start` refuses and names it: the proofs need
our own paths to be ours only.
1. On the current release, move our file to a path upstream does not use, with its `[own]`
   entry, in a `feat/` change merged as usual.
2. `start` again.
3. If a tool reads our content at that fixed path, add our lines to upstream's file after the
   port commit, as a fix with an `[[edit]]` entry and its budget in `upstream-paths.toml` (a
   change to the checks: the maintainer merges it).

## Fixes during a port
A watched path or a failing build may need a change of ours, such as a wrapper that follows an
upstream rename. Commit it on `port/<version>` after the port commit, with the `Patch:` id of
the change it fixes; the next port folds it in. `check` and `publish` find the port commit by
its `Ported-From:` line, prove the series up to it and the port commit itself, and list the
commits after it: CI builds and tests them, the proofs do not.

A new, renamed, removed or reworded upstream text fails `IdentitySourcesTest`, which names each
one: translate it in our flavour's Greek file and copy upstream's texts again, as
`grnetlab/docs/greek.md`, "A new or changed upstream text", says (Patch id `greek-upstream`). It
also says who reads the new Greek; the list goes with the phone check.

In every port, `.github/README.md` gets the new release: the branch and the tag in "What works
today", and the `git switch` in "Build it yourself" (Patch id `meta-devbox`). No check asks.

## Publish
`publish` (by the copy, like every command from the move on) runs the proofs again, checks
that origin's old release branch has not moved since the start, and prints the steps with their
commands. The tag, the release branch and the merges cannot be deleted or rewritten under the
rulesets, so they come after the build and the phone check; a `port/` branch can be deleted.
1. Run the reviewer agent, then push `port/<version>`. CI builds and tests it, keeps its APK, and
   runs the guard and detekt on the whole series (`port-guard`). The whole run must be green: a red
   run may still have an APK, and it is not for the phone.
2. **(maintainer)** The phone check, with that APK. First do "Before the phone check" below. From
   here until the build after step 5 is green, install nothing else: the old release would go over
   the new one, and between two halves the release branch holds half of our app.
3. **(maintainer)** Push the release tag to origin.
4. **(maintainer)** Create the new release branch `grnetlab/<version>` at the tag's commit with
   `git push`; the ruleset takes a new branch (in the browser, from the tag, if it is refused).
5. **(maintainer)** Merge the pull request from `port/<version>` into `grnetlab/<version>`
   with the ruleset's bypass, after `build-and-test` and `guard-pr` pass. `guard-base` cannot
   pass on a port's pull request: it runs the base branch's guard, and the new release branch, at
   upstream's tag, has none.
   **More than 100 commits** (`publish` counts them and prints the commands): GitHub's "Rebase
   and merge" stops at 100 (its documentation, "Repository limits"), and the ruleset allows no
   other kind. Merge it as two pull requests, one after the other, both with the bypass:
   - `port/<version>-1`, a branch at a commit near the middle. It need not build, and
     `guard-pr` and `port-guard` fail on it: its base file still names the old release. Expect
     GitHub's mail about the red run. Two halves are enough up to 200 commits.
   - The merge gives its commits new ids, so `port/<version>-2` is the rest, moved onto them:
     `git fetch origin`, `git switch -c port/<version>-2 port/<version>`, then
     `git rebase --onto origin/grnetlab/<version> port/<version>-1`.
   - The session's push hook asks for a reviewer's report for the tip of each half, as neither is
     the commit reviewed in step 1: a short one, that its commits are those of `port/<version>`.
   - After both merges and a `git fetch origin`,
     `git diff port/<version> origin/grnetlab/<version>` shows nothing.
6. **(maintainer)** Create the annotated tag `grnetlab/<version>-r1`, switch the default branch, and set
   the branch rule of the environment `grnetlab-pr` (COMMITS.md).
7. Run `check --late` (by the copy). It lists anything merged into the old release after the
   start and is not on the new release branch by content; move each onto the new release as a
   `feat/` branch. When nothing is missing and the new release branch on origin has the port
   commit, the port is finished: its state and the copy of the tools are removed. Before the
   merge it says SKIP (exit 4). A late commit moved with changes (a conflict resolved, or
   merged together with a fix) stays listed, as the content differs: once you have checked
   that its change is on the new release, end the port by removing its folder,
   `rm -r .git/grnetlab-port`.

## Before the phone check: can the new version read what the phone has?
The app is installed over the one in use, and wallet-core may write its documents in a way the older
version refuses. So compare how the two versions store data, in their sources, before anyone installs it.
The proofs, the build and our tests do not see this.
1. Get the published sources of both versions: `<library>-<version>-sources.jar` on Maven Central, for
   wallet-core (its version is in `gradle/libs.versions.toml`) and for the document manager, openid4vci
   and multipaz that each one's `.pom` names.
2. Compare what is written to the phone. A field that is new needs a default, a name that changed needs
   its old one still read:

   | On the phone | Where to look |
   | --- | --- |
   | Documents, credentials, key records | multipaz: `AndroidStorageTable`, `CredentialLoader`, `KeyBoundMdocCredential`, `AndroidSecureAreaKeyMetadata` |
   | How often a document is used | the document manager: `Extensions.kt`, the names of the credential policies |
   | Renewal data, tokens, documents still waiting | wallet-core: `IssuanceMetadata`, `IssuanceMetadataStore`, `StoredTokens.kt`, `StoredDeferredContext`, `DeferredContext`, `ProcessDeferredOutcome`, `DataSealer` |
   | DPoP and wallet attestation keys | wallet-core: `DPopConfig`, `SecureAreaDpopSigner`, `DefaultWalletKeyManager` |
   | History entries | wallet-core: `TransactionLogCodec.kt`, `TransactionEntry`, and upstream's `WalletCoreTransactionLogController` |
   | Database, preferences, PIN | upstream: `storage-logic` (entities, version, migrations, journal mode, SQLCipher's version) and `PrefsController`'s keys |
3. Look for what deletes data that it cannot read (a destructive migration, an entry dropped when the list
   is read), and whether the old version can read what the new one writes: usually there is no way back.
4. Compare the defaults of `OpenId4VciManager.Config`, `DCAPIConfig` and `EudiWalletConfig` too: a new one
   can stop an issuer that worked, and no test of ours names it.
5. Give the phone check the result: safe or not, the way back or that there is none, and what to write down
   first (each profile's documents and newest history entry: a document that cannot be read is missing
   without a message). Each line of the check says which button, in which state to leave a switch, which
   browser it needs and what to type.

## When something goes wrong
- `abort` (by the copy) undoes the run here: the rebase, the local `port/` branch, the state
  file and the copy. Origin is never touched. Then `start` again. A `port/` branch with fix
  commits after the port commit that origin does not have is kept, and named.
- `port.py check` runs the proofs again at any time after the move. A proof that fails: see
  "A proof fails".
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
resolutions. It starts with **Port due** when this repository has an upstream release tag
newer than the series' base (fetch them with `git fetch --no-tags upstream
'+refs/tags/Wallet/*:refs/tags/Wallet/*'`).

With `--keep`, a conflict can be resolved in the kept clone; then run the `continue` command
the output prints (the kept clone's copy of the tools).

A dry run onto a commit that is not a release tag (upstream's `main`) makes no port commit.
