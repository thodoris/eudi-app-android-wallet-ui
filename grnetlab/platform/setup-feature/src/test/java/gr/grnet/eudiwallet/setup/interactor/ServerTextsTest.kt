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

package gr.grnet.eudiwallet.setup.interactor

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import eu.europa.ec.resourceslogic.provider.ResourceProviderImpl
import gr.grnet.eudiwallet.servercheck.Misfit
import gr.grnet.eudiwallet.servercheck.ServerAnswer
import gr.grnet.eudiwallet.servercheck.Verdict
import gr.grnet.eudiwallet.setup.ui.profiles.model.ServerMark
import gr.grnet.eudiwallet.setup.ui.profiles.model.ServerUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The answers in words, in both languages. */
@RunWith(RobolectricTestRunner::class)
class ServerTextsTest {
    private fun shown(verdict: Verdict): ServerUi = ServerAnswer("https://one.test/a", verdict)
        .toUi(ResourceProviderImpl(ApplicationProvider.getApplicationContext<Context>()))

    @Test
    @Config(qualifiers = "en")
    fun `a misfit says why, and what stops`() {
        assertEquals(
            ServerUi(
                name = "one.test/a",
                mark = ServerMark.BAD,
                answer = "Does not fit this profile: it sends documents without encryption, which this profile " +
                    "does not accept. Adding a document will stop.",
            ),
            shown(Verdict.DoesNotFit(Misfit.PLAIN_ANSWERS)),
        )
        assertTrue(shown(Verdict.DoesNotFit(Misfit.REGISTRATION)).answer.endsWith("it depends on the document."))
    }

    @Test
    @Config(qualifiers = "en")
    fun `what could not be told has the library's words, after the likely reason if there is one`() {
        assertEquals("The check could not finish: 404 Not Found", shown(Verdict.CouldNotTell("404 Not Found")).answer)
        assertEquals(
            "The check could not finish: its signed data could not be confirmed with those this profile trusts " +
                "(not trusted)",
            shown(Verdict.CouldNotTell("not trusted", Misfit.TRUST)).answer,
        )
    }

    @Test
    @Config(qualifiers = "en")
    fun `the wallet provider is named, as its answer is not an issuer's`() {
        val provider = ServerAnswer("https://two.test", Verdict.Answers, isWalletProvider = true)
            .toUi(ResourceProviderImpl(ApplicationProvider.getApplicationContext<Context>()))

        assertEquals(ServerUi("Wallet provider: two.test", ServerMark.GOOD, "Answers"), provider)
    }

    @Test
    @Config(qualifiers = "el")
    fun `every answer has a Greek text`() {
        val verdicts = listOf(Verdict.Asking, Verdict.Fits, Verdict.Answers, Verdict.NoAnswer) +
            Misfit.entries.map { Verdict.DoesNotFit(it) } +
            Misfit.entries.map { Verdict.CouldNotTell("", it) }

        verdicts.forEach { verdict ->
            val answer = shown(verdict).answer
            assertTrue("$verdict: $answer", answer.first() in 'Ά'..'ώ')
        }
        assertEquals("Απαντά και ταιριάζει με αυτό το προφίλ", shown(Verdict.Fits).answer)
    }
}
