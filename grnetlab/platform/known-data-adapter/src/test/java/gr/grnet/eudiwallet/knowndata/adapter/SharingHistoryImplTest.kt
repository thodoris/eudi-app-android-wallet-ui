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
import eu.europa.ec.corelogic.model.PresentationRegistrationDomain
import eu.europa.ec.corelogic.model.QualifiedIdentifierDomain
import eu.europa.ec.corelogic.model.RecordedRegistrationCheckDomain
import eu.europa.ec.corelogic.model.RegistrationFailureReasonDomain
import eu.europa.ec.corelogic.model.TransactionLogDomain
import eu.europa.ec.corelogic.model.TransactionResultDomain
import eu.europa.ec.eudi.iso18013.transfer.response.RequestProcessor
import eu.europa.ec.eudi.wallet.transactionLogging.producers.presentation.PresentationLogBuilder
import gr.grnet.eudiwallet.knowndata.Identity
import gr.grnet.eudiwallet.knowndata.Party
import gr.grnet.eudiwallet.knowndata.RegisteredId
import gr.grnet.eudiwallet.knowndata.SharedClaim
import gr.grnet.eudiwallet.knowndata.Sharing
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.time.LocalDateTime

class SharingHistoryImplTest {
    private val time = LocalDateTime.of(2026, 12, 12, 10, 15)

    private fun keys(vararg names: String) = ClaimRefDomain(names.map { ClaimPathSegment.Key(it) })

    private fun presentation(
        name: String? = "Shop",
        purpose: String? = "Age check",
        result: TransactionResultDomain = TransactionResultDomain.Completed,
        check: RecordedRegistrationCheckDomain = RecordedRegistrationCheckDomain.Verified,
        claims: List<ClaimRefDomain> = listOf(keys("given_name")),
    ) = TransactionLogDomain.Presentation(
        id = "one",
        time = time,
        result = result,
        party = InteractingPartyDomain(
            name = name?.let { LocalizedTextDomain(languageTag = "en", text = it) },
            identifier = QualifiedIdentifierDomain(schemeUri = "VAT", value = "123"),
            contacts = emptyList(),
        ),
        partyType = null,
        intermediary = null,
        registration = PresentationRegistrationDomain(
            registrarUrl = null,
            purpose = purpose,
            privacyPolicyUrls = emptyList(),
            dpa = null,
        ),
        claimsRequested = listOf(CredentialClaimsDomain(CredentialRefDomain("pid"), listOf(keys("sex")))),
        claimsPresented = listOf(CredentialClaimsDomain(CredentialRefDomain("pid"), claims)),
        transactionData = emptyList(),
        registrationCheck = check,
    )

    /** As recorded when nothing came from a registration certificate. */
    private fun unregistered(name: String, check: RecordedRegistrationCheckDomain) =
        presentation(name = name, check = check).let {
            it.copy(party = it.party.copy(identifier = null), registration = null)
        }

    private suspend fun read(vararg entries: TransactionLogDomain): List<Sharing> {
        val log = mock<WalletCoreTransactionLogController>()
        whenever(log.getTransactionLogs()).thenReturn(entries.toList())
        return SharingHistoryImpl(RequestHistoryImpl(log)).read()
    }

    @Test
    fun `a presentation is read with who received what, and why`() = runTest {
        assertEquals(
            listOf(
                Sharing(
                    id = "one",
                    time = time,
                    party = Party(
                        name = "Shop",
                        registeredId = RegisteredId("VAT", "123"),
                        identity = Identity.REGISTERED,
                    ),
                    purpose = "Age check",
                    claims = setOf(SharedClaim("pid", listOf("given_name"))),
                ),
            ),
            read(presentation()),
        )
    }

    /** wallet-core records a certificate that failed its checks, so its name may be another's. */
    @Test
    fun `details of a registration that was not verified make the name doubtful`() = runTest {
        listOf(
            RecordedRegistrationCheckDomain.NotVerified(reason = null),
            RecordedRegistrationCheckDomain.NotEvaluated,
            RecordedRegistrationCheckDomain.Unknown,
        ).forEach { check ->
            assertEquals("$check", Identity.UNVERIFIED, read(presentation(check = check)).single().party.identity)
        }
    }

    /** The usual case: upstream's setting that checks registrations is off by default. */
    @Test
    fun `without a registration the name is the one of the trusted certificate`() = runTest {
        listOf(
            RecordedRegistrationCheckDomain.NotEvaluated,
            RecordedRegistrationCheckDomain.NotVerified(RegistrationFailureReasonDomain.CERTIFICATE_ABSENT),
        ).forEach { check ->
            assertEquals(
                "$check",
                listOf(Party(name = "Shop", registeredId = null, identity = Identity.CERTIFICATE)),
                read(unregistered("Shop", check)).map { it.party },
            )
        }
    }

    @Test
    fun `without a registration or a trusted certificate nothing is known`() = runTest {
        assertEquals(
            Party(name = null, registeredId = null, identity = Identity.UNVERIFIED),
            read(unregistered(NO_NAME, RecordedRegistrationCheckDomain.NotEvaluated)).single().party,
        )
    }

    /** The text we read as "no name" is wallet-core's own: a version that rewords it fails here. */
    @Test
    fun `wallet-core still records a party without a name as we expect`() {
        val request = mock<RequestProcessor.ProcessedRequest.Success>()
        whenever(request.getOrNull()).thenReturn(request)
        val builder = PresentationLogBuilder()

        val entry = builder.withRelyingParty(builder.createEmptyPresentationLog(), request)

        assertEquals(NO_NAME, entry.interactingPartyName?.content)
    }

    @Test
    fun `what was presented counts, not the result, and other entries do not`() = runTest {
        val failed = presentation(result = TransactionResultDomain.NotCompleted(reason = "connection lost"))
        val nothingShared = presentation().copy(claimsPresented = emptyList())
        val deletion = TransactionLogDomain.CredentialDeletion(
            id = "two",
            time = time,
            result = TransactionResultDomain.Completed,
            credential = CredentialRefDomain("pid"),
            issuer = InteractingPartyDomain(name = null, identifier = null, contacts = emptyList()),
        )

        assertEquals(listOf("one"), read(failed, nothingShared, deletion).map { it.id })
        assertEquals(1, read(failed).size)
    }

    @Test
    fun `a party without a name of its own has none`() = runTest {
        listOf(null, " ", NO_NAME).forEach { name ->
            assertEquals("$name", null, read(presentation(name = name)).single().party.name)
        }
        assertEquals(null, read(presentation(purpose = " ")).single().purpose)
    }

    /** An SD-JWT VC shown without any of its optional data still has its type and its signature. */
    @Test
    fun `a document shown without other data counts as itself`() = runTest {
        assertEquals(
            setOf(SharedClaim("pid", emptyList())),
            read(presentation(claims = emptyList())).single().claims,
        )
    }

    /** An mdoc's path is namespace and element; an SD-JWT VC's has names, positions and "all". */
    @Test
    fun `a claim keeps its names, without namespace and positions`() = runTest {
        val sharing = read(
            presentation(
                claims = listOf(
                    keys("eu.europa.ec.eudi.pid.1", "birth_date"),
                    keys("address", "country"),
                    ClaimRefDomain(listOf(ClaimPathSegment.Key("nationalities"), ClaimPathSegment.Index(0))),
                    ClaimRefDomain(listOf(ClaimPathSegment.Key("nationalities"), ClaimPathSegment.AllElements)),
                    // wallet-core's own form of the first nationality, and of an age limit.
                    keys("nationalities", "0"),
                    keys("age_equal_or_over", "18"),
                ),
            ),
        ).single()

        assertEquals(
            listOf(
                listOf("birth_date"),
                listOf("address", "country"),
                listOf("nationalities"),
                listOf("age_equal_or_over", "18"),
            ),
            sharing.claims.map { it.path },
        )
    }
}
