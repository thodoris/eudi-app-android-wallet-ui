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

import android.app.Application
import eu.europa.ec.corelogic.config.ReaderAuthenticationEnforcement
import eu.europa.ec.corelogic.config.VciConfig
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.eudi.openid4vci.CredentialResponseEncryptionPolicy
import eu.europa.ec.eudi.openid4vci.Nonce
import eu.europa.ec.eudi.wallet.EudiWallet
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.document.DocumentManager
import eu.europa.ec.eudi.wallet.document.KeyProtectionPolicy
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager.ClientAuthenticationType
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager.Config.ParUsage
import eu.europa.ec.eudi.wallet.provider.WalletAttestationsProvider
import eu.europa.ec.eudi.wallet.provider.WalletKeyManager
import gr.grnet.eudiwallet.servercheck.di.temporaryKey
import gr.grnet.eudiwallet.trust.CaCertificate
import gr.grnet.eudiwallet.trust.TrustSettings
import gr.grnet.eudiwallet.trust.UntrustedIssuer
import gr.grnet.eudiwallet.trust.adapter.trustOnly
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.multipaz.securearea.KeyInfo
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException
import javax.net.ssl.SSLHandshakeException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The check with wallet-core's real wallet and issuance library over a network of the test. Only what
 * needs a phone's keystore is a stand-in, and the check must not touch it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ServerCheckImplTest {
    private val application = RuntimeEnvironment.getApplication()
    private val keys = mock<WalletKeyManager>()

    /** Upstream's settings for its issuers: pushed requests and encrypted answers required. */
    private val strict = OpenId4VciManager.Config {
        withClientAuthenticationType(ClientAuthenticationType.AttestationBased(clientId = "test"))
        withAuthFlowRedirectionURI("test://authorize")
        withParUsage(ParUsage.REQUIRED)
    }
    private val lenient = strict.copy(
        parUsage = ParUsage.IF_SUPPORTED,
        responseEncryptionConfig = strict.responseEncryptionConfig.copy(
            credentialResponseEncryptionPolicy = CredentialResponseEncryptionPolicy.SUPPORTED,
        ),
    )

    private class Provider(private val answer: suspend () -> Result<String>) : WalletAttestationsProvider {
        override suspend fun getWalletAttestation(keyInfo: KeyInfo): Result<String> = answer()

        override suspend fun getKeyAttestation(keys: List<KeyInfo>, nonce: Nonce?): Result<String> =
            error("The check asks for no key attestation")
    }

    private fun check(
        network: FakeNetwork,
        issuers: List<Pair<String, OpenId4VciManager.Config>>,
        trusted: CaCertificate,
        provider: suspend () -> Result<String> = { Result.success("attestation") },
        checksRegistration: Boolean = false,
        trustIsDownloaded: Boolean = false,
        limit: Duration = 20.seconds,
    ): ServerCheck {
        val config = mock<WalletCoreConfig>()
        whenever(config.isRegistrationCheckEnabled).thenReturn(checksRegistration)
        whenever(config.readerAuthenticationEnforcement).thenReturn(ReaderAuthenticationEnforcement.entries.first())
        whenever(config.walletProviderHost).thenReturn(PROVIDER)
        // The other way round, so that their order comes from the setting.
        whenever(config.issuersConfig).thenReturn(
            issuers.mapIndexed { order, (url, settings) -> VciConfig(url, settings, order) }.reversed(),
        )
        val trust = TrustSettings(
            issuerCas = emptyMap(),
            accessCas = listOf(trusted),
            registrationCas = listOf(trusted),
            rules = emptyList(),
            unlisted = UntrustedIssuer.STORE_AND_SHOW,
        )
        val settings = EudiWalletConfig()
            // As upstream: the keys of documents need no screen lock, which this phone does not have.
            .configureDocumentKeyCreation(
                userAuthentication = KeyProtectionPolicy.Disabled,
                strongBox = KeyProtectionPolicy.IfSupported,
            )
            .trustOnly(trust, config) { throw it }
        val attestations = Provider(provider)
        val wallet = EudiWallet(application, settings, walletProvider = attestations) {
            withDocumentManager(mock<DocumentManager>())
            withWalletKeyManager(keys)
            withKtorHttpClientFactory { network.client }
        }
        return ServerCheckImpl(config, { wallet }, attestations, ::temporaryKey, trustIsDownloaded, limit)
    }

    /** On real threads: wallet-core answers on its own, which a test's clock would not wait for. */
    private suspend fun ServerCheck.verdicts(): List<Verdict> =
        withContext(Dispatchers.Default) { run().toList() }.last().map { it.verdict }

    private suspend fun verdictOn(
        issuer: FakeIssuer,
        settings: OpenId4VciManager.Config = strict,
        checksRegistration: Boolean = false,
    ): Verdict {
        val signer = TestSigner.create()
        val network = FakeNetwork(issuer.replies(signer))
        return check(network, listOf(issuer.url to settings), signer.ca, checksRegistration = checksRegistration)
            .verdicts().first()
    }

    /** The verdict when the issuer, or else its sign-in [server], gives [reply]; that address must have been asked. */
    private suspend fun verdictWhen(reply: Reply, server: Boolean = false, limit: Duration = 20.seconds): Verdict {
        val signer = TestSigner.create()
        val issuer = FakeIssuer(ONE)
        val address = if (server) issuer.serverAddress else issuer.metadataAddress
        val network = FakeNetwork(issuer.replies(signer) + (address to reply))
        val verdict = check(network, listOf(ONE to strict), signer.ca, limit = limit).verdicts().first()
        assertTrue("$address was not asked", address in network.asked)
        return verdict
    }

    @Test
    fun `each server has its line in the profile's order, first asked and then answered`() = runTest {
        val signer = TestSigner.create()
        val network = FakeNetwork(FakeIssuer(ONE).replies(signer) + FakeIssuer(TWO).replies(signer))
        val firstShown = CompletableDeferred<Unit>()
        val check = check(
            network,
            listOf(ONE to strict, TWO to strict),
            signer.ca,
            provider = {
                firstShown.await()
                Result.success("attestation")
            },
        )

        val shown = withContext(Dispatchers.Default) { check.run().onEach { firstShown.complete(Unit) }.toList() }

        assertEquals(listOf(ONE, TWO, PROVIDER), shown.first().map { it.address })
        assertEquals(Verdict.Asking, shown.first().last().verdict)
        assertEquals(
            listOf(
                ServerAnswer(ONE, Verdict.Fits),
                ServerAnswer(TWO, Verdict.Fits),
                ServerAnswer(PROVIDER, Verdict.Answers, isWalletProvider = true),
            ),
            shown.last(),
        )
    }

    @Test
    fun `it reads public data only, touches no key and leaves no file`() = runTest {
        val signer = TestSigner.create()
        val network = FakeNetwork(FakeIssuer(ONE).replies(signer))
        val check = check(network, listOf(ONE to strict), signer.ca)
        val before = files()

        assertEquals(listOf(Verdict.Fits, Verdict.Answers), check.verdicts())

        assertEquals(setOf(FakeIssuer(ONE).metadataAddress, FakeIssuer(ONE).serverAddress), network.asked.toSet())
        verifyNoInteractions(keys)
        assertEquals(before, files())
    }

    @Test
    fun `an issuer without encrypted answers fits only a profile that takes plain ones`() = runTest {
        val issuer = FakeIssuer(ONE, encrypts = false)

        assertEquals(Verdict.DoesNotFit(Misfit.PLAIN_ANSWERS), verdictOn(issuer))
        assertEquals(Verdict.Fits, verdictOn(issuer, lenient))
    }

    @Test
    fun `an issuer without pushed requests fits only a profile that does not insist on them`() = runTest {
        val issuer = FakeIssuer(ONE, takesPushedRequests = false)

        assertEquals(Verdict.DoesNotFit(Misfit.NO_PUSHED_REQUESTS), verdictOn(issuer))
        assertEquals(Verdict.Fits, verdictOn(issuer, lenient))
    }

    @Test
    fun `an issuer that takes no wallet attestation does not fit`() = runTest {
        assertEquals(
            Verdict.DoesNotFit(Misfit.NO_WALLET_ATTESTATION),
            verdictOn(FakeIssuer(ONE, signInMethods = listOf("none"))),
        )
    }

    @Test
    fun `an issuer signed by a CA the profile does not trust does not fit`() = runTest {
        val network = FakeNetwork(FakeIssuer(ONE).replies(TestSigner.create()))
        val check = check(network, listOf(ONE to strict), trusted = TestSigner.create().ca)

        assertEquals(Verdict.DoesNotFit(Misfit.TRUST), check.verdicts().first())
    }

    @Test
    fun `with downloaded lists of trusted CAs, the same answer may be the download's fault`() = runTest {
        val network = FakeNetwork(FakeIssuer(ONE).replies(TestSigner.create()))
        val trusted = TestSigner.create().ca
        val verdict = check(network, listOf(ONE to strict), trusted, trustIsDownloaded = true).verdicts().first()

        assertEquals(Misfit.TRUST, (verdict as Verdict.CouldNotTell).reason)
    }

    @Test
    fun `an issuer without a registration certificate fits until the user turns that check on`() = runTest {
        assertEquals(Verdict.Fits, verdictOn(FakeIssuer(ONE)))
        assertEquals(
            Verdict.DoesNotFit(Misfit.REGISTRATION),
            verdictOn(FakeIssuer(ONE), checksRegistration = true),
        )
    }

    @Test
    fun `no network is no answer, from the issuer and from its sign-in server`() = runTest {
        val noNetwork = Reply.Broken(IOException("no network"))

        assertEquals(Verdict.NoAnswer, verdictWhen(noNetwork))
        assertEquals(Verdict.NoAnswer, verdictWhen(noNetwork, server = true))
    }

    @Test
    fun `an expired certificate of the website is told as what it is, not as a missing network`() = runTest {
        val expired = Reply.Broken(SSLHandshakeException("certificate expired"))

        assertEquals(Verdict.CouldNotTell("certificate expired"), verdictWhen(expired))
    }

    @Test
    fun `a server that is too slow gave no answer`() = runTest {
        assertEquals(Verdict.NoAnswer, verdictWhen(Reply.Never, limit = 3.seconds))
        assertEquals(Verdict.NoAnswer, verdictWhen(Reply.Never, server = true, limit = 10.seconds))
    }

    @Test
    fun `an error from the server is neither no answer nor a misfit`() = runTest {
        listOf(HttpStatusCode.NotFound, HttpStatusCode.InternalServerError).forEach { status ->
            val verdict = verdictWhen(Reply.Status(status))
            assertTrue("$verdict", verdict is Verdict.CouldNotTell && "${status.value}" in verdict.detail)
        }
        val verdict = verdictWhen(Reply.Status(HttpStatusCode.InternalServerError), server = true)
        assertTrue("$verdict", verdict is Verdict.CouldNotTell)
    }

    @Test
    fun `one server's trouble leaves the others' answers alone, and the client works for the next check`() = runTest {
        val signer = TestSigner.create()
        val network = FakeNetwork(FakeIssuer(ONE).replies(signer))
        val check = check(
            network,
            listOf(ONE to strict, TWO to strict),
            signer.ca,
            provider = { Result.failure(IOException("no network")) },
        )

        repeat(2) {
            val verdicts = check.verdicts()
            assertEquals(Verdict.Fits, verdicts[0])
            assertTrue("${verdicts[1]}", verdicts[1] is Verdict.CouldNotTell)
            assertEquals(Verdict.NoAnswer, verdicts[2])
        }
    }

    @Test
    fun `without an open wallet no issuer can be told`() = runTest {
        val config = mock<WalletCoreConfig>()
        whenever(config.walletProviderHost).thenReturn(PROVIDER)
        whenever(config.issuersConfig).thenReturn(listOf(VciConfig(ONE, strict, 0)))
        val check = ServerCheckImpl(
            config = config,
            wallet = { error("No wallet is open") },
            attestations = Provider { Result.success("attestation") },
            temporaryKey = ::temporaryKey,
            trustIsDownloaded = false,
        )

        assertEquals(listOf(Verdict.CouldNotTell("No wallet is open"), Verdict.Answers), check.verdicts())
    }

    private fun files(): Set<String> =
        application.dataDir.walkTopDown().filter { it.isFile }.map { "${it.path} ${it.length()}" }.toSet()

    private companion object {
        const val ONE = "https://one.test"
        const val TWO = "https://two.test"
        const val PROVIDER = "https://provider.test"
    }
}
