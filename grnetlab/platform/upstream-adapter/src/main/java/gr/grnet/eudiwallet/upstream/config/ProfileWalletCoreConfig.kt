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

import eu.europa.ec.corelogic.config.DocumentIssuanceConfig
import eu.europa.ec.corelogic.config.VciConfig
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.corelogic.model.DocumentIdentifier
import eu.europa.ec.eudi.openid4vci.CredentialResponseEncryptionPolicy
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.AddressMoves
import gr.grnet.eudiwallet.profile.Issuer
import gr.grnet.eudiwallet.profile.IssuersChoice
import gr.grnet.eudiwallet.profile.PidUseChoice
import gr.grnet.eudiwallet.profile.PushedRequestsChoice
import gr.grnet.eudiwallet.profile.ResponseEncryptionChoice
import gr.grnet.eudiwallet.profile.TrustChoice
import gr.grnet.eudiwallet.profile.WalletProviderHostChoice
import gr.grnet.eudiwallet.profile.wallet.WalletFiles
import gr.grnet.eudiwallet.profile.wallet.keepWalletIn
import gr.grnet.eudiwallet.trust.adapter.trustOnly
import java.security.cert.CertificateException

/**
 * Upstream's wallet configuration under the active profile. Every setting comes from [base],
 * upstream's configuration for this build, unless the profile's choice replaces it. A setting
 * upstream adds later passes through as well; ProfileWalletCoreConfigTest names it.
 * An unknown profile replaces nothing: the start gate stops such a wallet at a blocking screen
 * before upstream builds the wallet (see ActiveProfile.Unknown).
 *
 * Moved issuers keep every other field of upstream's; a move that does not match upstream's
 * issuers fails when the issuers are read (AddressMoves), which each profile's test does.
 *
 * @param ownFiles where the profile's wallet is, or null for upstream's own files
 * @param onUnreadableCa told of each CA certificate of the profile that is left out because it
 *   cannot be read
 */
class ProfileWalletCoreConfig(
    private val base: WalletCoreConfig,
    active: ActiveProfile,
    private val ownFiles: WalletFiles? = null,
    private val onUnreadableCa: (CertificateException) -> Unit,
) : WalletCoreConfig by base {
    private val profile = (active as? ActiveProfile.Known)?.profile

    /**
     * Upstream's one shared instance. A profile with files or trust of its own writes them there once,
     * before this gives the instance to anyone; a process has one profile, so nobody needs upstream's back.
     */
    override val config: EudiWalletConfig by lazy {
        ownFiles?.let { base.config.keepWalletIn(it, issuance = base.issuersConfig.first().config) }
        when (val choice = profile?.trust) {
            TrustChoice.Inherit, null -> base.config
            is TrustChoice.Replace -> base.config.trustOnly(choice.settings, upstream = base, onUnreadableCa)
        }
    }

    override val issuersConfig: List<VciConfig>
        get() = when (val choice = profile?.issuers) {
            IssuersChoice.Inherit, null -> base.issuersConfig
            is IssuersChoice.Moved -> base.issuersConfig.movedBy(choice.addresses)
            is IssuersChoice.Replace -> base.issuersConfig.replacedBy(choice.issuers)
        }

    override val documentIssuanceConfig: DocumentIssuanceConfig
        get() = when (profile?.pidUse) {
            PidUseChoice.Inherit, null -> base.documentIssuanceConfig
            PidUseChoice.Reusable -> base.documentIssuanceConfig.withPidsAsOtherDocuments()
        }

    override val walletProviderHost: String
        get() = when (val choice = profile?.walletProviderHost) {
            WalletProviderHostChoice.Inherit, null -> base.walletProviderHost
            is WalletProviderHostChoice.Replace -> choice.host
        }

    private fun List<VciConfig>.movedBy(addresses: AddressMoves): List<VciConfig> =
        zip(addresses.applyTo(map { it.issuerUrl })) { issuer, url -> issuer.copy(issuerUrl = url) }

    /**
     * New issuers with the settings of upstream's first one: its client id, redirect address and
     * rules, except what the profile states for one of them. All of upstream's have the same
     * (BuiltInProfilesConfigTest). Their logos come from their own addresses only.
     */
    private fun List<VciConfig>.replacedBy(issuers: List<Issuer>): List<VciConfig> {
        val settings = first()
        return issuers.mapIndexed { order, issuer ->
            settings.copy(
                issuerUrl = issuer.identifier,
                config = settings.config
                    .withPushedRequests(issuer.pushedRequests)
                    .withResponseEncryption(issuer.responseEncryption),
                order = order,
                logoOrigins = emptyList(),
            )
        }
    }

    private fun OpenId4VciManager.Config.withPushedRequests(choice: PushedRequestsChoice): OpenId4VciManager.Config =
        when (choice) {
            PushedRequestsChoice.Inherit -> this
            PushedRequestsChoice.IfSupported -> copy(parUsage = OpenId4VciManager.Config.ParUsage.IF_SUPPORTED)
        }

    /** Only whether the wallet insists: the keys and algorithms it offers stay upstream's. */
    private fun OpenId4VciManager.Config.withResponseEncryption(
        choice: ResponseEncryptionChoice,
    ): OpenId4VciManager.Config =
        when (choice) {
            ResponseEncryptionChoice.Inherit -> this
            ResponseEncryptionChoice.IfSupported -> copy(
                responseEncryptionConfig = responseEncryptionConfig.copy(
                    credentialResponseEncryptionPolicy = CredentialResponseEncryptionPolicy.SUPPORTED,
                ),
            )
        }

    private fun DocumentIssuanceConfig.withPidsAsOtherDocuments(): DocumentIssuanceConfig =
        copy(documentSpecificPolicies = documentSpecificPolicies - PIDS)

    private companion object {
        val PIDS = setOf(DocumentIdentifier.MdocPid, DocumentIdentifier.SdJwtPid)
    }
}
