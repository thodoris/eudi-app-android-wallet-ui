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

package gr.grnet.eudiwallet.trust.adapter

import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.statium.DocumentStatusResolverConfigBuilder
import eu.europa.ec.eudi.wallet.trust.EtsiTrustConfigBuilder
import eu.europa.ec.eudi.wallet.trust.IssuerTrustConfigBuilder
import eu.europa.ec.eudi.wallet.trust.ReaderAuthenticationConfigBuilder
import eu.europa.ec.eudi.wallet.trust.StatusListTrustConfigBuilder
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * wallet-core's trust settings, as reviewed for [trustOnly] with wallet-core 2.0.0. A setting that a
 * later version adds under a new name fails here: decide whether it is a way to trust somebody that
 * [trustOnly] must replace, then add it here.
 */
class WalletCoreTrustApiTest {
    /** The names of the class's own public methods, without getters and without what Kotlin adds to names. */
    private fun settersOf(type: Class<*>): Set<String> = type.declaredMethods
        .filter { Modifier.isPublic(it.modifiers) && '$' !in it.name }
        .map { it.name.substringBefore('-') }
        .filterNot { it.startsWith("get") }
        .toSortedSet()

    @Test
    fun `the configuration's methods are the reviewed ones`() {
        val reviewed = listOf(
            "configureCrlSource",
            "configureDCAPI",
            "configureDocumentKeyCreation",
            "configureDocumentManager",
            "configureDocumentStatusResolver",
            "configureEtsiTrust",
            "configureIssuerRegistrationEvaluator",
            "configureIssuerRegistrationPolicy",
            "configureIssuerRegistrationTrust",
            "configureIssuerTrust",
            "configureLogging",
            "configureOpenId4Vci",
            "configureOpenId4Vp",
            "configureProximityPresentation",
            "configureReaderAuthPolicy",
            "configureReaderAuthentication",
            "configureReaderTrustStore",
            "configureWrpRegistrationEvaluator",
            "configureWrpRegistrationPolicy",
            "configureWrpRegistrationTrust",
            "configureZkp",
        )

        val found = settersOf(EudiWalletConfig::class.java).filter { it.startsWith("configure") }
        assertEquals(reviewed, found)
    }

    @Test
    fun `the trust builders' methods are the reviewed ones`() {
        val reviewed = mapOf(
            EtsiTrustConfigBuilder::class to listOf(
                "cacheTtl",
                "classifications",
                "fileCacheExpiration",
                "jwtSignatureVerifier",
                "loteConstraints",
                "loteLocations",
                "loteSignerTrustAnchors",
                "pkixRevocationPolicy",
                "relaxCertificateProfiles",
                "relaxPkixRevocation",
            ),
            IssuerTrustConfigBuilder::class to listOf(
                "classifications",
                "credentialTrustVerifier",
                "doNotVerify",
                "ignoreSignedMetadata",
                "policy",
                "preferSignedMetadata",
                "requireSignedMetadata",
                "trustSource",
            ),
            StatusListTrustConfigBuilder::class to listOf("classifications", "policy", "trustSource"),
            DocumentStatusResolverConfigBuilder::class to listOf("clockSkew", "configureTrust"),
            ReaderAuthenticationConfigBuilder::class to listOf(
                "alwaysRequire",
                "doNotEnforce",
                "enforceIfPresent",
                "revocationCheckTimeout",
                "revocationPolicy",
                "trustSource",
                "trustedCertificates",
            ),
        )

        reviewed.forEach { (type, names) ->
            assertEquals(type.simpleName, names, settersOf(type.java).toList())
        }
    }
}
