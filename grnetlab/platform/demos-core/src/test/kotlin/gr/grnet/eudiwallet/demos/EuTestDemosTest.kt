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

package gr.grnet.eudiwallet.demos

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EuTestDemosTest {
    private val demos = DemoCatalog(EuTestDemos.ALL).demos

    private fun Demo.texts(): List<LocalText> =
        listOf(title, shows) + documents.flatMap { listOf(it.name, it.howToAdd) } +
            steps.flatMap { listOfNotNull(it.text, it.notice) }

    @Test
    fun `the four demos come in the order an audience follows`() {
        assertEquals(
            listOf("prove-who-you-are", "prove-your-age", "say-no", "what-they-know-about-me"),
            demos.map { it.id },
        )
    }

    /** Catches a text pasted into the wrong language. */
    @Test
    fun `each text is in its own language`() {
        demos.flatMap { it.texts() }.forEach { text ->
            assertTrue(text.greek.any { it in GREEK_LETTERS }, "no Greek in [${text.greek}]")
            assertTrue(text.english.none { it in GREEK_LETTERS }, "Greek in [${text.english}]")
        }
    }

    /** The page is in English only, so both languages quote the same labels. */
    @Test
    fun `the steps on the verifier's page name the same choices in both languages`() {
        demos.forEach { demo ->
            assertTrue(demo.steps.any { it.action is DemoAction.OpenPage }, "${demo.id} opens no page")
        }

        demos.flatMap { it.steps }.filter { it.action is DemoAction.OpenPage }.forEach { step ->
            assertEquals(quoted(step.text.english), quoted(step.text.greek))
            assertTrue(step.text.greek.contains(EuTestDemos.VERIFIER), step.text.greek)
        }
    }

    /** On a phone the page's window for choosing the details did not show its button (seen 2026-12-24). */
    @Test
    fun `each step on the verifier's page says to open it on a computer`() {
        demos.flatMap { it.steps }.filter { it.action is DemoAction.OpenPage }.forEach { step ->
            assertTrue("on a computer" in step.text.english, step.text.english)
            assertTrue("σε υπολογιστή" in step.text.greek, step.text.greek)
        }
    }

    /** The issuer's form does not ask for it, so the wallet must check that the licence has it. */
    @Test
    fun `the proof of age needs a licence that has the one detail it asks for`() {
        val demo = EuTestDemos.PROVE_YOUR_AGE

        assertEquals(
            listOf("org.iso.18013.5.1.mDL" to setOf("age_over_18")),
            demo.documents.map { it.type to it.details },
        )
        assertEquals(
            listOf(
                "Mobile Driving Licence (MDL)",
                "Specific attributes",
                "mso_mdoc",
                "Next",
                "Select Attributes",
                "Age over 18",
                "Select",
                "Next",
                "Submit",
            ),
            quoted(demo.steps.first().text.english),
        )
    }

    private fun quoted(text: String): List<String> = QUOTED.findAll(text).map { it.value.drop(1).dropLast(1) }.toList()

    private companion object {
        val GREEK_LETTERS = 'Ͱ'..'Ͽ'
        val QUOTED = Regex("“[^”]+”|«[^»]+»")
    }
}
