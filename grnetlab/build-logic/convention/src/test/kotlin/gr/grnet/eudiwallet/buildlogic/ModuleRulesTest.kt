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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModuleRulesTest {

    private fun ours(name: String, folder: String) =
        Module.of(":grnetlab-$name", "grnetlab/$folder/$name") as Module.Ours

    private val profileCore = ours("profile-core", "platform")
    private val upstreamAdapter = ours("upstream-adapter", "platform")
    private val setupFeature = ours("setup-feature", "platform")
    private val webuildFeature = ours("webuild-feature", "pilots/webuild")
    private val probeFeature = ours("probe-feature", "lab/probe")
    private val derivedFeature = ours("pdf-feature", "derived/pdf")
    private val webuildCore = ours("webuild-core", "pilots/webuild")
    private val webuildAdapter = ours("webuild-adapter", "pilots/webuild")
    private val aptitudeCore = ours("aptitude-core", "pilots/aptitude")
    private val probeCore = ours("probe-core", "lab/probe")

    private fun upstream(path: String) = Module.Other(path)

    @Test
    fun `a folder gives the module's kind, area and unit`() {
        assertEquals(Module.Ours(":grnetlab-profile-core", ModuleKind.CORE, Area.PLATFORM, null), profileCore)
        assertEquals(
            Module.Ours(":grnetlab-webuild-adapter", ModuleKind.ADAPTER, Area.PILOTS, "webuild"),
            webuildAdapter,
        )
        assertEquals("pilots/webuild", webuildAdapter.where)
        assertEquals("platform", profileCore.where)
        assertEquals(Module.Other(":core-logic"), Module.of(":core-logic", "core-logic"))
        assertEquals(Module.Other(":app"), Module.of(":app", "app"))
    }

    @Test
    fun `a folder under grnetlab laid out otherwise is not a module`() {
        assertNull(Module.of(":grnetlab-x-core", "grnetlab/platform/unit/x-core"), "platform has no units")
        assertNull(Module.of(":grnetlab-x-core", "grnetlab/pilots/x-core"), "a pilot module sits in a unit")
        assertNull(Module.of(":grnetlab-x-tools", "grnetlab/platform/x-tools"), "no kind")
        assertNull(Module.of(":grnetlab-x-core", "grnetlab/tools/x-core"), "no area")
        assertNull(Module.of(":other-core", "grnetlab/platform/x-core"), "the path does not match")
    }

    @Test
    fun `core depends only on core`() {
        assertNull(dependencyViolation(webuildCore, profileCore))
        assertNotNull(dependencyViolation(profileCore, upstreamAdapter))
        assertNotNull(dependencyViolation(profileCore, setupFeature))
        assertNotNull(dependencyViolation(profileCore, upstream(":core-logic")))
        assertNotNull(dependencyViolation(profileCore, upstream(":test-logic")))
    }

    @Test
    fun `adapters use core, adapters and upstream's logic, never upstream's screens`() {
        assertNull(dependencyViolation(upstreamAdapter, profileCore))
        assertNull(dependencyViolation(webuildAdapter, upstreamAdapter))
        assertNull(dependencyViolation(upstreamAdapter, upstream(":core-logic")))
        assertNull(dependencyViolation(upstreamAdapter, upstream(":test-logic")))
        assertNull(dependencyViolation(upstreamAdapter, upstream(":common-feature")), "added by upstream's recipe")
        assertNotNull(dependencyViolation(upstreamAdapter, setupFeature))
        assertNotNull(dependencyViolation(upstreamAdapter, upstream(":dashboard-feature")))
        assertNotNull(dependencyViolation(upstreamAdapter, upstream(":test-feature")))
        assertNotNull(dependencyViolation(upstreamAdapter, upstream(":app")))
    }

    @Test
    fun `screens use adapters, core and upstream's logic and common screens`() {
        assertNull(dependencyViolation(setupFeature, upstreamAdapter))
        assertNull(dependencyViolation(setupFeature, profileCore))
        assertNull(dependencyViolation(setupFeature, upstream(":ui-logic")))
        assertNull(dependencyViolation(setupFeature, upstream(":common-feature")))
        assertNull(dependencyViolation(setupFeature, upstream(":test-feature")))
        assertNotNull(dependencyViolation(setupFeature, ours("other-feature", "platform")))
        assertNotNull(dependencyViolation(setupFeature, upstream(":issuance-feature")))
    }

    @Test
    fun `platform screens may also use upstream's Settings and start modules, other screens may not`() {
        assertNull(dependencyViolation(setupFeature, upstream(":dashboard-feature")))
        assertNull(dependencyViolation(setupFeature, upstream(":startup-feature")))
        for (screen in listOf(webuildFeature, probeFeature, derivedFeature)) {
            for (path in listOf(":dashboard-feature", ":startup-feature")) {
                val problem = assertNotNull(dependencyViolation(screen, upstream(path)), "${screen.path} -> $path")
                assertTrue("in ${screen.where} " in problem && "not $path (A3)" in problem, problem)
            }
        }
        assertNotNull(dependencyViolation(upstreamAdapter, upstream(":startup-feature")))
        assertNotNull(dependencyViolation(webuildAdapter, upstream(":dashboard-feature")))
        assertNotNull(dependencyViolation(profileCore, upstream(":startup-feature")))
        assertNotNull(dependencyViolation(setupFeature, upstream(":issuance-feature")))
        assertEquals(
            "a feature module in pilots/webuild may use upstream's *-logic modules and :common-feature and " +
                ":test-feature, not :startup-feature (A3)",
            dependencyViolation(webuildFeature, upstream(":startup-feature")),
        )
        assertEquals(
            "a feature module in platform may use upstream's *-logic modules and :common-feature and " +
                ":test-feature and :dashboard-feature and :startup-feature, not :issuance-feature (A3)",
            dependencyViolation(setupFeature, upstream(":issuance-feature")),
        )
    }

    @Test
    fun `pilots, derived and lab use platform and their own unit, and nothing uses them`() {
        assertNull(dependencyViolation(webuildAdapter, webuildCore))
        assertNull(dependencyViolation(probeCore, profileCore))
        assertNotNull(dependencyViolation(profileCore, webuildCore))
        assertNotNull(dependencyViolation(upstreamAdapter, webuildAdapter))
        assertNotNull(dependencyViolation(webuildCore, aptitudeCore))
        assertNotNull(dependencyViolation(probeCore, webuildCore))
        assertNotNull(dependencyViolation(webuildCore, probeCore))
    }

    @Test
    fun `a module may name itself`() {
        assertNull(dependencyViolation(profileCore, profileCore))
    }

    @Test
    fun `core main code uses only Kotlin and kotlinx libraries`() {
        assertNull(libraryViolation(profileCore, "org.jetbrains.kotlin"))
        assertNull(libraryViolation(profileCore, "org.jetbrains.kotlinx"))
        assertNotNull(libraryViolation(profileCore, "eu.europa.ec.eudi"))
        assertNotNull(libraryViolation(profileCore, "androidx.core"))
        assertNotNull(libraryViolation(profileCore, null))
        assertNull(libraryViolation(upstreamAdapter, "eu.europa.ec.eudi"), "adapters may use wallet-core")
    }

    @Test
    fun `core modules drop upstream's coroutines opt-ins and keep the rest`() {
        val upstream = listOf(
            "-opt-in=kotlin.RequiresOptIn",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=kotlinx.coroutines.FlowPreview",
        )
        assertEquals(listOf("-opt-in=kotlin.RequiresOptIn"), coreCompilerArgs(upstream))
    }

    @Test
    fun `each kind names its plugin and upstream's recipe`() {
        assertEquals("project.jvm.library", ModuleKind.CORE.upstreamRecipe)
        assertEquals("project.android.library", ModuleKind.ADAPTER.upstreamRecipe)
        assertEquals("project.android.feature", ModuleKind.FEATURE.upstreamRecipe)
        assertEquals(
            listOf("grnetlab.core", "grnetlab.adapter", "grnetlab.feature"),
            ModuleKind.entries.map { it.pluginId },
        )
    }
}
