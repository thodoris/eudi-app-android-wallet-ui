/*
 * Copyright (c) 2026 GRNET
 *
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
 * Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
 * except in compliance with the Licence.
 *
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/software/page/eupl
 *
 * Unless required by applicable law or agreed to in writing, software distributed under
 * the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
 * ANY KIND, either express or implied. See the Licence for the specific language
 * governing permissions and limitations under the Licence.
 */

package gr.grnet.eudiwallet.buildlogic

// What the app's flavour grnetlab is made of (grnetlab/docs/ARCHITECTURE.md, "The build"), as
// plain values and functions so that they are tested without a Gradle build. AppPlugin applies
// them.

/** The flavour, in upstream's one flavour dimension, falling back to upstream's demo. */
const val FLAVOR = "grnetlab"
const val FLAVOR_DIMENSION = "contentType"
const val UPSTREAM_FLAVOR = "demo"
const val APP_ID = "gr.grnet.eudiwallet.lab"

/**
 * Upstream's test helpers (Mockito, coroutines-test, Turbine, its CoroutineTestRule), which the
 * flavour's unit tests use as upstream's own tests do. Upstream's app module has no unit tests of
 * its own, so its recipe does not add them there.
 */
const val UPSTREAM_TEST_HELPERS = ":test-logic"

/** The configuration of the flavour's unit tests (app/src/testGrnetlab), as the Android plugin names it. */
val FLAVOR_TEST_IMPLEMENTATION: String = "test${FLAVOR.replaceFirstChar { it.uppercase() }}Implementation"

/** Upstream's recipe of the app module, applied before grnetlab.app. */
const val APP_RECIPE = "project.android.application"

/** Where base_tag is: the upstream release under our series, rewritten by each port (port.py). */
const val BASE_FILE = "grnetlab/upstream-base.toml"

private val BASE_TAG = Regex("""(?m)^base_tag = "Wallet/Demo_Version=([0-9.]+)-""")

/** The upstream version in [baseToml]: base_tag "Wallet/Demo_Version=2026.12.44-..." gives 2026.12.44. */
fun upstreamVersion(baseToml: String): String =
    requireNotNull(BASE_TAG.find(baseToml)?.groupValues?.get(1)) {
        "grnetlab: no base_tag = \"Wallet/Demo_Version=<version>-...\" in $BASE_FILE"
    }

/** The app's version name in our flavour. */
fun versionName(upstreamVersion: String): String = "$upstreamVersion-$FLAVOR"

private val OUR_APP_COMPILE = Regex("compile${FLAVOR.replaceFirstChar { it.uppercase() }}[A-Z][A-Za-z]*Kotlin")

/**
 * Does the app's Kotlin task [taskName] compile only our code, so that its warnings are errors
 * (S1)? Those of our flavour do (compileGrnetlabDebugKotlin, compileGrnetlabDebugUnitTestKotlin),
 * because upstream's app module has no Kotlin of its own; if a release adds some to app/src/main,
 * its warnings fail our flavour's build (the weekly drift job, which builds upstream's main, shows
 * it before a port).
 */
fun compilesOnlyOurAppCode(taskName: String): Boolean = OUR_APP_COMPILE.matches(taskName)

/**
 * Does the project at [path] join the app's flavour? Every module of ours does: the wiring point
 * in the app names types of our core modules, and a pilot may be a core module alone.
 */
fun joinsApp(path: String): Boolean =
    path.startsWith(":grnetlab-") && ModuleKind.entries.any { path.endsWith(it.suffix) }
