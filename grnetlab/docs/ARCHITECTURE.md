# Architecture of the GRNET Wallet Lab fork

How our code sits beside upstream's, the rules it follows and how they are checked. Upstream's
own architecture is described in its [README](../../README.md) and [wiki](../../wiki/); this file
covers only what this fork adds. Decisions are in [adr/](adr/); commit and PR rules in
[COMMITS.md](COMMITS.md).

**State (2026-12-26):** the flavour `grnetlab`, its icon and logos, Greek for our screens and
upstream's (ADR-0011), our build rules, hooks H1 to H6, the wiring point, the first platform
modules, key protection (ADR-0006), the menus (ADR-0017), the stop for a
stored profile this build does not have (ADR-0007), a wallet for each profile and the switch
between them (ADR-0012), "What they know about me" (ADR-0013), "Explain what just happened"
(ADR-0015), the demos (ADR-0016), the check of the open profile's servers (ADR-0018), the
notifications about a revoked or suspended document (ADR-0019), the app's language and diagnostics (ADR-0014), "Upstream dev"
(ADR-0008), the trust modules and the choices of a profile that is a context of its own
(ADR-0010), the first pilot's profile, "WE BUILD", which uses them, and the port routine exist;
the default profile, "Upstream demo", changes nothing of upstream's configuration but the place
of its files, and that only on a phone where an earlier build switched to another profile
(ADR-0012). This file describes the structure every change must follow from the first module on.
"Planned" marks what is not built.

## Principles
1. **Upstream stays upstream.** Upstream's code and its `demo` configuration compile unchanged.
   Our work lives in our own folders; upstream files change only at a few listed hooks.
2. **Every port is cheap and proven.** Our commits are a short series rebased onto each upstream
   release; a port routine proves that nothing of ours was lost (ADR-0001).
3. **Our logic does not depend on upstream.** Rules and models live in plain Kotlin core modules;
   thin adapters translate to upstream and wallet-core (ADR-0002).
4. **Rules are checks.** Each rule below has an id; the guard, detekt, the compiler or a test
   enforces it, in CI and on every pull request.

## Quality bar
What a change is judged by besides the checks below; the reviewer agent reads it too.
- When goals conflict, the higher one wins:
  1. clean architecture, so upstream's additions come in easily;
  2. defence against mistakes, a coding session's own included;
  3. easy to extend for demos and scenarios;
  4. the maintainer's time: every click, merge, decision and phone check;
  5. a working pilot wallet, soon.

  A safeguard stays only if what it prevents costs more than the safeguard costs over the
  project's life.
- Better than upstream where upstream is weak, and known pitfalls avoided even where upstream
  has them. Upstream's own code stays upstream's: a piece is replaced only when needed.
- Robust and self-explanatory, without shortcuts. Tooling too: typed; tested against real
  failure cases, each test seen failing once against broken code; clear errors; recovery
  described in its `--help`.
- Every assumption is checked in source: library APIs at the pinned version, the classpath,
  lifetimes, what tests resolve.
- Upstream stays cheap to follow: hooks as small as possible, and each port proven by
  machines, not by someone reading code.
- Checks steer towards good code early and cheaply, and create no manual work. Changes to the
  checks are batched.
- EUDI choices follow ARF v3.0.0, cited by file and section.
- Reports are faithful: a check that did not run is SKIP and one that did not finish is
  NO ANSWER. Neither is a PASS.

## The build
- One added flavour, `grnetlab` (app ID `gr.grnet.eudiwallet.lab`, name "GRNET Wallet Lab",
  version name `<upstream version>-grnetlab`), declared only in the app module by our plugin
  `grnetlab.app` (hook H2). Every library module falls back to upstream's `demo` flavour, so
  upstream's demo classes and resources are used without copies. Upstream's `demo` and `dev`
  variants stay exactly upstream's. In the app module, `grnetlab.app` turns compiler warnings
  into errors in the Kotlin tasks of our flavour only (S1); they compile only our code, since
  upstream's app module has no Kotlin. Our adapter and screen modules join the flavour by
  themselves. The flavour's unit tests (`app/src/testGrnetlab/`) also get upstream's test
  helpers, `:test-logic` (Mockito, coroutines-test, Turbine, its `CoroutineTestRule`).
- Resources: our flavour replaces upstream's launcher icon and logos by name in
  `app/src/grnetlab/res` (ADR-0009), and its `values-el` translates upstream's texts and plurals
  under upstream's names (ADR-0011); every other resource of ours is named `grnetlab_*`, so none
  replaces one of upstream's by accident. `IdentityResourcesTest` checks on the merged app that
  ours win, `IdentitySourcesTest` checks the names, the translations against the English they
  were made from, and that upstream's English is still that one.
- Hook H1 includes our build logic (`grnetlab/build-logic`: our plugins) and applies
  `grnetlab/gradle/settings.gradle.kts`, which includes our modules, found by folder (ADR-0004).
- Libraries we add go in our own version list `grnetlab/gradle/grnetlab.versions.toml`, made
  with the first one; upstream's `gradle/libs.versions.toml` is never edited.
- The app name comes from `tools:replace="android:label"` in
  `app/src/grnetlab/AndroidManifest.xml`.
- `./gradlew grnetlabCheck` runs our checks: in each of our modules, its tests (and on core
  modules the coverage minimum). `./gradlew -p grnetlab/build-logic check` tests our build
  logic.

## Kinds of change
Each change belongs to one kind. The kind decides its folder, its commit lines and its place in
the series.

| Kind | What | Where | Active | Commit lines |
| --- | --- | --- | --- | --- |
| Hooks | the few lines in upstream files | listed in [`upstream-paths.toml`](../upstream-paths.toml) | always | `Hook:`, `Upstream-Status:` |
| Platform | profiles, profile switch, menus, trust building blocks, diagnostics | `grnetlab/platform/` | always | `Patch:` |
| Pilots | profiles and adapters for a Large Scale Pilot | `grnetlab/pilots/<name>/` | only in that pilot's profile | `Patch:` |
| Derived | features re-built from a study of another fork | `grnetlab/derived/<feature>/` | per profile or setting | `Patch:`, `Origin:` |
| Lab | experiments | `grnetlab/lab/<experiment>/` | only in the Lab profile | `Patch:`, `Experiment:` |

Series order at every port: hooks, platform, pilots, derived, lab. An experiment can be dropped
from the top without touching anything below it. Between two ports, the port commit
(`Patch: upstream-base`) and the changes merged since sit above the lab commits; the next
port's tidy puts each in its place.

## Modules: core, adapters, screens (ADR-0002)
| Kind of module | Name ends in | Built with (upstream's recipe, then ours) | May depend on | Holds |
| --- | --- | --- | --- | --- |
| Core | `-core` | `project.jvm.library`, `grnetlab.core` | other core modules, Kotlin standard library, kotlinx (coroutines) | rules and models: no Android, no upstream, no wallet-core |
| Adapter | `-adapter` | `project.android.library` (+ Koin), `grnetlab.adapter` | core, adapters, upstream logic modules, wallet-core | translation to upstream and wallet-core, Koin wiring, storage on the phone, restart |
| Screens | `-feature` | `project.android.feature`, `grnetlab.feature` | adapters, core, upstream logic modules and `:common-feature`; platform screens also `:dashboard-feature` and `:startup-feature` | our screens |

A module is a folder `grnetlab/platform/<name>` or `grnetlab/<pilots|derived|lab>/<unit>/<name>`
with a `build.gradle.kts`; it becomes `:grnetlab-<name>` (ADR-0004). Its `plugins { }` block
names upstream's recipe first, then ours.

Platform modules (Kotlin package `gr.grnet.eudiwallet`):
- `:grnetlab-profile-core`: profile model (closed types, stable ids), built-in profiles, the
  store's rules behind the interface `ProfileStorage`, the switch rules. Built: the model with
  "Upstream demo" and "Upstream dev" (addresses moved with `AddressMoves`), `ProfileCatalog`, the
  store's rules (which profile is open, and where its wallet is: `WalletPlace`, ADR-0012),
  `ProfileSwitchRule`, and the choices of a profile that is a context of its own: its trust, its
  issuers, reusable PIDs (ADR-0010).
- `:grnetlab-trust-core` (ADR-0010): whom a wallet trusts, as our own types: CA certificates for
  each purpose, a rule for each attestation type. It knows nothing about profiles.
- `:grnetlab-trust-adapter` (ADR-0010): `trustOnly`, which replaces every trust source of
  wallet-core's configuration with those settings, and `TrustedCas`, the source it gives.
- `:grnetlab-profile-wallet-adapter` (ADR-0012): the files of each profile's wallet
  (`WalletFolder`), upstream's database opened from them (`ProfileDatabaseContext`), wallet-core's
  configuration pointed at them (`keepWalletIn`), and "Reset wallet" for every profile, which also removes the notices
  (`WalletEraser`, `AllWalletsResetController`). `profileWalletAdapterModule` replaces upstream's
  `DatabaseService` and `WalletCoreResetController` bindings.
- `:grnetlab-upstream-adapter`: our `WalletCoreConfig` wrapper (delegation), our `ConfigLogic`
  wrapper, the profile store on the phone, the restart, the profile switcher, the app's language,
  our Koin modules.
  Built: `ProfileStorageImpl` (SharedPreferences, `commit()`), `ProfileWalletCoreConfig`,
  `ProfileConfigLogic` (the signing services), `CauseLoggingWalletCoreLogController` (Wallet
  Core's errors logged with their causes, ADR-0005), the profile switch (`ProfileSwitcherImpl`,
  and `BrowserListRefill` for the documents Android offers to websites, ADR-0012), the app's own
  language (`AppLanguage`, ADR-0014), the restart both end with (`CleanRestart`) and
  `upstreamAdapterModule`, which binds the active profile, the place of its wallet
  and the switcher and replaces upstream's `WalletCoreConfig` (upstream's under the active
  profile, under key protection), `ConfigLogic`, `WalletCoreLogController`, and the binding
  through which WorkManager makes each of upstream's workers: upstream's own worker under a known
  profile, `UnknownProfileWorker` (does nothing) under an unknown one (ADR-0007).
- `:grnetlab-key-protection-core` (ADR-0006): where wallet-core makes its keys (the rule), the
  StrongBox check's results and the rules of its stored record, the start gate's wait rule.
- `:grnetlab-key-protection-adapter` (ADR-0006): the StrongBox check (`StrongBoxCheckImpl`, on
  multipaz as wallet-core makes its keys), its record on the phone, `TeeDpopSecureArea`,
  `KeyProtectionWalletCoreConfig` and `keyProtectionAdapterModule`. Our one `WalletCoreConfig`
  binding has three layers: key protection around the profile around upstream's. Key protection
  acts only on upstream's StrongBox policy `IfSupported` and wallet-core's default DPoP;
  `UpstreamKeySettingsTest` in `app/src/testGrnetlab/` fails at a port that changes them.
- `:grnetlab-known-data-core` (ADR-0013, ADR-0015): one request for data and what became of it
  (`DataRequest`); which data each organisation received, computed from the requests that sent some
  (`byParty`), and whether it could recognise the user again.
- `:grnetlab-known-data-adapter`: upstream's transaction history read as those requests
  (`RequestHistory`) and sharings (`SharingHistory`).
- `:grnetlab-known-data-feature`: the screens "What they know about me" (`GRNETLAB_KNOWN_DATA`,
  `GRNETLAB_KNOWN_DATA_PARTY`) and "Explain what just happened" (`GRNETLAB_LATEST_EXPLANATION`,
  `GRNETLAB_REQUESTS`, `GRNETLAB_EXPLANATION`), which open upstream's transaction details.
- `:grnetlab-demos-core` (ADR-0016): a demo as data (`Demo`: the profile and documents it needs, its
  steps, its texts in both languages), what of it is ready, and the demos on the EU's test servers.
- `:grnetlab-demos-adapter`: the open profile and the documents that can be shown now (`WalletState`).
- `:grnetlab-demos-feature`: the list of demos (`GRNETLAB_DEMOS`) and one demo (`GRNETLAB_DEMO`), which
  leads to upstream's "Add document", to a web page and to our screens.
- `:grnetlab-server-check-adapter` (ADR-0018): whether the open profile's issuers and wallet provider answer and fit its
  settings (`ServerCheck`), read from the wallet's own configuration; it keeps nothing.
- `:grnetlab-notices-core` (ADR-0019): what the user is told when an issuer changes a document's status (`noticeStep`).
- `:grnetlab-notices-adapter` (ADR-0019): Android's notifications about it (`StatusNotices`), told where upstream records the change
  (`TellingRevokedDocumentDao`), and whether the phone shows them (`NoticesSwitch`). `noticesAdapterModule` replaces upstream's
  `RevokedDocumentDao` binding.
- `:grnetlab-setup-feature`: our platform screens. Built: the start gate
  (`StartGateSplashInteractor`, which replaces upstream's `SplashInteractor` binding: key
  protection's first-start wait, ADR-0006, and the stop for an unknown stored profile, ADR-0007);
  the two menus (ADR-0017): what upstream's side menu lists (`VariantDashboardInteractor`, hook H6)
  and its Settings (`VariantSettingsInteractor`, hook H5), which replace upstream's
  `DashboardInteractor` and `SettingsInteractor` bindings; the screens they lead to: the profiles,
  where tapping one switches to it and "Check" asks the open one's servers (`GRNETLAB_PROFILES`), "About EUDI Wallet" (`GRNETLAB_ABOUT`),
  the notifications (`GRNETLAB_NOTIFICATIONS`, ADR-0019), the app's language (`GRNETLAB_LANGUAGE`, ADR-0014), Advanced (`GRNETLAB_ADVANCED`), and from there
  the log with the card "About this wallet" and "Check again" (`GRNETLAB_DIAGNOSTICS`); the blocking
  screen
  `GRNETLAB_PROFILE_BLOCKED`; and `VariantConfigUILogic`, which replaces upstream's
  `ConfigUILogic` binding so that a locked wallet stays on the blocking screen.

Pilots, derived features and lab follow the same rule: a core part and, only if they touch
upstream or wallet-core, an adapter part. Built:
- `:grnetlab-webuild-core`: the profile "WE BUILD", as data only: its servers, the CAs on its
  lists, its attestation rules ([its document](../pilots/webuild/README.md)).

To remove a pilot, in one pull request (`feat/` branch):
- its folder `grnetlab/pilots/<unit>/`, its line in the app's `BuildProfiles.kt`, and its demos in `BuildDemos.kt` if it has any;
- the tests that name it, which fail until then: `BuildProfilesTest`, `BuildProfilesConfigTest`;
- what no test notices: this file's paragraph on what exists (its start) and the entry above, and its paragraph in
  [the README](../../.github/README.md);
- an exception type that no issuer states any more (`PushedRequestsChoice`, `ResponseEncryptionChoice`, ADR-0010).

On phones its documents stay, closed, until "Reset wallet" (ADR-0012). A phone that has it open stops at
the blocking screen until another profile is chosen there (ADR-0007).

### Dependency directions
Our build logic fails the build on any other dependency (`ModuleRules.kt`, ADR-0004):
- Screens → adapters → core. Core depends on nothing of upstream (and the compiler refuses an
  Android or upstream import there: the dependency is not there).
- Upstream's recipes add `:common-feature` to adapters and screens, and `:test-feature` to
  screens' tests; adapters must not use `:common-feature` (A2).
- Our platform screen modules may also use two upstream screen modules, to wrap an interactor
  next to the screen it leads to: `:dashboard-feature` (the menus wrap
  `DashboardInteractor`, hook H6, and `SettingsInteractor`, hook H5) and `:startup-feature` (the start gate wraps
  `SplashInteractor`). Pilot, derived and lab screens may not (ADR-0002, update 2026-12-08).
- Pilots, derived and lab → platform → upstream. A pilot, derived feature or experiment uses
  only platform modules and its own unit's. Nothing but the app depends on pilot or lab code.
- Trust code knows nothing about profiles (kept by review: the build allows one adapter or core
  module to use another).
- Only wiring code decides by profile; `when (profile)` appears nowhere else. Wiring code is our
  Koin modules and the adapters' configuration wrappers (`ProfileWalletCoreConfig`,
  `ProfileConfigLogic`), which map a profile's choices onto upstream's settings in one place.

### One wiring point
Our Koin modules are listed in one place, in a fixed order: `GrnetlabContribution` in
`app/src/grnetlab/`, the flavour's one `META-INF/services` entry for hook H3's `AppContribution`.
H3 loads them after upstream's; upstream's demo and dev name no contribution. A test in
`app/src/testGrnetlab/` checks that the flavour names exactly this one. This build's profiles are
listed beside it, in `BuildProfiles.kt`: the platform's, then each pilot's; so are the tools of
the side menu, in `BuildTools.kt` (ADR-0013, ADR-0017), and the demos, in `BuildDemos.kt` (ADR-0016).
Contributors to lists (navigation graphs,
Settings entries) have an explicit order and names; our routes start with `GRNETLAB_`. The
composition test (A5, `CompositionTest` in `app/src/testGrnetlab/`) starts the graph through
upstream's `setupKoin` with H3, checks that our modules are loaded and resolve, and lists the
exact upstream bindings we replace (now `WalletCoreConfig`, `ConfigLogic`,
`WalletCoreLogController`, `WalletCoreResetController`, `DatabaseService`, `RevokedDocumentDao`, `SplashInteractor`,
`DashboardInteractor`, `SettingsInteractor`, `ConfigUILogic` and each worker's `ListenableWorker`); any other fails it,
and so does an upstream worker that no binding of ours covers. Where our wrappers reach upstream's
database (SQLCipher, which cannot load there) or its encrypted preferences, it uses inert
stand-ins: the documents and history controllers, the workers' DAOs, `ConfigLogic` and
`PrefsController`.

## Extension points in upstream code (hooks)
Each hook is its own `hook:` commit at the bottom of the series. The full list, with line budgets
and anchors, is [`upstream-paths.toml`](../upstream-paths.toml).

| Id | Where | What | State |
| --- | --- | --- | --- |
| H1 | `settings.gradle.kts`, in `pluginManagement { }` and after `rootProject.name` | include our build logic; apply our settings script | in |
| H2 | `app/build.gradle.kts`, in `plugins { }` | name our plugin `grnetlab.app` (the flavour) | in |
| H3 | `AssemblyModule.kt` | a small contract (Koin modules, navigation graphs) found through `ServiceLoader`; load the contributed Koin modules after upstream's, inside `startKoin { }` | in |
| H4 | `MainActivity.kt` | after upstream's graphs, one line that adds each contribution's navigation graphs | in |
| H5 | Settings (`SettingsItemUi`, `SettingsViewModel`, `SettingsScreen`) | a row may have a `route` (null upstream) and the kind `VARIANT`; a tap on it opens the route; `VariantSettingsInteractor` says which rows there are | in |
| H6 | the side menu (`SideMenuItemUi`, `DashboardViewModel`, `SideMenuScreen`) | the same for its items, and `endsGroup`, a stronger line after an item; `VariantDashboardInteractor` says which items there are | in |

Designs and budgets: ADR-0001, "Update 2026-12-06"; H4 as built: its update of
2026-12-08; H5 and H6: its update of 2026-12-24.

Hook rules (check G1):
- add lines, don't edit them; next to the anchor in `upstream-paths.toml`, a whole line that
  does not change and appears once in the file; never at the end of a file;
- one marker comment `grnetlab:H<n>` on each changed block;
- within the line budget in `upstream-paths.toml`, raised only through an ADR;
- a lost hook fails: G1 refuses a hook marked `in` whose file has no line with its marker; a
  broken one breaks the build (H1, H2, the exhaustive `when` of H5 and H6) or a test (H3: the composition
  test; H5 and H6: `SettingsHookTest` and `SideMenuHookTest` in `app/src/testGrnetlab/`, and
  `UpstreamSettingsTapTest`; the tap in the side menu only the phone shows). A broken H4 crashes the app when it navigates to one of
  our routes: from the menus, and under an unknown profile every start. `GrnetlabGraphsTest` checks the graph our contribution adds, not MainActivity's
  call; that shows on the phone.

## Upstream paths
[`upstream-paths.toml`](../upstream-paths.toml) is the single list of where our work meets
upstream:
- `[own]`: our own paths, our folders included;
- `[[hook]]` and `[[edit]]`: the only upstream files we may change, with budgets (a hook that
  spans several files has one entry per file);
- `[[watch]]`: upstream files and folders our work depends on, each with what of ours depends
  on it (`ours`). A port reports the ones that changed between the two releases, and the
  weekly drift job the ones that changed on upstream's `main`: a report to read, not a gate. The
  build and tests of the port branch are the gate (CI builds `port/` branches).

Any other path outside our folders is an upstream file and must not change (check G1).

The upstream release under our series is in [`upstream-base.toml`](../upstream-base.toml)
(`base_tag`, `base_commit_id`), on its own so that port commits fold into one. Only the port
commit changes it ([PORT-ROUTINE.md](PORT-ROUTINE.md)). The guard (G1), the app build (the
version name) and the port routine read it. The guard refuses the two keys in
`upstream-paths.toml`.

## Patterns
Follow upstream's patterns; these files show them:

| Pattern | Upstream exemplar |
| --- | --- |
| View model → interactor → controller | `dashboard-feature/.../ui/settings/SettingsViewModel.kt` → `.../interactor/SettingsInteractor.kt` → `core-logic/.../controller/` |
| Interface plus `Impl` in the same file | `SettingsInteractor` / `SettingsInteractorImpl` |
| Koin DSL in `di/`, with `provide…` functions | `dashboard-feature/.../di/FeatureDashboardModule.kt` |
| Configuration behind an interface | `core-logic/.../config/WalletCoreConfig.kt` |

Our code is stricter than some upstream code (rule G5): constructor injection only, no
`runBlocking`, no `GlobalScope`, no service-locator calls.

A test that starts a Koin application (`koinApplication { }`) closes it after the test: a
module's `single` keeps its instance in the module object, which every test shares, until the
application that made it is closed.

## Checks
| Id | Rule | Checked by | From |
| --- | --- | --- | --- |
| G1 | Upstream files change only as `upstream-paths.toml` allows, within budget, marked; each hook marked `in` keeps its marker | guard | Phase 0.5 |
| G2 | Commit prefix and lines; exactly one parent per commit | guard, commit-msg hook | Phase 0.5 |
| G3 | No new suppressions, ignores, baselines or exclusions, no Gradle switch that turns a check off (warnings, test or lint failures, Kover bounds); no deleted tests; otherwise only the maintainer merges | guard, run from the base branch | Phase 0.5 |
| G4 | Licence header and package in new Kotlin files | guard | Phase 0.5 |
| G5 | No `runBlocking`, `GlobalScope`, `KoinComponent`, `inject()`, `KoinPlatform` in our code | guard, detekt | Phase 0.5 |
| G6 | Changed code comes with changed or new tests | guard | Phase 0.5 |
| G7 | No secrets | pre-commit hooks, in CI on our paths | Phase 0.5 |
| G8 | The three kinds of change only the maintainer merges (ruleset bypass), not by themselves (see ADR-0003, Consequences) | guard, run from the base branch | Phase 0.5 |
| S1 | detekt (with its ktlint rules) on our Kotlin; no compiler warnings in our modules | `grnetlab/tools/detekt.sh` (configuration `grnetlab/quality/detekt.yml`); compiler, warnings as errors (our build logic: our modules, and our flavour's Kotlin in the app module) | Phase 0.5 / 1 |
| A1 | Core modules depend on no Android, upstream or wallet-core code | compiler, our build logic | Phase 1 |
| A2 | Adapters never use upstream screen code (`eu.europa.ec.*feature`) | guard | Phase 1 |
| A3 | Dependency directions; `when (profile)` only in wiring | our build logic; Konsist tests (later) | Phase 1 |
| A4 | Upstream's patterns (see "Patterns"); libraries in our own version list | review (the reviewer agent); G8 for libraries | Phase 1 |
| A5 | Our Koin graph resolves with upstream's real module list; we replace only the expected bindings | composition test (`CompositionTest`) | Phase 1 |
| T1 | A test per profile that builds its final wallet configuration | unit tests | Phase 3 |
| T2 | Unit tests cover at least 80 % of the lines of each core module | Kover (our build logic) | Phase 1 |

The guard (`python3 grnetlab/tools/guard.py`, see `--help`) prints one line per check: PASS,
FAIL, WAIT (only the maintainer merges it, with the ruleset's bypass; in the required check
`guard-base` a WAIT fails) or SKIP. SKIP means the check did not run; it never counts as PASS.
It reads only git objects, so it can check a pull request without running its code; its tests
(`grnetlab/tools/test_guard.py`) prove each check refuses a deliberate violation.

Pull requests open themselves and routine ones merge themselves (ADR 0003, COMMITS.md):
`grnetlab-open-pr.yml` runs `grnetlab/tools/open_pr.py` from the default branch, using the
token kept in the environment `grnetlab-pr` (only the current release branch may use it) under
the name `GRNETLAB_PR_TOKEN`. It turns on auto-merge, or merges a routine pull request that is
already green after reading its three required checks as passed. It runs no code from a pull
request; its tests are `grnetlab/tools/test_open_pr.py`.

A new upstream release comes in through the port routine (`grnetlab/tools/port.py`, steps in
[PORT-ROUTINE.md](PORT-ROUTINE.md), ADR-0001): it moves the series onto the release in a
`port/<version>` branch and proves that nothing of ours was lost and nothing of upstream's
changed. It runs git only, and its tests (`grnetlab/tools/test_port.py`,
`test_port_plan.py`) work on throwaway repositories. On a `port/` branch the guard takes the
upstream release tag under it as its base; before the port commit it stops and says that a
port is in progress (the routine's `check` proves the branch then). CI builds and tests
`port/` branches, runs the guard and detekt on the whole series (`port-guard`), and keeps their
APK. The weekly drift job (`.github/workflows/grnetlab-drift.yml`)
rehearses the next port: the routine's dry run onto upstream's `main`, then CI's build and tests
(`grnetlab/ci/build-and-test.sh`) on the result, with a read-only token and no secrets. There
upstream's new texts are listed for the next port and are no failure (ADR-0011).

Claude Code sessions in this repository run hooks (`.claude/settings.json`,
`.claude/hooks/grnetlab_hooks.py`; `--help` lists each one) that apply the same rules while the
code is written, from the guard's own definitions:
- before an edit: a question before an upstream file off the hook list, or the personal
  settings file `.claude/settings.local.json`, is changed (check files do not ask: their pull
  request is merged only by the maintainer); the rules for the area, once per session;
- after an edit of our Kotlin: G4, G5 and detekt on that file;
- before a push: the report of the read-only reviewer agent
  (`.claude/agents/grnetlab-reviewer.md`) for the commit each pushed branch points to;
- before the session stops on a `feat/` or `port/` branch: the guard (without G7);
- project settings changed during a session are not reloaded;
- when the hooks' script is not in the working tree (a port's stopped move), each hook prints
  `grnetlab hooks: SKIP <hook>: ...` and lets the action through.

They help; CI still decides. They are written for the maintainer's sessions, which load his
private notes (`grnetlab/notes/`, a local link outside git): without the notes every edit is
refused, as the `CLAUDE.md` stub says, and the stop hook reminds him to record a change there.
The hooks check that the link exists and compare commit times; nothing reads the notes' content.
Only the stub, the hooks and the documents that describe them (this file, the reviewer agent)
name the notes. Git worktrees are not covered. Contributors without the notes turn the hooks off
as `--help` says.

## Definition of Done
A change is done when:
- CI is green: build, unit tests, and every guard check PASS (a pull request that touches only
  files the app build never reads is green without a build; its merge builds);
- the code changed comes with tests, and no check was weakened;
- upstream files changed only within the listed hooks and budgets;
- a decision that shapes the code is an ADR in the same PR;
- this file, `upstream-paths.toml` and the README are still true;
- for the three flagged kinds (and a G3 or G6 WAIT), the maintainer merges it with the ruleset's
  bypass after reading the checks.

A release (a new `grnetlab/<version>` or a port) is done when, in addition, the port routine's
checks pass, the app passes the phone check list, and the state is tagged
`grnetlab/<version>-r<n>`.
