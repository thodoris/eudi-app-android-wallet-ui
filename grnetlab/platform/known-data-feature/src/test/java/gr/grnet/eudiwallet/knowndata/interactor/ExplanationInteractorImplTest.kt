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

package gr.grnet.eudiwallet.knowndata.interactor

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.resourceslogic.provider.ResourceProviderImpl
import gr.grnet.eudiwallet.knowndata.DataRequest
import gr.grnet.eudiwallet.knowndata.Identity
import gr.grnet.eudiwallet.knowndata.Party
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.SharedClaim
import gr.grnet.eudiwallet.knowndata.adapter.RequestHistory
import gr.grnet.eudiwallet.knowndata.model.ExplanationSectionUi
import gr.grnet.eudiwallet.knowndata.model.ExplanationUi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.LocalDateTime
import java.util.Locale

/** With our real texts, so that each sentence is seen where the screens show it. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class ExplanationInteractorImplTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val resources = object : ResourceProvider by ResourceProviderImpl(context) {
        override fun getLocale(): Locale = Locale.UK
    }
    private val logController = mock<LogController>()

    private class FakeHistory(private val requests: () -> List<DataRequest>) : RequestHistory {
        override suspend fun read(): List<DataRequest> = requests()
    }

    private fun interactor(vararg requests: DataRequest) = interactor { requests.toList() }

    private fun interactor(read: () -> List<DataRequest>) =
        ExplanationInteractorImpl(FakeHistory(read), resources, logController)

    private fun request(
        day: Int = 12,
        name: String? = "Shop",
        identity: Identity = Identity.CERTIFICATE,
        offered: Set<SharedClaim> = pid("given_name", "sex"),
        sent: Set<SharedClaim> = pid("given_name"),
        isCompleted: Boolean = true,
    ) = DataRequest(
        id = "request-$day",
        time = LocalDateTime.of(2026, 12, day, 10, 15),
        party = Party(name = name, registeredId = null, identity = identity),
        purpose = null,
        offered = offered,
        sent = sent,
        isCompleted = isCompleted,
        asksApproval = false,
    )

    private fun pid(vararg names: String) = names.map { SharedClaim("eu.europa.ec.eudi.pid.1", listOf(it)) }.toSet()

    private suspend fun explain(request: DataRequest): ExplanationUi =
        (interactor(request).explain(request.id) as ExplanationPartialState.Success).explanation

    private fun text(id: Int) = context.getString(id)

    private fun ExplanationUi.section(title: Int): ExplanationSectionUi? = sections.find { it.title == text(title) }

    private fun ExplanationUi.itemsByTitle(): Map<String, List<String>> =
        sections.filter { it.items.isNotEmpty() }.associate { it.title to it.items }

    @Test
    fun `without an id the newest request is explained`() = runTest {
        val interactor = interactor(request(day = 10), request(day = 12), request(day = 11))

        val newest = interactor.explain(null) as ExplanationPartialState.Success
        val named = interactor.explain("request-10") as ExplanationPartialState.Success

        assertEquals("request-12", newest.explanation.requestId)
        assertEquals("request-10", named.explanation.requestId)
        assertEquals(ExplanationPartialState.NotFound, interactor.explain("deleted"))
        assertEquals(ExplanationPartialState.NotFound, interactor().explain(null))
    }

    @Test
    fun `data sent is explained from who asked to what the party can do now`() = runTest {
        val explanation = explain(request())

        assertEquals("Shop", explanation.name)
        assertTrue(explanation.outcome, explanation.outcome.endsWith("and you sent what is listed below."))
        assertTrue(explanation.outcome, explanation.outcome.contains("12 Dec 2026"))
        assertEquals(
            listOf(
                R.string.grnetlab_explain_who,
                R.string.grnetlab_explain_sent,
                R.string.grnetlab_explain_not_sent,
                R.string.grnetlab_known_data_recognition,
                R.string.grnetlab_explain_can,
                R.string.grnetlab_explain_cannot,
            ).map(::text),
            explanation.sections.map { it.title },
        )
        assertEquals(
            listOf("Digital ID (PID): Given name"),
            explanation.section(R.string.grnetlab_explain_sent)?.items,
        )
        assertEquals(
            ExplanationSectionUi(
                title = text(R.string.grnetlab_explain_not_sent),
                items = listOf("Digital ID (PID): Sex"),
                text = text(R.string.grnetlab_explain_not_sent_rest),
            ),
            explanation.section(R.string.grnetlab_explain_not_sent),
        )
    }

    /** Refused, or stopped: the party has nothing, so nothing is said of what it can do with it. */
    @Test
    fun `a request that sent nothing says so, with what was asked for`() = runTest {
        val explanation = explain(request(sent = emptySet(), isCompleted = false))

        assertTrue(explanation.outcome, explanation.outcome.contains("The history shows nothing sent."))
        assertEquals(
            listOf(
                R.string.grnetlab_explain_who,
                R.string.grnetlab_explain_asked,
                R.string.grnetlab_explain_cannot,
            ).map(::text),
            explanation.sections.map { it.title },
        )
        val asked = explanation.section(R.string.grnetlab_explain_asked)
        assertEquals(listOf("Digital ID (PID): Given name, Sex"), asked?.items)
        assertEquals(text(R.string.grnetlab_explain_asked_text), asked?.text)
    }

    @Test
    fun `a request without any data in the history says so`() = runTest {
        val explanation = explain(request(offered = emptySet(), sent = emptySet(), isCompleted = false))

        assertEquals(
            ExplanationSectionUi(
                title = text(R.string.grnetlab_explain_asked),
                text = text(R.string.grnetlab_explain_asked_unknown),
            ),
            explanation.section(R.string.grnetlab_explain_asked),
        )
    }

    @Test
    fun `after an answer that was not completed, nothing is said as certain`() = runTest {
        val explanation = explain(request(isCompleted = false))
        val withPhoto = explain(request(sent = pid("portrait"), isCompleted = false))

        assertTrue(explanation.outcome, explanation.outcome.endsWith("may have received the data."))
        assertNull(explanation.section(R.string.grnetlab_explain_sent))
        assertEquals(
            listOf("Digital ID (PID): Given name"),
            explanation.section(R.string.grnetlab_explain_possibly_received)?.items,
        )
        assertEquals(
            listOf(
                text(R.string.grnetlab_explain_recognition_possibly_if),
                text(R.string.grnetlab_explain_recognition_yes_if),
            ),
            listOf(explanation, withPhoto).map { it.section(R.string.grnetlab_known_data_recognition)?.text },
        )
        assertEquals(
            text(R.string.grnetlab_explain_can_text_if),
            explanation.section(R.string.grnetlab_explain_can)?.text,
        )
    }

    @Test
    fun `an answer the history does not know is not judged`() = runTest {
        val explanation = explain(request(sent = emptySet()))

        assertTrue(explanation.outcome, explanation.outcome.endsWith("does not say what was in it."))
        assertNull(explanation.section(R.string.grnetlab_explain_sent))
        assertNull(explanation.section(R.string.grnetlab_explain_not_sent))
    }

    /** The PID calls the date of birth birth_date as mdoc and birthdate as SD-JWT VC. */
    @Test
    fun `data sent under its other name is not listed as not sent`() = runTest {
        val sent = setOf(SharedClaim("urn:eudi:pid:1", listOf("birthdate")))

        assertNull(
            explain(request(offered = pid("birth_date"), sent = sent)).section(R.string.grnetlab_explain_not_sent),
        )
    }

    @Test
    fun `who asked is said with a warning only when the wallet could not verify it`() = runTest {
        val sections = listOf(
            request(identity = Identity.REGISTERED),
            request(),
            request(identity = Identity.UNVERIFIED),
            request(identity = Identity.UNVERIFIED, name = null),
        ).map { explain(it).section(R.string.grnetlab_explain_who) }

        assertEquals(
            listOf(
                R.string.grnetlab_explain_who_registered,
                R.string.grnetlab_known_data_identity_certificate,
                R.string.grnetlab_known_data_identity_unverified,
                R.string.grnetlab_explain_who_unknown,
            ).map(::text),
            sections.map { it?.text },
        )
        assertEquals(listOf(false, false, true, true), sections.map { it?.isWarning })
    }

    @Test
    fun `a purpose and something to approve have their own sections`() = runTest {
        val explanation = explain(request().copy(purpose = "Age check", asksApproval = true))
        val refused = explain(request(sent = emptySet(), isCompleted = false).copy(asksApproval = true))

        assertEquals(listOf("Age check"), explanation.section(R.string.grnetlab_known_data_purposes)?.items)
        assertEquals(
            listOf(R.string.grnetlab_explain_approval_text_sent, R.string.grnetlab_explain_approval_text).map(::text),
            listOf(explanation, refused).map { it.section(R.string.grnetlab_explain_approval)?.text },
        )
    }

    @Test
    @Config(qualifiers = "el")
    fun `in Greek a sharing and a refusal are explained in Greek`() = runTest {
        val sent = explain(request())
        val refused = explain(request(sent = emptySet(), isCompleted = false))

        assertTrue(sent.outcome, sent.outcome.endsWith("και της στείλατε όσα φαίνονται παρακάτω."))
        assertEquals(
            mapOf(
                "Τι στάλθηκε" to listOf("Ψηφιακή ταυτότητα (PID): Όνομα"),
                "Τι δεν στάλθηκε" to listOf("Ψηφιακή ταυτότητα (PID): Φύλο"),
            ),
            sent.itemsByTitle(),
        )
        assertTrue(refused.outcome, refused.outcome.contains("Το ιστορικό δεν δείχνει να στάλθηκε κάτι."))
        assertEquals(mapOf("Τι ζήτησε" to listOf("Ψηφιακή ταυτότητα (PID): Όνομα, Φύλο")), refused.itemsByTitle())
    }

    @Test
    fun `the list has the newest first, each with what became of it`() = runTest {
        val rows = interactor(
            request(day = 9),
            request(day = 10, isCompleted = false),
            request(day = 11, sent = emptySet(), isCompleted = false, identity = Identity.UNVERIFIED),
            request(day = 12, name = null, sent = emptySet(), identity = Identity.UNVERIFIED),
        ).getRequests() as RequestsPartialState.Success

        assertEquals(
            listOf("Unknown organisation" to null, "Shop" to "Name not verified", "Shop" to null, "Shop" to null),
            rows.requests.map { it.name to it.warning },
        )
        assertEquals(
            listOf("answered", "the history shows nothing sent", "data may have been sent", "data sent"),
            rows.requests.map { it.summary.substringAfterLast(": ") },
        )
        assertEquals(
            listOf("request-12", "request-11", "request-10", "request-9"),
            rows.requests.map { it.requestId },
        )
    }

    @Test
    fun `a history that cannot be read is an error with its cause, and is logged`() = runTest {
        val interactor = interactor { throw IOException("disk") }

        val list = interactor.getRequests() as RequestsPartialState.Failure
        val explanation = interactor.explain(null) as ExplanationPartialState.Failure

        assertTrue(list.error, list.error.contains("IOException: disk"))
        assertEquals(list.error, explanation.error)
        verify(logController, times(2)).e(any<() -> String>())
    }
}
