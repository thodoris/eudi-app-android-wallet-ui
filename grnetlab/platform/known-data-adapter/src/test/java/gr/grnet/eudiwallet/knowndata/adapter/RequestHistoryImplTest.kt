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

package gr.grnet.eudiwallet.knowndata.adapter

import eu.europa.ec.corelogic.controller.WalletCoreTransactionLogController
import eu.europa.ec.corelogic.model.ClaimPathSegment
import eu.europa.ec.corelogic.model.ClaimRefDomain
import eu.europa.ec.corelogic.model.CredentialClaimsDomain
import eu.europa.ec.corelogic.model.CredentialRefDomain
import eu.europa.ec.corelogic.model.InteractingPartyDomain
import eu.europa.ec.corelogic.model.LocalizedTextDomain
import eu.europa.ec.corelogic.model.PresentationTransactionDataDomain
import eu.europa.ec.corelogic.model.RecordedRegistrationCheckDomain
import eu.europa.ec.corelogic.model.TransactionLogDomain
import eu.europa.ec.corelogic.model.TransactionResultDomain
import gr.grnet.eudiwallet.knowndata.DataRequest
import gr.grnet.eudiwallet.knowndata.Identity
import gr.grnet.eudiwallet.knowndata.Outcome
import gr.grnet.eudiwallet.knowndata.Party
import gr.grnet.eudiwallet.knowndata.SharedClaim
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.time.LocalDateTime

/** What a request has beyond a sharing; the rest is in [SharingHistoryImplTest]. */
class RequestHistoryImplTest {
    private val presentation = TransactionLogDomain.Presentation(
        id = "one",
        time = LocalDateTime.of(2026, 12, 24, 10, 15),
        result = TransactionResultDomain.Completed,
        party = InteractingPartyDomain(
            name = LocalizedTextDomain(languageTag = "en", text = "Shop"),
            identifier = null,
            contacts = emptyList(),
        ),
        partyType = null,
        intermediary = null,
        registration = null,
        claimsRequested = listOf(pid("given_name", "sex")),
        claimsPresented = listOf(pid("given_name")),
        transactionData = emptyList(),
        registrationCheck = RecordedRegistrationCheckDomain.NotEvaluated,
    )

    private fun pid(vararg names: String) = CredentialClaimsDomain(
        credential = CredentialRefDomain("pid"),
        claims = names.map { ClaimRefDomain(listOf(ClaimPathSegment.Key(it))) },
    )

    private suspend fun read(vararg entries: TransactionLogDomain): List<DataRequest> {
        val log = mock<WalletCoreTransactionLogController>()
        whenever(log.getTransactionLogs()).thenReturn(entries.toList())
        return RequestHistoryImpl(log).read()
    }

    @Test
    fun `a request has what was offered and what was sent`() = runTest {
        assertEquals(
            listOf(
                DataRequest(
                    id = "one",
                    time = presentation.time,
                    party = Party(name = "Shop", registeredId = null, identity = Identity.CERTIFICATE),
                    purpose = null,
                    offered = setOf(SharedClaim("pid", listOf("given_name")), SharedClaim("pid", listOf("sex"))),
                    sent = setOf(SharedClaim("pid", listOf("given_name"))),
                    isCompleted = true,
                    asksApproval = false,
                ),
            ),
            read(presentation),
        )
    }

    @Test
    fun `a request the user refused is read, and other entries are not`() = runTest {
        val refused = presentation.copy(
            result = TransactionResultDomain.NotCompleted(reason = "stopped"),
            claimsPresented = emptyList(),
        )
        val deletion = TransactionLogDomain.CredentialDeletion(
            id = "two",
            time = presentation.time,
            result = TransactionResultDomain.Completed,
            credential = CredentialRefDomain("pid"),
            issuer = InteractingPartyDomain(name = null, identifier = null, contacts = emptyList()),
        )

        assertEquals(listOf(Outcome.NOTHING_SENT), read(refused, deletion).map { it.outcome })
    }

    @Test
    fun `a request with transaction data asks for an approval`() = runTest {
        val approval = presentation.copy(transactionData = listOf(PresentationTransactionDataDomain.Unavailable))

        assertEquals(true, read(approval).single().asksApproval)
    }
}
