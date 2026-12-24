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

import gr.grnet.eudiwallet.profile.ProfileId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DemoTest {
    private val text = LocalText("text", "κείμενο")
    private val card = DemoDocument(type = "card", details = setOf("name", "age"), name = text, howToAdd = text)
    private val pass = DemoDocument(type = "pass", details = setOf("name"), name = text, howToAdd = text)
    private val demo = Demo(
        id = "show-a-card",
        title = text,
        shows = text,
        profile = ProfileId("one"),
        documents = listOf(card, pass),
        steps = listOf(DemoStep(text)),
    )

    @Test
    fun `a text is Greek for Greek and English for any other language`() {
        assertEquals(listOf("κείμενο", "text", "text"), listOf("el", "en", "fr").map(text::inLanguage))
    }

    @Test
    fun `a text without one of its languages is refused`() {
        assertFailsWith<IllegalArgumentException> { LocalText("text", " ") }
        assertFailsWith<IllegalArgumentException> { LocalText("", "κείμενο") }
    }

    @Test
    fun `an id that would not fit in a route is refused, and so is a demo without steps`() {
        listOf("", "Two words", "two words", "a/b", "a?b", "-a").forEach { id ->
            assertFailsWith<IllegalArgumentException>("[$id]") { demo.copy(id = id) }
        }
        assertFailsWith<IllegalArgumentException> { demo.copy(steps = emptyList()) }
    }

    @Test
    fun `a page that is not https is refused`() {
        assertFailsWith<IllegalArgumentException> { DemoAction.OpenPage("http://example.org") }
        assertEquals("https://example.org", DemoAction.OpenPage("https://example.org").address)
    }

    @Test
    fun `the catalogue finds a demo by its id and refuses the same id twice`() {
        val other = demo.copy(id = "other")
        assertEquals(other, DemoCatalog(listOf(demo, other)).find("other"))
        assertNull(DemoCatalog(listOf(demo)).find("other"))
        assertFailsWith<IllegalArgumentException> { DemoCatalog(listOf(demo, demo)) }
    }

    @Test
    fun `in its profile a demo has the documents the wallet can show`() {
        assertEquals(
            Readiness(
                isProfileOpen = true,
                documents = mapOf(card to DocumentState.READY, pass to DocumentState.MISSING),
            ),
            demo.readiness(now("one", WalletDocument("card", setOf("name", "age", "town")))),
        )
    }

    @Test
    fun `in another profile its documents are unknown, even if that one has them`() {
        assertEquals(
            Readiness(
                isProfileOpen = false,
                documents = mapOf(card to DocumentState.UNKNOWN, pass to DocumentState.UNKNOWN),
            ),
            demo.readiness(now("two", WalletDocument("card", setOf("name", "age")))),
        )
    }

    /** The request would fail before the audience, so it must not be ticked. */
    @Test
    fun `a document that lacks a detail does not serve, another of its type that has it does`() {
        val without = WalletDocument("card", setOf("name"))
        val with = WalletDocument("card", setOf("name", "age"))

        assertEquals(DocumentState.MISSING, demo.readiness(now("one", without)).documents[card])
        assertEquals(DocumentState.READY, demo.readiness(now("one", without, with)).documents[card])
    }

    @Test
    fun `details spread over two documents do not make one that serves`() {
        val now = now("one", WalletDocument("card", setOf("name")), WalletDocument("card", setOf("age")))

        assertEquals(DocumentState.MISSING, demo.readiness(now).documents[card])
    }

    private fun now(profile: String, vararg documents: WalletDocument) =
        WalletNow(profile = ProfileId(profile), documents = documents.toList())
}
