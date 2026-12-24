# 0001. A rebased series on each upstream release, with a few hooks

- Status: accepted; updated 2026-12-06 and twice 2026-12-08 (at the end)
- Date: 2026-12-06 (the approach dates from the fork's start, 2026-12-05)

## Context
- The fork must take in every upstream release with little effort, and what it changes must stay
  visible as a short list.
- Upstream releases about monthly and changes 50-120 commits a month. Some areas change often:
  in the six months before tag `Wallet/Demo_Version=2026.12.44-Demo_Build=44`,
  `gradle/libs.versions.toml` changed in 47 commits, `core-logic/.../di/LogicCoreModule.kt` in 30,
  `build-logic/` in 21, the Settings screen and interactor in 18; `settings.gradle.kts` in 3.
- `git rebase` silently drops commits that become empty, and a conflict resolved the wrong way
  can remove our change while everything still compiles.

## Decision
- Each upstream release `T` gets a branch `grnetlab/T` = tag `T` plus our series of commits,
  made by rebasing the series onto `T`. Old branches stay; a `grnetlab/*` branch is never force-pushed.
- Our code lives in our own folders (`grnetlab/`, `app/src/grnetlab/`). Upstream files change
  only at hooks listed in `grnetlab/upstream-paths.toml`: added lines, anchored next to stable
  lines, never at the end of a file, marked `grnetlab:H<n>`, within a line budget.
- The series is ordered by kind (hooks, platform, pilots, derived, lab), and every commit carries
  a `Patch:` id (`grnetlab/docs/COMMITS.md`).
- A port proves itself (Phase 2 of the plan, `grnetlab/tools/port.sh`): the series is tidied
  first and the tidy is proven to change nothing; after the move, our own files must be
  byte-identical, every `Patch:` id must survive, each hook's change is compared before and after
  ("diff of diffs"), and every changed watched path must be acknowledged.
- A weekly job moves the series onto upstream `main` in CI to warn early; it never pushes.
- Hooks are planned as permanent: upstream may build its own equivalent, and then the hook
  leaves the series.

## Consequences
- `git log <tag>..grnetlab/<version>` is always the full list of what we change.
- Commit ids change at every port, so documents cite `Patch:` ids, tags or PR numbers.
- Each release means a new default branch; open work is merged or parked before a port.
- Enforced by: the guard (G1, G2), the port routine, tests per hook, the drift job.

## Alternatives
- Merging each upstream release into one long-lived branch: commit ids stay stable, but what we
  change decays into a net diff mixed with upstream's history, and conflict fixes hide in merge
  commits.
- Re-merging topic branches per release, patch directories (quilt), stacked-branch tools: made
  for other situations. Two ideas are borrowed: experiments stay at the top of the series, and the
  "diff of diffs" review.
- A merging-rebase (each port merges the old branch into the new one): kept in reserve, if
  switching the default branch every release becomes a burden.
- A new entry in upstream's flavour list instead of a flavour that falls back to `demo`: every
  library module would need copies of upstream's demo classes and icons.

## Update 2026-12-06: hook designs and budgets; options also rejected
Budgets in `upstream-paths.toml` are set now, so that each hook lands within its budget as a
routine pull request:
- H1 `settings.gradle.kts`, 2: one line in `pluginManagement { }` includes our build logic; one
  line after `rootProject.name` applies `grnetlab/gradle/settings.gradle.kts` (ADR-0004).
- H2 `app/build.gradle.kts`, 2: one line in `plugins { }` after upstream's recipe,
  `id("grnetlab.app")`, our plugin for the flavour (ADR-0004).
- H3 `AssemblyModule.kt`, 12: before `setupKoin`, a small contract (an interface listing Koin
  modules and navigation graphs) and the contributions found through `ServiceLoader`; inside
  `startKoin { }`, one line that loads their modules after upstream's. A line inside the block
  works whether upstream starts Koin with the DSL or with the Koin compiler plugin; it switched
  twice in 12 months.
- H4 `MainActivity.kt`, 4: after upstream's graphs, the contributions' graphs.
- H5, a Settings entry for our setup screen (Phase 3, may still be dropped): `SettingsItemUi.kt`
  2 (one enum value), `SettingsInteractor.kt` 2 (one default method giving its route),
  `SettingsViewModel.kt` 3 (one `when` branch emitting upstream's `SwitchScreen` effect).

A missing H1 or H2 breaks the build; a missing H3 or H4 fails the composition test (Phase 1).
No separate test per hook: G1 checks each hook's marker, size and place, and that its anchor is
still exactly one line of the file with a block of the hook next to it.

Also rejected:
- An own app module built on upstream's modules: upstream's `Application`, `MainActivity` and
  Koin start live in `assembly-logic`, so it would still need the same hooks, plus a copy of the
  app's build setup (signing, build types, baseline profile) that drifts with each release.
- Upstream as a git submodule: our hook lines would become patches applied at build time,
  outside the reviewed series, and every build path (CI, the PC, a contributor) would need the
  patch step.
- An own app on wallet-core only: it loses upstream's scenarios, which the fork keeps unchanged,
  and means maintaining a whole wallet against about 380 upstream commits a year.

## Update 2026-12-08: the port routine as built (Phase 2)
The routine is `grnetlab/tools/port.py` with its library `grnetlab/tools/portlib/`, in Python
rather than shell, so its proofs are tested on throwaway repositories like the guard
(`test_port.py`, `test_port_plan.py`). It runs git only, never Gradle. Steps and recovery:
`grnetlab/docs/PORT-ROUTINE.md`. What changed from the decision above:
- **One proof over every path** replaces the per-hook "diff of diffs": our own files keep the
  same blob after every commit; each commit changes upstream files as it did before the move;
  each upstream file we change is the new release's text plus exactly our lines, with none of
  upstream's lost (this catches a wrong conflict resolution); every other path is the new
  release's. `git range-diff` stays, as a report.
- **Watched paths are a report, not a gate**: they carry no object ids, and the port reports the
  ones that changed between the two releases. The build and tests of the port branch are the
  gate (decided 2026-12-06).
- **The base in its own file**, `grnetlab/upstream-base.toml`, changed only by the port commit
  (`Patch: upstream-base`), so port commits fold into one at the next port. The port commit
  changes nothing else; a proof checks that, and it records the old tip (`Ported-From:`).
- **The tidy** sorts the five kinds by their paths and folds the commits of one `Patch:` id into
  one, but never moves a commit past one that touches the same file, so it cannot conflict; the
  tidied series is proven to give the same tree.
- **Open work** is a `feat/` branch on origin with a commit that no release branch on origin has,
  by history or by content (`git cherry`). Every release branch counts, because a port folds
  fixes and old release branches stay. Not by `Patch:` id: an unmerged fix carries the id of the
  change it fixes. A branch left out on purpose is named with `--parked` (a `Parked:` line in the
  port commit).
- **`--retire <id>=<reason>`** drops a `Patch:` id on purpose (a hook upstream took, a dropped
  experiment), recorded as a `Retired:` line. A commit that becomes empty stops the move instead
  of vanishing.
- git's behaviour is fixed for each run (no autosquash, no moving other branches, `rerere` on
  without staging a replayed resolution), and a dry run works in a throwaway clone, so its
  remembered resolutions never reach a real port.
- **Upstream's code in CI.** A `port/` branch is built with the debug signing key on disk
  (`DEBUG_KEYSTORE_B64`), before anyone here has read the new release: its merge into
  `grnetlab/<version>` builds the same code with the same key anyway, and the APK is needed for
  the phone check before that merge. The drift job builds upstream's `main` with a read-only
  token, no secrets and no Gradle cache saved by setup-gradle; code in it could still write
  Actions cache entries through the runner's own token, which later builds with the key read.
  Accepted: the code is the European Commission's reference wallet, which the fork builds at
  every port anyway, and the key is only the debug signing key of the maintainer's own builds.

## Update 2026-12-08: H4 and H5 as built (Phase 3); how a lost hook fails
- **H4** (`MainActivity.kt`, 1 line of 4): after `featureIssuanceGraph(it)`, each contribution's
  `graphs(navController)` (H3's contract, empty by default), with the full name of
  `appContributions` so that no import line is added.
- **H5** (1 + 1 + 3 lines, the budgets 2, 2 and 3): `VARIANT_SETUP("variantSetupId")` after
  `CHANGELOG`; `fun getVariantSetupRoute(): String? = null` after `getChangelogUrl()`; in
  `SettingsViewModel`, a branch that emits `SwitchScreen(route)` when the route is not null.
  Upstream's interactor lists no such item, so demo and dev do not change. The names are neutral,
  so the hook can be offered upstream. Kept, not dropped: without it the only ways in are a
  launcher shortcut or a second activity, and both need a hook in upstream's link handling and
  cannot use upstream's PIN screen.
- **A lost hook:** G1 now fails each hook marked `in` whose file has no line with its marker
  `grnetlab:H<n>` (or whose file is gone). A hook whose lines were all lost at a port (a conflict
  resolved to upstream's side) leaves its file unchanged, so the budget, marker and anchor checks
  never saw it. This replaces the composition test planned for H4: a Robolectric start of
  `MainActivity` might do it (not verified) but costs far more. A broken hook still fails the
  build or a test (H5: `SettingsHookTest`, which drives upstream's `SettingsViewModel`); a broken
  H4 shows on the phone with the first screen it brings.

## Update 2026-12-24: H5 changed, H6 added (ADR-0017)
- **H5** now gives a row of Settings a route: `SettingsItemUi.kt` 2 (the field `route`, the kind
  `VARIANT`), `SettingsViewModel.kt` 3 (an event that opens a route, its branch, the kind's branch),
  `SettingsScreen.kt` 1 (a tap sends the route). `SettingsInteractor.kt` has no line any more.
- **H6**, the same in the side menu: `SideMenuItemUi.kt` 3 (`route`, `endsGroup`, `VARIANT`),
  `DashboardViewModel.kt` 7, `SideMenuScreen.kt` 2 (a tap sends the route; a stronger line after a
  group). The line that draws it ends in `else` before upstream's own `if`, so upstream's lines stay
  as they are.
