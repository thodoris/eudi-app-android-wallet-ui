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

package gr.grnet.eudiwallet.servercheck.di

import eu.europa.ec.businesslogic.controller.storage.PrefKeys
import eu.europa.ec.corelogic.di.WalletCoreScope
import eu.europa.ec.corelogic.provider.WalletCoreAttestationProvider
import eu.europa.ec.eudi.wallet.EudiWallet
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.TrustChoice
import gr.grnet.eudiwallet.servercheck.ServerCheck
import gr.grnet.eudiwallet.servercheck.ServerCheckImpl
import org.koin.core.Koin
import org.koin.dsl.module
import org.multipaz.crypto.Algorithm
import org.multipaz.securearea.KeyInfo
import org.multipaz.securearea.software.SoftwareCreateKeySettings
import org.multipaz.securearea.software.SoftwareSecureArea
import org.multipaz.storage.ephemeral.EphemeralStorage

/** Asks through upstream's wallet and wallet provider; replaces none of upstream's bindings. */
val serverCheckAdapterModule = module {
    factory<ServerCheck> {
        val koin = getKoin()
        val prefKeys = get<PrefKeys>()
        ServerCheckImpl(
            config = get(),
            wallet = { koin.openWallet(prefKeys.getSessionId()) },
            attestations = get<WalletCoreAttestationProvider>(),
            temporaryKey = ::temporaryKey,
            trustIsDownloaded = get<ActiveProfile>().trustIsDownloaded,
        )
    }
}

/** Upstream keeps the wallet in its scope of the present session, as WalletCoreTrustMarkController reads it. */
private fun Koin.openWallet(session: String): EudiWallet {
    check(session.isNotBlank()) { "No wallet is open" }
    return getOrCreateScope<WalletCoreScope>(session).get()
}

/** Upstream's trust is the EU's lists, downloaded; a profile's own is in the app (ADR-0010). */
internal val ActiveProfile.trustIsDownloaded: Boolean
    get() = (this as? ActiveProfile.Known)?.profile?.trust !is TrustChoice.Replace

/** In memory only: it is gone when the check lets go of it. */
internal suspend fun temporaryKey(): KeyInfo =
    SoftwareSecureArea.create(EphemeralStorage())
        .createKey(alias = null, SoftwareCreateKeySettings.Builder().setAlgorithm(Algorithm.ESP256).build())
