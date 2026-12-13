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

package gr.grnet.eudiwallet.profile

/** A profile's id, kept on the phone: it never changes once the profile has shipped. */
@JvmInline
value class ProfileId(val value: String)

/**
 * A named set of choices that select what the wallet uses. Each choice is a closed type; a
 * choice gains a variant only with the first profile that needs it, and the trust choice comes
 * with the first profile that changes trust. Key protection is the phone's, not a profile's
 * (grnetlab/docs/adr/0006-*).
 */
data class Profile(
    val id: ProfileId,
    val name: String,
    val issuers: IssuersChoice = IssuersChoice.Inherit,
    val walletProviderHost: WalletProviderHostChoice = WalletProviderHostChoice.Inherit,
    val signingService: SigningServiceChoice = SigningServiceChoice.Inherit,
)

/** The issuers the wallet offers. */
sealed interface IssuersChoice {
    /** Upstream's list for this build. */
    data object Inherit : IssuersChoice

    /**
     * Upstream's issuers, each at another address and otherwise unchanged: every issuer of
     * upstream's list is moved, and every move matches one of them ([AddressMoves]).
     */
    data class Moved(val addresses: AddressMoves) : IssuersChoice
}

/** The wallet provider the wallet registers with. */
sealed interface WalletProviderHostChoice {
    /** Upstream's host for this build. */
    data object Inherit : WalletProviderHostChoice

    /** Another wallet provider, at [host] (scheme and host, as upstream's setting). */
    data class Replace(val host: String) : WalletProviderHostChoice
}

/** The remote signing services (QTSPs) the wallet signs documents with. */
sealed interface SigningServiceChoice {
    /** Upstream's services for this build. */
    data object Inherit : SigningServiceChoice

    /**
     * Upstream's services, each at another endpoint and otherwise unchanged: every service of
     * upstream's list is moved, and every move matches one of them ([AddressMoves]).
     */
    data class Moved(val endpoints: AddressMoves) : SigningServiceChoice
}

/** The profiles compiled into the app. Every one of them always exists. */
object BuiltInProfiles {
    /** Upstream's demo configuration, unchanged. */
    val UPSTREAM_DEMO = Profile(id = ProfileId("upstream-demo"), name = "Upstream demo")

    /**
     * Upstream's dev servers in the demo build: the addresses in which upstream's dev flavour
     * differs from its demo flavour (`core-logic/src/dev` and `business-logic/src/dev`, both
     * watched in upstream-paths.toml).
     * Everything else is demo's, including its PID batch (dev asks for 60 credentials, demo for
     * 10; an issuer accepts fewer).
     */
    val UPSTREAM_DEV = Profile(
        id = ProfileId("upstream-dev"),
        name = "Upstream dev",
        issuers = IssuersChoice.Moved(
            AddressMoves(
                mapOf(
                    "https://issuer.eudiw.dev" to "https://ec.dev.issuer.eudiw.dev",
                    "https://issuer-backend.eudiw.dev" to "https://dev.issuer-backend.eudiw.dev",
                ),
            ),
        ),
        walletProviderHost = WalletProviderHostChoice.Replace("https://dev.wallet-provider.eudiw.dev"),
        signingService = SigningServiceChoice.Moved(
            AddressMoves(
                mapOf(
                    "https://walletcentric.signer.eudiw.dev/csc/v2" to
                        "https://walletcentric.signer.dev.eudiw.dev/csc/v2",
                ),
            ),
        ),
    )

    /** This build's profiles; a first start takes Upstream demo, which changes nothing. */
    val CATALOG = ProfileCatalog(profiles = listOf(UPSTREAM_DEMO, UPSTREAM_DEV), default = UPSTREAM_DEMO)
}
