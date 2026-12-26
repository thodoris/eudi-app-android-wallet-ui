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

package gr.grnet.eudiwallet.app

import android.app.Application
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.corelogic.provider.WalletCoreAttestationProviderImpl
import eu.europa.ec.eudi.openid4vci.CredentialIssuerMetadata
import eu.europa.ec.eudi.wallet.EudiWallet
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager
import eu.europa.ec.networklogic.repository.WalletAttestationRepository
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.servercheck.ServerCheckImpl
import gr.grnet.eudiwallet.servercheck.Verdict
import gr.grnet.eudiwallet.upstream.config.ProfileWalletCoreConfig
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.multipaz.securearea.KeyInfo
import org.multipaz.securearea.software.SoftwareCreateKeySettings
import org.multipaz.securearea.software.SoftwareSecureArea
import org.multipaz.storage.ephemeral.EphemeralStorage
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The check under every profile of this build. It names no profile and no server, so a profile that is
 * added, changed or removed needs no edit here or in the check (grnetlab/docs/adr/0018-*).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BuildProfilesServerCheckTest {
    /** The servers that were asked, whose data is then not needed. */
    private val asked = CopyOnWriteArrayList<String>()

    private val manager = object : OpenId4VciManager by mock() {
        override suspend fun getIssuerMetadata(issuerUrl: String): Result<CredentialIssuerMetadata> {
            asked += issuerUrl
            return Result.failure(IllegalStateException("enough for this test"))
        }
    }
    private val provider = object : WalletAttestationRepository {
        override suspend fun getWalletAttestation(baseUrl: String, keyInfo: JsonObject): Result<String> {
            asked += baseUrl
            return Result.success("attestation")
        }

        override suspend fun getKeyAttestation(
            baseUrl: String,
            keys: List<JsonObject>,
            nonce: String?,
        ): Result<String> = error("The check asks for no key attestation")
    }

    private suspend fun key(): KeyInfo = SoftwareSecureArea.create(EphemeralStorage())
        .createKey(alias = null, SoftwareCreateKeySettings.Builder().build())

    @Test
    fun theCheckAsksTheIssuersAndTheWalletProviderOfTheOpenProfileAndNobodyElse() = runTest {
        val wallet = mock<EudiWallet>()
        whenever(wallet.createOpenId4VciManager(anyOrNull(), anyOrNull())).thenReturn(manager)

        buildProfiles.profiles.forEach { profile ->
            asked.clear()
            val config: WalletCoreConfig =
                ProfileWalletCoreConfig(upstreamConfiguration(), ActiveProfile.Known(profile)) { throw it }
            val servers = config.issuersConfig.sortedBy { it.order }.map { it.issuerUrl } + config.walletProviderHost

            val answers = ServerCheckImpl(
                config = config,
                wallet = { wallet },
                attestations = WalletCoreAttestationProviderImpl(config, provider),
                temporaryKey = ::key,
                trustIsDownloaded = false,
            ).run().toList().last()

            assertEquals(profile.name, servers, answers.map { it.address })
            assertEquals(profile.name, servers.sorted(), asked.sorted())
            assertNotEquals(profile.name, emptyList<String>(), servers.dropLast(1))
            assertEquals(profile.name, Verdict.Answers, answers.last().verdict)
        }
    }
}
