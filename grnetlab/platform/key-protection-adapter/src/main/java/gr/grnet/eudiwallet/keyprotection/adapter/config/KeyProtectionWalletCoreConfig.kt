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

package gr.grnet.eudiwallet.keyprotection.adapter.config

import eu.europa.ec.corelogic.config.VciConfig
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.document.KeyProtectionPolicy
import eu.europa.ec.eudi.wallet.issue.openid4vci.dpop.DPopConfig
import gr.grnet.eudiwallet.keyprotection.KeyPlacement
import gr.grnet.eudiwallet.keyprotection.adapter.dpop.teeDpopConfig
import org.multipaz.securearea.SecureArea

/**
 * Wallet-core's key settings under the key protection rule ([placement]), the outer layer of our
 * WalletCoreConfig binding (key protection around profile around upstream). Only the document
 * keys' StrongBox policy and the DPoP keys change, and only where upstream would use StrongBox if
 * the phone has it; every other setting passes through (KeyProtectionWalletCoreConfigTest names
 * them). The rule is read at every read, so a wallet built after the check passed gets StrongBox
 * again.
 */
class KeyProtectionWalletCoreConfig(
    /** The layer under this one: upstream's configuration under the active profile. */
    val inner: WalletCoreConfig,
    private val placement: () -> KeyPlacement,
    teeDpopSecureArea: SecureArea,
) : WalletCoreConfig by inner {
    /** Upstream's key settings, read before this changes upstream's shared instance. */
    private val upstreamKeys by lazy {
        inner.config.let { UpstreamKeys(it.userAuthenticationPolicy, it.strongBoxPolicy, it.userAuthenticationTimeout) }
    }

    /** One per app, like the secure area under it. */
    private val teeDpop by lazy { teeDpopConfig(teeDpopSecureArea) }

    /**
     * Upstream's instance, read once per wallet build, with upstream's key settings written back,
     * or with StrongBox off for the TEE when upstream's policy is IfSupported (a Required or a
     * Disabled stays). The instance is shared, so each read sets all three values again.
     */
    override val config: EudiWalletConfig
        get() {
            val keys = upstreamKeys
            val tee = keys.strongBox == KeyProtectionPolicy.IfSupported && placement() == KeyPlacement.TEE
            return inner.config.configureDocumentKeyCreation(
                userAuthentication = keys.userAuthentication,
                strongBox = if (tee) KeyProtectionPolicy.Disabled else keys.strongBox,
                userAuthenticationTimeout = keys.userAuthenticationTimeout,
            )
        }

    /** For the TEE, an issuer with wallet-core's default DPoP gets it with StrongBox off; others stay. */
    override val issuersConfig: List<VciConfig>
        get() {
            val issuers = inner.issuersConfig
            return if (placement() == KeyPlacement.TEE) issuers.map { it.withTeeDpop() } else issuers
        }

    private fun VciConfig.withTeeDpop(): VciConfig =
        if (config.dpopConfig == DPopConfig.Default) copy(config = config.copy(dpopConfig = teeDpop)) else this

    private data class UpstreamKeys(
        val userAuthentication: KeyProtectionPolicy,
        val strongBox: KeyProtectionPolicy,
        val userAuthenticationTimeout: kotlin.time.Duration,
    )
}
