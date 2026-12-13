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

package gr.grnet.eudiwallet.upstream.config

import eu.europa.ec.corelogic.config.VciConfig
import eu.europa.ec.corelogic.config.WalletCoreConfig
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.AddressMoves
import gr.grnet.eudiwallet.profile.IssuersChoice
import gr.grnet.eudiwallet.profile.WalletProviderHostChoice

/**
 * Upstream's wallet configuration under the active profile. Every setting comes from [base],
 * upstream's configuration for this build, unless the profile's choice replaces it. A setting
 * upstream adds later passes through as well; ProfileWalletCoreConfigTest names it.
 * An unknown profile replaces nothing: the start gate stops such a wallet at a blocking screen
 * before upstream builds the wallet (see ActiveProfile.Unknown).
 *
 * Moved issuers keep every other field of upstream's; a move that does not match upstream's
 * issuers fails when the issuers are read (AddressMoves), which each profile's test does.
 */
class ProfileWalletCoreConfig(
    private val base: WalletCoreConfig,
    active: ActiveProfile,
) : WalletCoreConfig by base {
    private val profile = (active as? ActiveProfile.Known)?.profile

    override val issuersConfig: List<VciConfig>
        get() = when (val choice = profile?.issuers) {
            IssuersChoice.Inherit, null -> base.issuersConfig
            is IssuersChoice.Moved -> base.issuersConfig.movedBy(choice.addresses)
        }

    override val walletProviderHost: String
        get() = when (val choice = profile?.walletProviderHost) {
            WalletProviderHostChoice.Inherit, null -> base.walletProviderHost
            is WalletProviderHostChoice.Replace -> choice.host
        }

    private fun List<VciConfig>.movedBy(addresses: AddressMoves): List<VciConfig> =
        zip(addresses.applyTo(map { it.issuerUrl })) { issuer, url -> issuer.copy(issuerUrl = url) }
}
