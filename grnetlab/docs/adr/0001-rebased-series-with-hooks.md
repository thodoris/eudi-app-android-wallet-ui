# 0001. A rebased series on each upstream release, with a few hooks

- Status: accepted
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
