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

package gr.grnet.eudiwallet.trust.adapter

import eu.europa.ec.corelogic.config.ReaderAuthenticationEnforcement
import eu.europa.ec.eudi.etsi119602.consultation.VerifyJwtSignature
import eu.europa.ec.eudi.etsi119602.datamodel.Uri
import eu.europa.ec.eudi.etsi1196x2.consultation.AttestationClassifications
import eu.europa.ec.eudi.etsi1196x2.consultation.AttestationIdentifier
import eu.europa.ec.eudi.etsi1196x2.consultation.SupportedLists
import eu.europa.ec.eudi.iso18013.transfer.readerauth.RevocationPolicy
import eu.europa.ec.eudi.wallet.registration.issuer.IssuerRegistrationPolicy
import gr.grnet.eudiwallet.trust.AttestationCategory.NON_QUALIFIED_EAA
import gr.grnet.eudiwallet.trust.AttestationCategory.PID
import gr.grnet.eudiwallet.trust.AttestationCategory.PUB_EAA
import gr.grnet.eudiwallet.trust.AttestationCategory.QEAA
import gr.grnet.eudiwallet.trust.AttestationRule
import gr.grnet.eudiwallet.trust.AttestationType
import gr.grnet.eudiwallet.trust.CaCertificate
import gr.grnet.eudiwallet.trust.TrustSettings
import gr.grnet.eudiwallet.trust.UntrustedIssuer.REFUSE
import gr.grnet.eudiwallet.trust.UntrustedIssuer.STORE_AND_SHOW
import gr.grnet.eudiwallet.trust.adapter.TestCertificates.ca
import gr.grnet.eudiwallet.trust.adapter.TestCertificates.certificate
import gr.grnet.eudiwallet.trust.adapter.TestCertificates.chain
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

class TrustOnlyTest {
    private val pidRule =
        AttestationRule(setOf(AttestationType.Mdoc("pid"), AttestationType.SdJwtVc("pid")), setOf(PID), REFUSE)
    private val companyRule = AttestationRule(setOf(AttestationType.SdJwtVc("company")), setOf(PUB_EAA), REFUSE)
    private val diplomaRule = AttestationRule(setOf(AttestationType.SdJwtVc("diploma")), setOf(QEAA), REFUSE)
    private val studentRule =
        AttestationRule(setOf(AttestationType.SdJwtVc("student")), setOf(NON_QUALIFIED_EAA), STORE_AND_SHOW)
    private val mandateRule = AttestationRule(
        types = setOf(AttestationType.SdJwtVc("mandate")),
        categories = setOf(QEAA, PUB_EAA, NON_QUALIFIED_EAA),
        untrusted = STORE_AND_SHOW,
    )

    private val settings = TrustSettings(
        issuerCas = mapOf(
            PID to listOf(ca("pid-ca")),
            PUB_EAA to listOf(ca("pub-eaa-ca")),
            QEAA to listOf(ca("qeaa-ca")),
            NON_QUALIFIED_EAA to listOf(ca("eaa-ca")),
        ),
        accessCas = listOf(ca("access-ca")),
        registrationCas = listOf(ca("registration-ca")),
        rules = listOf(pidRule, companyRule, diplomaRule, studentRule, mandateRule),
        unlisted = STORE_AND_SHOW,
    )

    private val mdocPid = AttestationIdentifier.MDoc("pid")
    private val pid = AttestationIdentifier.SDJwtVc("pid")
    private val company = AttestationIdentifier.SDJwtVc("company")
    private val diploma = AttestationIdentifier.SDJwtVc("diploma")
    private val student = AttestationIdentifier.SDJwtVc("student")
    private val mandate = AttestationIdentifier.SDJwtVc("mandate")
    private val issuers = listOf("pid-issuer", "pub-eaa-issuer", "qeaa-issuer", "eaa-issuer")

    private val unreadable = CaCertificate("the broken CA", pem = "nothing", sha256 = "none")

    @Test
    fun `an attestation is verified only when its issuer is under a CA of the type's categories`() = runTest {
        val trust = RecordedTrust(settings)
        val trusted = mapOf(
            mdocPid to setOf("pid-issuer"),
            pid to setOf("pid-issuer"),
            company to setOf("pub-eaa-issuer"),
            diploma to setOf("qeaa-issuer"),
            student to setOf("eaa-issuer"),
            mandate to setOf("pub-eaa-issuer", "qeaa-issuer", "eaa-issuer"),
        )

        trusted.forEach { (type, expected) ->
            val verified = issuers.filter { trust.newAttestation(type, chain(it)) == Verdict.VERIFIED }
            assertEquals("$type", expected, verified.toSet())
            val statusSigners = issuers.filter { trust.knowsStatusSigner(type, chain(it)) }
            assertEquals("status list of $type", expected, statusSigners.toSet())
        }
    }

    @Test
    fun `the rule decides whether an attestation of another issuer is refused or stored and shown`() = runTest {
        val trust = RecordedTrust(settings)

        assertEquals(Verdict.REFUSED, trust.newAttestation(pid, chain("eaa-issuer")))
        assertEquals(Verdict.REFUSED, trust.newAttestation(mdocPid, chain("eaa-issuer")))
        assertEquals(Verdict.REFUSED, trust.newAttestation(company, chain("pid-issuer")))
        assertEquals(Verdict.REFUSED, trust.newAttestation(diploma, chain("pid-issuer")))
        assertEquals(Verdict.NOT_CONFIRMED, trust.newAttestation(student, chain("pid-issuer")))
        assertEquals(Verdict.NOT_CONFIRMED, trust.newAttestation(mandate, chain("pid-issuer")))
    }

    @Test
    fun `a status list of an unknown signer is accepted, as in upstream's demo`() = runTest {
        val trust = RecordedTrust(settings)

        listOf(pid, mdocPid, company, diploma, student, mandate).forEach { type ->
            assertFalse("$type", trust.knowsStatusSigner(type, chain("verifier")))
            assertFalse("$type", trust.refusesUnknownStatusSigners(type))
        }
    }

    @Test
    fun `two rules with the same categories keep their own answers`() = runTest {
        val strict = AttestationRule(setOf(AttestationType.SdJwtVc("strict")), setOf(NON_QUALIFIED_EAA), REFUSE)
        val trust = RecordedTrust(settings.copy(rules = listOf(studentRule, strict)))

        assertEquals(Verdict.NOT_CONFIRMED, trust.newAttestation(student, chain("pid-issuer")))
        assertEquals(
            Verdict.REFUSED,
            trust.newAttestation(AttestationIdentifier.SDJwtVc("strict"), chain("pid-issuer")),
        )
    }

    @Test
    fun `nobody is trusted to issue a type that no rule names, and the settings say what happens to it`() = runTest {
        val unlisted = AttestationIdentifier.SDJwtVc("unlisted")
        val answers = mapOf(STORE_AND_SHOW to Verdict.NOT_PERFORMED, REFUSE to Verdict.REFUSED)

        answers.forEach { (choice, expected) ->
            val trust = RecordedTrust(settings.copy(unlisted = choice))
            issuers.forEach { assertEquals(it, expected, trust.newAttestation(unlisted, chain(it))) }
        }
    }

    @Test
    fun `without CAs nobody is trusted`() = runTest {
        val nobody = settings.issuerCas.mapValues { emptyList<CaCertificate>() }
        val trust = RecordedTrust(settings.copy(issuerCas = nobody, accessCas = emptyList()))

        issuers.forEach { name ->
            assertEquals(name, Verdict.REFUSED, trust.newAttestation(pid, chain(name)))
            assertEquals(name, Verdict.NOT_CONFIRMED, trust.newAttestation(student, chain(name)))
        }
        assertFalse(trust.trustsVerifier(chain("verifier")))
        assertFalse(trust.trustsMetadata(chain("verifier")))
    }

    @Test
    fun `a chain is checked up to the trusted CA`() = runTest {
        val trust = RecordedTrust(settings)
        val chains = mapOf(
            chain("pid-issuer", "pid-ca") to Verdict.VERIFIED,
            chain("pid-issuer-under-intermediate", "pid-intermediate-ca") to Verdict.VERIFIED,
            chain("pid-issuer-under-intermediate", "pid-intermediate-ca", "pid-ca") to Verdict.VERIFIED,
            chain("pid-issuer-under-intermediate") to Verdict.REFUSED,
            chain("eaa-issuer", "pid-ca") to Verdict.REFUSED,
            chain("pid-issuer-expired") to Verdict.REFUSED,
        )

        chains.forEach { (chain, expected) ->
            val names = chain.joinToString { it.subjectX500Principal.name }
            assertEquals(names, expected, trust.newAttestation(pid, chain))
        }
    }

    @Test
    fun `verifiers and signed metadata need an access CA, also when the chain carries that CA`() = runTest {
        val trust = RecordedTrust(settings)
        val trusted = listOf(
            chain("verifier"),
            chain("verifier", "access-ca"),
            chain("verifier", "access-ca", "access-root-ca"),
        )

        trusted.forEach {
            assertTrue(trust.trustsVerifier(it))
            assertTrue(trust.trustsMetadata(it))
        }
        issuers.forEach {
            assertFalse(it, trust.trustsVerifier(chain(it)))
            assertFalse(it, trust.trustsMetadata(chain(it)))
        }
        verify(trust.issuer).requireSignedMetadata()
    }

    @Test
    fun `PIDs are in wallet-core's PID group, which its registration check reads`() {
        val groups = RecordedTrust(settings).issuerGroups

        assertEquals(AttestationClassifications.Match.PID, groups.classify(pid))
        assertEquals(AttestationClassifications.Match.PID, groups.classify(mdocPid))
        listOf(company, diploma, student, mandate).forEach { assertFalse("$it", groups.pids.test(it)) }
    }

    @Test
    fun `the registration check stays as the user set it`() {
        val expected = mapOf(true to IssuerRegistrationPolicy.Enabled, false to IssuerRegistrationPolicy.Disabled)

        expected.forEach { (checked, policy) ->
            val config = RecordedTrust(settings, registrationCheck = checked).config
            assertEquals(policy, config.issuerRegistrationPolicy)
            // Upstream sets the verifiers' policy outside the blocks that trustOnly replaces.
            verify(config, never()).configureWrpRegistrationPolicy(any())
        }
    }

    @Test
    fun `registration certificates need a registration CA, of issuers and of verifiers`() {
        val config = RecordedTrust(settings).config
        val cas = listOf(certificate("registration-ca"))

        verify(config).configureIssuerRegistrationTrust(cas, cas, RevocationPolicy.NoCheck)
        verify(config).configureWrpRegistrationTrust(cas, cas, RevocationPolicy.NoCheck)
    }

    @Test
    fun `without a readable registration CA the central source decides, which has no lists`() = runTest {
        listOf(emptyList(), listOf(unreadable)).forEach { cas ->
            val trust = RecordedTrust(settings.copy(registrationCas = cas))

            verify(trust.config, never()).configureIssuerRegistrationTrust(any(), any(), any())
            verify(trust.config, never()).configureWrpRegistrationTrust(any(), any(), any())
            assertCentralSourceIsEmpty(trust)
        }
    }

    private suspend fun assertCentralSourceIsEmpty(trust: RecordedTrust) {
        val lists = argumentCaptor<SupportedLists<Uri>>().apply { verify(trust.lists).loteLocations(capture()) }
        assertEquals(emptyList<Uri>(), lists.firstValue.toList())
        val check = argumentCaptor<VerifyJwtSignature>().apply { verify(trust.lists).jwtSignatureVerifier(capture()) }
        assertEquals(VerifyJwtSignature.Outcome.NotVerified(cause = null), check.firstValue("a.signed.list"))
    }

    @Test
    fun `an unknown verifier is handled as upstream says`() {
        ReaderAuthenticationEnforcement.entries.forEach { enforcement ->
            // RecordedTrust has already verified the call of trustSource.
            val reader = RecordedTrust(settings, enforcement = enforcement).reader
            when (enforcement) {
                ReaderAuthenticationEnforcement.DO_NOT_ENFORCE -> verify(reader).doNotEnforce()
                ReaderAuthenticationEnforcement.ENFORCE_IF_PRESENT -> verify(reader).enforceIfPresent()
                ReaderAuthenticationEnforcement.ALWAYS_REQUIRE -> verify(reader).alwaysRequire()
            }
            verifyNoMoreInteractions(reader)
        }
    }

    @Test
    fun `a CA certificate that cannot be read is left out and named, and the others still count`() = runTest {
        val pidCas = PID to listOf(unreadable, ca("pid-ca"))
        val trust = RecordedTrust(settings.copy(issuerCas = settings.issuerCas + pidCas))

        assertEquals(listOf("the broken CA: not one certificate in PEM form"), trust.unreadable)
        assertEquals(Verdict.VERIFIED, trust.newAttestation(pid, chain("pid-issuer")))
        assertEquals(Verdict.REFUSED, trust.newAttestation(pid, chain("eaa-issuer")))
    }
}
