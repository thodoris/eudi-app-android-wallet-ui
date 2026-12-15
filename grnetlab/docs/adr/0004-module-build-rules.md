# 0004. Our modules and the app's flavour: our plugins on upstream's recipes

- Status: accepted; updated twice 2026-12-08 and on 2026-12-15 (at the end)
- Date: 2026-12-06

## Context
- ADR-0002 builds our modules with upstream's recipes (`project.jvm.library`,
  `project.android.library`, `project.android.feature`) and sets rules on top of them: dependency
  directions (A1, A3), no compiler warnings in our modules (S1), and a coverage minimum on core
  modules. These are checks, so they must sit in one place that only the maintainer changes
  (G8). Each module's own build file must not have to repeat them.
- Upstream's recipe turns compiler warnings into errors only when the project property
  `warningsAsErrors` is set, for every module at once (`KotlinAndroid.kt`, `configureKotlin`).
  The same recipe opts every module in to `kotlinx.coroutines.ExperimentalCoroutinesApi` and
  `FlowPreview`; in a module without coroutines the compiler warns that the marker is
  unresolved (seen in CI on a core module, 2026-12-06).
- A Gradle settings script cannot use Kotlin's or Kover's Gradle types: they reach the build
  through the root project's classpath (`build.gradle.kts`, `apply false`). Upstream's own rules
  are typed Gradle plugins in an included build (`build-logic/`), compiled against Android's,
  Kotlin's and Kover's plugins as `compileOnly` from upstream's version catalog.
- A Kotlin script applied with `apply(from = ...)` does not see the Android plugin's types: the
  first CI run of this design (2026-12-06, run 47699935831) failed on
  `grnetlab/gradle/app.gradle.kts` with "Unresolved reference 'android'".
- Gradle's documentation (composite builds, "Plugins for Build Scripts") includes plugin builds
  in `pluginManagement { }` and calls that more reliable for the `plugins { }` block.
- Hook H1 has a budget of two lines in `settings.gradle.kts`. Every module listed by hand in a
  settings file would make each new module a change to that file.
- Read at tag `Wallet/Demo_Version=2026.12.44-Demo_Build=44` (Gradle 9.9.3, Android plugin
  9.5.3, Kotlin 2.4.21, Kover 0.9.11) on 2026-12-06.

## Decision
- Hook H1 includes our build logic `grnetlab/build-logic` in `pluginManagement { }`, named
  `grnetlab-build-logic` (upstream's own is also a folder `build-logic`), and applies
  `grnetlab/gradle/settings.gradle.kts`, which:
  - includes every module found by folder: `grnetlab/platform/<name>` and
    `grnetlab/<pilots|derived|lab>/<unit>/<name>`, with a `build.gradle.kts`, where `<name>` ends
    in `-core`, `-adapter` or `-feature`. It becomes the project `:grnetlab-<name>`. Two modules
    with one name fail the build;
  - fails the build for such a module unless it applies our plugin of its kind, so no module
    escapes the rules below;
  - registers the root task `grnetlabCheck`.
- Hook H2 names `grnetlab.app` in the app's `plugins { }`, after upstream's recipe. It adds the
  flavour `grnetlab` (dimension `contentType`, falling back to `demo`; app ID
  `gr.grnet.eudiwallet.lab`; version name `<upstream version>-grnetlab` from `base_tag`), and
  adds every adapter and screen module of ours to it (`grnetlabImplementation`).
- `grnetlab/build-logic` also holds three plugins for our modules, `grnetlab.core`,
  `grnetlab.adapter` and `grnetlab.feature`. A module applies upstream's recipe first, then ours:
  ```kotlin
  plugins {
      id("project.jvm.library")
      id("grnetlab.core")
  }
  ```
  Each plugin:
  - fails the build unless the module is one of ours of its kind, with upstream's recipe already
    applied;
  - sets `allWarningsAsErrors` on the module's Kotlin compilation, after the recipe's own setting;
  - checks every project dependency the module declares, whenever it is declared, against the
    rules of ARCHITECTURE.md, "Dependency directions", and the libraries of a core module's main
    code (Kotlin and kotlinx only; no jar named by path);
  - registers the module's `grnetlabCheck`: core runs `test` and `koverVerify`, with a Kover
    rule of at least 80 % of lines; adapters and screens run `testDemoDebugUnitTest`;
  - on a core module, removes upstream's two coroutines opt-ins: core code opts in where it
    uses them.
- The rules are plain functions (`ModuleRules.kt`, `AppRules.kt`) with unit tests, run as a
  build of their own (`./gradlew -p grnetlab/build-logic check`), which does not depend on how
  the root build includes it. `./gradlew grnetlabCheck` runs every module's checks (the root
  task is empty, so the name works before the first module).
- CI runs both, with upstream's unit tests.
- Both the build logic and the settings script are check files: only the maintainer merges a
  change to them (G8).

## Consequences
- A new module is a folder with a `build.gradle.kts` of a few lines; it joins the app by
  itself. Its PR touches no check file and merges by itself when green, unless a line matches
  one of G3's Gradle patterns (a task turned off, an exclusion, a Kover bound); then the
  maintainer merges it.
- A dependency the rules forbid fails the build's configuration, with the rule's id and
  ARCHITECTURE.md's section in the message. G3 holds a change that turns a check off in a
  Gradle file (warnings, failures, Kover bounds).
- Two plugin builds named after their folder would clash (upstream's is `build-logic` too), so
  ours is named explicitly.
- The flavour (app ID, version name) is in the build logic, so changing it is a change to the
  checks, merged by the maintainer; that happens rarely (a trial app ID before the pilots).
- Our Android modules have upstream's flavours only (`demo`, `dev`); the app's `grnetlab`
  flavour uses their `demo` variant.

## Alternatives
- The flavour in a script applied by H2 (`apply(from = ...)`): it cannot use the Android
  plugin's types (seen in CI, above); untyped access through Groovy would work but is fragile.
- Our build logic included outside `pluginManagement { }`: one hook line fewer, but plugin
  resolution for `plugins { }` is what Gradle documents as reliable only there.
- The rules in the settings script, applied to each of our projects: Kotlin's and Kover's types
  are not on its classpath, so the code would be untyped and untested.
- Each module's build file sets its own rules: each new module could forget or weaken them, and
  every module would repeat them.
- Upstream's `warningsAsErrors` property, set for our projects only: it holds as long as
  upstream keeps the property, and nothing would show if it went.
- Modules listed by hand in a settings file: every new module would change that check file.

## Update 2026-12-08: warnings are errors in our flavour's Kotlin
`grnetlab.app` also turns compiler warnings into errors in our flavour's Kotlin tasks
(`compileGrnetlab<Variant>Kotlin`, unit and device tests included), after the recipe has set
its own flag (S1). Those tasks compile only our code: upstream's app module has no Kotlin.
Upstream's flavours keep upstream's setting.

## Update 2026-12-08: the flavour's unit tests get upstream's test helpers
`grnetlab.app` gives the flavour's unit tests upstream's test helpers
(`testGrnetlabImplementation(project(":test-logic"))`: Mockito, coroutines-test, Turbine, its
`CoroutineTestRule`), as upstream's module tests have them; the test of hook H5 drives upstream's
`SettingsViewModel` with them.

## Update 2026-12-15: our core modules join the flavour too
`grnetlab.app` adds every module of ours to the flavour, not only adapters and screens. The wiring
point (`app/src/grnetlab/`) joins the platform's and the pilots' profiles, which are types of core
modules, and a pilot that is data only is a core module alone (ADR-0010): nothing else would put it
in the app. The alternative, an adapter that only carries a profile, would be an Android module
with nothing of Android in it.
