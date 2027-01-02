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

import gr.grnet.eudiwallet.trust.TrustSettings

/** A profile's id, kept on the phone: it never changes once the profile has shipped. */
@JvmInline
value class ProfileId(val value: String)

/**
 * A named set of choices that make up the context the wallet works in: whom it trusts, the issuers
 * and servers it uses. Each choice is a closed type; a choice gains a variant only with the first
 * profile that needs it. Key protection is the phone's, not a profile's
 * (grnetlab/docs/adr/0006-*).
 */
data class Profile(
    val id: ProfileId,
    val name: String,
    val issuers: IssuersChoice = IssuersChoice.Inherit,
    val walletProviderHost: WalletProviderHostChoice = WalletProviderHostChoice.Inherit,
    val signingService: SigningServiceChoice = SigningServiceChoice.Inherit,
    val trust: TrustChoice = TrustChoice.Inherit,
    val pidUse: PidUseChoice = PidUseChoice.Inherit,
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

    /**
     * Other issuers than upstream's, in the order the wallet shows them, with the settings upstream
     * gives its own, except what an [Issuer] states itself.
     */
    data class Replace(val issuers: List<Issuer>) : IssuersChoice {
        init {
            require(issuers.isNotEmpty()) { "A profile with its own issuers names at least one" }
            val identifiers = issuers.map { it.identifier }
            require(identifiers.distinct() == identifiers) { "Issuers named twice: $identifiers" }
        }
    }
}

/**
 * An issuer of a profile's own. [identifier] is exactly as it stands in the issuer's credential
 * offers, a trailing slash included: the wallet compares it letter by letter. What can be no
 * identifier is refused here.
 */
data class Issuer(
    val identifier: String,
    val pushedRequests: PushedRequestsChoice = PushedRequestsChoice.Inherit,
    val responseEncryption: ResponseEncryptionChoice = ResponseEncryptionChoice.Inherit,
) {
    init {
        require(IDENTIFIER.matches(identifier)) {
            "An issuer's identifier is https, without a query or fragment, not: [$identifier]"
        }
    }

    private companion object {
        val IDENTIFIER = Regex("""https://[^\s/?#]+(/[^\s/?#]+)*/?""")
    }
}

/** Whether the wallet sends its authorization request to the issuer's server first (PAR, RFC 9126). */
sealed interface PushedRequestsChoice {
    /** Upstream's setting for its own issuers. */
    data object Inherit : PushedRequestsChoice

    /**
     * First where the server offers it, and not at all where it does not, even when upstream requires
     * it. For an issuer whose server has none: the whole request then travels in the browser's
     * address, against the ARF (grnetlab/docs/adr/0010-*).
     */
    data object IfSupported : PushedRequestsChoice
}

/**
 * Whether the issuer has to encrypt the answer that carries the document (OpenID4VCI 1.0, sections
 * 8.2 and 10), on top of the https connection it travels in.
 */
sealed interface ResponseEncryptionChoice {
    /** Upstream's setting for its own issuers. */
    data object Inherit : ResponseEncryptionChoice

    /**
     * Encrypted where the issuer offers it with an algorithm the wallet has, and under https alone
     * where it does not, even when upstream requires it. For an issuer that offers none: the wallet
     * otherwise stops before the user signs in there (grnetlab/docs/adr/0010-*).
     */
    data object IfSupported : ResponseEncryptionChoice
}

/** The wallet provider the wallet registers with. */
sealed interface WalletProviderHostChoice {
    /** Upstream's host for this build. */
    data object Inherit : WalletProviderHostChoice

    /**
     * Another wallet provider, at [host]: its address, with a path if it has one, as upstream's
     * setting. Upstream puts its own paths right after it, so one that ends in a slash, or is no
     * plain https address, is refused here and not by the server.
     */
    data class Replace(val host: String) : WalletProviderHostChoice {
        init {
            require(ADDRESS.matches(host)) {
                "A wallet provider's address is https, without a slash at its end, a query or a fragment, not: [$host]"
            }
        }

        private companion object {
            val ADDRESS = Regex("""https://[^\s/?#]+(/[^\s/?#]+)*""")
        }
    }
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

/** Whom the wallet trusts: issuers, verifiers and those who certify them. */
sealed interface TrustChoice {
    /** Upstream's trust for this build: the EU's test lists. */
    data object Inherit : TrustChoice

    /** [settings] and nobody else; nothing of upstream's trust is left (grnetlab/docs/adr/0010-*). */
    data class Replace(val settings: TrustSettings) : TrustChoice
}

/**
 * How often the wallet may present one PID credential when its issuer does not say. An issuer whose
 * metadata states a reuse policy that this wallet supports decides for itself, under every profile.
 */
sealed interface PidUseChoice {
    /** As upstream: once each, so it asks for a batch and for more when few are left. */
    data object Inherit : PidUseChoice

    /**
     * As often as needed, as upstream treats every other document. For an issuer that gives one PID
     * credential at a time, which would be used up by the first presentation. Verifiers can then
     * recognise the user by it, so this is for test identities.
     */
    data object Reusable : PidUseChoice
}

/**
 * The platform's own profiles, in every build. The app's wiring point joins them with the pilots'
 * into this build's ProfileCatalog.
 */
object BuiltInProfiles {
    /** Upstream's demo configuration, unchanged. */
    val UPSTREAM_DEMO = Profile(id = ProfileId("upstream-demo"), name = "Upstream demo")

    /**
     * Upstream's dev servers in the demo build: the addresses in which upstream's dev flavour
     * differs from its demo flavour (`AppFlavor.DEV` in upstream's `WalletCoreConfigImpl` and
     * `RQESConfigImpl`, both watched in upstream-paths.toml).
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

    /** All of them, in the order the screens show them. */
    val ALL: List<Profile> = listOf(UPSTREAM_DEMO, UPSTREAM_DEV)
}
