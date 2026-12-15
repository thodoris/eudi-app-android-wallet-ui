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
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppRulesTest {

    @Test
    fun `the upstream version comes from base_tag`() {
        val toml = """
            # comment
            base_tag = "Wallet/Demo_Version=2026.12.44-Demo_Build=44"
            base_commit_id = "x"
        """.trimIndent()
        assertEquals("2026.12.44", upstreamVersion(toml))
        assertEquals("2026.12.44-grnetlab", versionName(upstreamVersion(toml)))
    }

    @Test
    fun `a missing or other base_tag fails with the file's name`() {
        for (toml in listOf("", """base_tag = "v1.0"""", """# base_tag = "Wallet/Demo_Version=1.2-B"""")) {
            val e = assertFailsWith<IllegalArgumentException> { upstreamVersion(toml) }
            assertTrue(BASE_FILE in e.message.orEmpty(), e.message)
        }
    }

    @Test
    fun `warnings are errors in our flavour's Kotlin tasks only`() {
        for (task in listOf(
            "compileGrnetlabDebugKotlin",
            "compileGrnetlabReleaseKotlin",
            "compileGrnetlabDebugUnitTestKotlin",
            "compileGrnetlabDebugAndroidTestKotlin",
        )) {
            assertTrue(compilesOnlyOurAppCode(task), task)
        }
        for (task in listOf(
            "compileDemoDebugKotlin",
            "compileDevReleaseUnitTestKotlin",
            "compileGrnetlabDebugJavaWithJavac",
            "compileGrnetlabKotlin",
            "kspGrnetlabDebugKotlin",
            "compileGrnetlabdebugKotlin",
        )) {
            assertFalse(compilesOnlyOurAppCode(task), task)
        }
    }

    @Test
    fun `every module of ours joins the app, nothing else`() {
        assertTrue(joinsApp(":grnetlab-upstream-adapter"))
        assertTrue(joinsApp(":grnetlab-setup-feature"))
        assertTrue(joinsApp(":grnetlab-profile-core"))
        assertFalse(joinsApp(":grnetlab-build-logic"))
        assertFalse(joinsApp(":dashboard-feature"))
        assertFalse(joinsApp(":core-logic"))
        assertFalse(joinsApp(":app"))
    }

    @Test
    fun `the flavour falls back to upstream's demo in its one dimension`() {
        assertEquals(
            listOf("grnetlab", "contentType", "demo", "gr.grnet.eudiwallet.lab"),
            listOf(FLAVOR, FLAVOR_DIMENSION, UPSTREAM_FLAVOR, APP_ID),
        )
    }

    @Test
    fun `the flavour's unit tests get upstream's test helpers`() {
        assertEquals("testGrnetlabImplementation", FLAVOR_TEST_IMPLEMENTATION)
        assertEquals(":test-logic", UPSTREAM_TEST_HELPERS)
    }
}
