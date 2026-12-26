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

import eu.europa.ec.corelogic.config.VciConfig
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.eudi.wallet.EudiWallet
import eu.europa.ec.eudi.wallet.provider.WalletAttestationsProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withTimeoutOrNull
import org.multipaz.securearea.KeyInfo
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Reads the servers from [config], the configuration the wallet runs with, so it has no list of its
 * own to keep in step with the profiles, and it stores nothing.
 *
 * @param wallet the open wallet of the present session; fails when there is none
 * @param temporaryKey a new key in memory, for the one attestation the wallet provider is asked for
 * @param trustIsDownloaded whether the profile trusts lists that wallet-core downloads: it gives one
 * answer for "not on the list" and for "the list could not be downloaded"
 */
class ServerCheckImpl(
    private val config: WalletCoreConfig,
    private val wallet: suspend () -> EudiWallet,
    private val attestations: WalletAttestationsProvider,
    private val temporaryKey: suspend () -> KeyInfo,
    private val trustIsDownloaded: Boolean,
    private val limit: Duration = LIMIT,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ServerCheck {
    override fun run(): Flow<List<ServerAnswer>> {
        val issuers = config.issuersConfig.sortedBy { it.order }.map { issuer ->
            answers(ServerAnswer(issuer.issuerUrl, Verdict.Asking)) { ask(issuer) }
        }
        val provider = answers(ServerAnswer(config.walletProviderHost, Verdict.Asking, isWalletProvider = true)) {
            askProvider()
        }
        return combine(issuers + provider) { it.toList() }.flowOn(dispatcher)
    }

    private fun answers(asked: ServerAnswer, ask: suspend () -> Verdict): Flow<ServerAnswer> = flow {
        emit(asked)
        val verdict = withTimeoutOrNull(limit) {
            runCatching { ask() }.getOrElse { error ->
                // A check that was stopped has no answer; any other error is one.
                currentCoroutineContext().ensureActive()
                verdictOf(error, trustIsDownloaded)
            }
        }
        emit(asked.copy(verdict = verdict ?: Verdict.NoAnswer))
    }

    private suspend fun ask(issuer: VciConfig): Verdict {
        val offer = wallet().createOpenId4VciManager(issuer.config).readOwnOffer(issuer.issuerUrl)
        return issuer.config.misfitWith(offer.credentialOffer.authorizationServerMetadata)
            ?: offer.registrationMisfit(isChecked = config.isRegistrationCheckEnabled)
            ?: Verdict.Fits
    }

    private suspend fun askProvider(): Verdict {
        attestations.getWalletAttestation(temporaryKey()).getOrThrow()
        return Verdict.Answers
    }

    companion object {
        /** For each server; the app's own limit for one request is longer. */
        val LIMIT = 30.seconds
    }
}
