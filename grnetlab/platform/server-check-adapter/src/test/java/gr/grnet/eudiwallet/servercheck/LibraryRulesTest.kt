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

package gr.grnet.eudiwallet.servercheck

import eu.europa.ec.eudi.openid4vci.ClientAuthentication
import eu.europa.ec.eudi.openid4vci.CredentialOffer
import eu.europa.ec.eudi.openid4vci.HttpsUrl
import eu.europa.ec.eudi.openid4vci.Issuer
import eu.europa.ec.eudi.openid4vci.JwsAlgorithm
import eu.europa.ec.eudi.openid4vci.OpenId4VCIConfig
import eu.europa.ec.eudi.openid4vci.ParUsage
import eu.europa.ec.eudi.openid4vci.PositiveDuration
import eu.europa.ec.eudi.openid4vci.ProvisionClientAttestation
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager.ClientAuthenticationType
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.URI
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager.Config.ParUsage as WalletParUsage

/**
 * Our copies of the two rules that the library applies only when a document is requested ([misfitWith]),
 * held against the library itself: a version that changes one fails here, at the port.
 */
@RunWith(RobolectricTestRunner::class)
class LibraryRulesTest {
    private val settings = OpenId4VciManager.Config {
        withClientAuthenticationType(ClientAuthenticationType.AttestationBased(clientId = "test"))
        withAuthFlowRedirectionURI("test://authorize")
    }

    /** Named for the algorithms the wallet uses; reaching for the attestation itself means the rule let it pass. */
    private object Attestation : ProvisionClientAttestation {
        override val algorithm = JwsAlgorithm("ES256")
        override val popAlgorithm = JwsAlgorithm("ES256")

        override suspend fun invoke(
            authorizationServer: HttpsUrl,
            preferredClientStatusPeriod: PositiveDuration?,
        ): ProvisionClientAttestation.Provisioned = error("not needed before a request")
    }

    private fun library(authentication: ClientAuthentication, parUsage: ParUsage) = OpenId4VCIConfig(
        clientAuthentication = authentication,
        authFlowRedirectionURI = URI("test://authorize"),
        encryptionSupportConfig = settings.responseEncryptionConfig,
        parUsage = parUsage,
    )

    private fun client(issuer: FakeIssuer): HttpClient =
        FakeNetwork(issuer.plainReplies()).client.config { install(ContentNegotiation) { json() } }

    private suspend fun offerOf(issuer: FakeIssuer, client: HttpClient, config: OpenId4VCIConfig): CredentialOffer =
        CredentialOffer.resolve(httpClient = client, config = config, uri = offerOf(issuer.url, "pid")).getOrThrow()

    @Test
    fun `the library refuses the same servers for the wallet's attestation`() = runTest {
        val config = library(ClientAuthentication.AttestationBased("test", Attestation), ParUsage.IfSupported())
        val servers = listOf(
            FakeIssuer(URL) to true,
            FakeIssuer(URL, attestationAlgorithms = listOf("ES384", "ES256")) to true,
            FakeIssuer(URL, signInMethods = listOf("none")) to false,
            FakeIssuer(URL, attestationAlgorithms = emptyList()) to false,
            FakeIssuer(URL, proofAlgorithms = emptyList()) to false,
        )

        servers.forEachIndexed { number, (issuer, isTaken) ->
            val client = client(issuer)
            val offer = offerOf(issuer, client, config)

            assertEquals("library, $number", isTaken, Issuer.make(config, offer, client).isSuccess)
            assertEquals("ours, $number", isTaken, settings.misfitWith(offer.authorizationServerMetadata) == null)
        }
    }

    @Test
    fun `with other algorithms only, the phone's keystore decides, so the check cannot tell`() = runTest {
        val issuer = FakeIssuer(URL, attestationAlgorithms = listOf("ES384"))
        val config = library(ClientAuthentication.None("test"), ParUsage.IfSupported())
        val offer = offerOf(issuer, client(issuer), config)

        val verdict = settings.misfitWith(offer.authorizationServerMetadata)

        assertEquals(Misfit.NO_WALLET_ATTESTATION, (verdict as Verdict.CouldNotTell).reason)
    }

    @Test
    fun `the library stops at the same servers for pushed requests`() = runTest {
        val issuer = FakeIssuer(URL, takesPushedRequests = false)
        val client = client(issuer)
        val authentication = ClientAuthentication.None("test")
        val required = library(authentication, ParUsage.Required())
        val offer = offerOf(issuer, client, required)

        suspend fun libraryStops(config: OpenId4VCIConfig) =
            Issuer.make(config, offer, client).mapCatching { (made, _) ->
                made.prepareAuthorizationRequest().getOrThrow()
            }.isFailure

        fun oursStops(parUsage: Int) = settings.copy(
            clientAuthenticationType = ClientAuthenticationType.None(clientId = "test"),
            parUsage = parUsage,
        ).misfitWith(offer.authorizationServerMetadata) == Verdict.DoesNotFit(Misfit.NO_PUSHED_REQUESTS)

        assertTrue(libraryStops(required))
        assertTrue(oursStops(WalletParUsage.REQUIRED))
        assertEquals(false, libraryStops(library(authentication, ParUsage.IfSupported())))
        assertEquals(false, oursStops(WalletParUsage.IF_SUPPORTED))
    }

    private companion object {
        const val URL = "https://one.test"
    }
}
