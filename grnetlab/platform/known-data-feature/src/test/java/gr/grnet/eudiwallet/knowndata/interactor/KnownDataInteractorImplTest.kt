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
import gr.grnet.eudiwallet.knowndata.Identity
import gr.grnet.eudiwallet.knowndata.Party
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.SharedClaim
import gr.grnet.eudiwallet.knowndata.Sharing
import gr.grnet.eudiwallet.knowndata.adapter.SharingHistory
import gr.grnet.eudiwallet.knowndata.model.KnownClaimUi
import gr.grnet.eudiwallet.knowndata.model.KnownDocumentUi
import gr.grnet.eudiwallet.knowndata.model.KnownPartyRowUi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.LocalDateTime
import java.util.Locale

/** With our real texts, so that each name and each plural is seen as the screens show it. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class KnownDataInteractorImplTest {
    private val resources = object : ResourceProvider by ResourceProviderImpl(context()) {
        override fun getLocale(): Locale = Locale.UK
    }
    private val logController = mock<LogController>()

    private class FakeHistory(private val read: () -> List<Sharing>) : SharingHistory {
        override suspend fun read(): List<Sharing> = read.invoke()
    }

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun interactor(vararg sharings: Sharing) = interactor { sharings.toList() }

    private fun interactor(read: () -> List<Sharing>) =
        KnownDataInteractorImpl(FakeHistory(read), resources, logController)

    private fun sharing(
        day: Int,
        name: String? = "Shop",
        identity: Identity = Identity.CERTIFICATE,
        purpose: String? = null,
        document: String = PID,
        claims: List<String> = listOf("given_name"),
    ) = Sharing(
        id = "sharing-$day",
        time = LocalDateTime.of(2026, 12, day, 10, 15),
        party = Party(name = name, registeredId = null, identity = identity),
        purpose = purpose,
        claims = claims.map { SharedClaim(document, it.split('.')) }.toSet(),
    )

    private suspend fun KnownDataInteractor.party(vararg ids: String) =
        (getParty(ids.toSet()) as KnownPartyPartialState.Success).party

    @Test
    fun `the list says how many times each party received data, and when last`() = runTest {
        val result = interactor(
            sharing(9),
            sharing(10, identity = Identity.UNVERIFIED),
            sharing(11, name = null, identity = Identity.UNVERIFIED),
            sharing(12),
        ).getParties()

        assertEquals(
            KnownPartiesPartialState.Success(
                listOf(
                    KnownPartyRowUi("sharing-12", "Shop", "Shared 2 times, last on 12 Dec 2026", warning = null),
                    KnownPartyRowUi(
                        "sharing-11", "Unknown organisation", "Shared once, on 11 Dec 2026", warning = null,
                    ),
                    KnownPartyRowUi(
                        "sharing-10", "Shop", "Shared once, on 10 Dec 2026", warning = "Name not verified",
                    ),
                ),
            ),
            result,
        )
    }

    @Test
    fun `a party is found by any of its sharings, with its purposes and sharings`() = runTest {
        val interactor = interactor(
            sharing(10, purpose = "Age check"),
            sharing(11, name = "Bank"),
            sharing(12, purpose = "Delivery"),
        )

        val party = interactor.party("deleted", "sharing-10")

        assertEquals("Shop", party.name)
        assertEquals(listOf("Delivery", "Age check"), party.purposes)
        assertEquals(listOf("sharing-12", "sharing-10"), party.sharings.map { it.id })
        assertTrue(party.sharings.first().time, party.sharings.first().time.contains("10:15"))
    }

    @Test
    fun `a party's screen says what the wallet could tell about who it was`() = runTest {
        val interactor = interactor(
            sharing(9, name = "Registered", identity = Identity.REGISTERED),
            sharing(10),
            sharing(11, name = null, identity = Identity.UNVERIFIED),
            sharing(12, identity = Identity.UNVERIFIED),
        )
        val shown = listOf("sharing-9", "sharing-10", "sharing-11", "sharing-12").map { interactor.party(it) }

        assertEquals(
            listOf(
                null,
                context().getString(R.string.grnetlab_known_data_identity_certificate),
                context().getString(R.string.grnetlab_known_data_identity_unknown),
                context().getString(R.string.grnetlab_known_data_identity_unverified),
            ),
            shown.map { it.identity },
        )
        assertEquals(listOf(false, false, true, true), shown.map { it.isDoubtful })
    }

    @Test
    fun `a party whose sharings were all deleted is gone`() = runTest {
        assertEquals(KnownPartyPartialState.Gone, interactor(sharing(10)).getParty(setOf("sharing-9")))
    }

    /** The PID calls the date of birth birth_date as mdoc and birthdate as SD-JWT VC. */
    @Test
    fun `data with the same name is listed once, under each document`() = runTest {
        val party = interactor(
            sharing(10, claims = listOf("birth_date", "sex")),
            sharing(11, document = "org.iso.18013.5.1.mDL", claims = listOf("birth_date")),
            sharing(12, document = "urn:eudi:pid:1", claims = listOf("birthdate")),
            sharing(9, document = "org.example.card", claims = listOf("card.loyalty_level")),
        ).party("sharing-10")

        assertEquals(
            listOf(
                KnownDocumentUi(
                    "Digital ID (PID)",
                    listOf(KnownClaimUi("Date of birth", "12 Dec 2026"), KnownClaimUi("Sex", "10 Dec 2026")),
                ),
                KnownDocumentUi("Driving licence", listOf(KnownClaimUi("Date of birth", "11 Dec 2026"))),
                KnownDocumentUi("org.example.card", listOf(KnownClaimUi("card / loyalty level", "9 Dec 2026"))),
            ),
            party.documents,
        )
    }

    @Test
    fun `an age limit is named with its age, in both formats`() = runTest {
        val party = interactor(
            sharing(10, claims = listOf("age_over_18", "age_equal_or_over.21", "place_of_birth.country")),
        ).party("sharing-10")

        assertEquals(
            listOf("Whether you are 18 or older", "Whether you are 21 or older", "Country of birth"),
            party.documents.single().claims.map { it.name },
        )
    }

    @Test
    fun `a document shown without other data is listed as itself`() = runTest {
        val document = sharing(10).copy(claims = setOf(SharedClaim(PID, emptyList())))

        assertEquals(
            listOf(KnownDocumentUi("Digital ID (PID)", listOf(KnownClaimUi("The document itself", "10 Dec 2026")))),
            interactor(document).party("sharing-10").documents,
        )
    }

    @Test
    fun `whether it could recognise the user again is said in words`() = runTest {
        val interactor = interactor(sharing(10), sharing(11, name = "Bank", claims = listOf("portrait")))

        assertEquals(
            context().getString(R.string.grnetlab_known_data_recognition_possibly),
            interactor.party("sharing-10").recognition,
        )
        assertEquals(
            context().getString(R.string.grnetlab_known_data_recognition_yes),
            interactor.party("sharing-11").recognition,
        )
    }

    @Test
    fun `a history that cannot be read is an error with its cause, and is logged`() = runTest {
        val interactor = interactor { throw IOException("disk") }

        val list = interactor.getParties() as KnownPartiesPartialState.Failure
        val party = interactor.getParty(setOf("any")) as KnownPartyPartialState.Failure

        assertTrue(list.error, list.error.contains("IOException: disk"))
        assertEquals(list.error, party.error)
        val lines = argumentCaptor<() -> String>()
        verify(logController, times(2)).e(lines.capture())
        assertTrue(lines.firstValue().contains("java.io.IOException: disk"))
    }

    private companion object {
        const val PID = "eu.europa.ec.eudi.pid.1"
    }
}
