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

package gr.grnet.eudiwallet.trust

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class TrustSettingsTest {
    private val pid = AttestationType.SdJwtVc("urn:eudi:pid:1")
    private val student = AttestationType.SdJwtVc("student")

    private fun ruleFor(
        vararg types: AttestationType,
        categories: Set<AttestationCategory> = setOf(AttestationCategory.NON_QUALIFIED_EAA),
    ) = AttestationRule(types.toSet(), categories, UntrustedIssuer.STORE_AND_SHOW)

    private fun settingsWith(vararg rules: AttestationRule) = TrustSettings(
        issuerCas = AttestationCategory.entries.associateWith { emptyList() },
        accessCas = emptyList(),
        registrationCas = emptyList(),
        rules = rules.toList(),
        unlisted = UntrustedIssuer.STORE_AND_SHOW,
    )

    @Test
    fun `a type in two rules is refused by name`() {
        val error = assertFailsWith<IllegalArgumentException> {
            settingsWith(ruleFor(pid, categories = setOf(AttestationCategory.PID)), ruleFor(student, pid))
        }

        assertTrue("urn:eudi:pid:1" in error.message.orEmpty(), error.message)
    }

    @Test
    fun `a rule whose category has no list of CAs is refused by name, and an empty list is enough`() {
        val rule = ruleFor(student, categories = setOf(AttestationCategory.QEAA, AttestationCategory.PUB_EAA))
        val error = assertFailsWith<IllegalArgumentException> {
            settingsWith(rule).copy(issuerCas = mapOf(AttestationCategory.PUB_EAA to emptyList()))
        }

        assertTrue("[QEAA]" in error.message.orEmpty(), error.message)
        assertEquals(listOf(rule), settingsWith(rule).rules)
    }

    @Test
    fun `one name in the two formats is two types`() {
        val rules = listOf(ruleFor(AttestationType.SdJwtVc("a")), ruleFor(AttestationType.Mdoc("a")))

        assertEquals(rules, settingsWith(*rules.toTypedArray()).rules)
    }

    @Test
    fun `a rule without types or without categories is refused`() {
        assertFailsWith<IllegalArgumentException> { ruleFor() }
        assertFailsWith<IllegalArgumentException> { ruleFor(student, categories = emptySet()) }
    }

    @Test
    fun `a PID has no other category, other types may have several`() {
        assertFailsWith<IllegalArgumentException> {
            ruleFor(pid, categories = setOf(AttestationCategory.PID, AttestationCategory.QEAA))
        }
        val several = setOf(AttestationCategory.QEAA, AttestationCategory.NON_QUALIFIED_EAA)
        assertEquals(several, ruleFor(student, categories = several).categories)
    }
}
