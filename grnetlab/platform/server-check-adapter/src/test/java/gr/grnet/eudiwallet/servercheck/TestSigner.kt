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

import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.ECDSASigner
import com.nimbusds.jose.util.Base64
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import gr.grnet.eudiwallet.trust.CaCertificate
import org.json.JSONObject
import org.multipaz.asn1.ASN1Integer
import org.multipaz.crypto.AsymmetricKey
import org.multipaz.crypto.Crypto
import org.multipaz.crypto.EcCurve
import org.multipaz.crypto.EcPrivateKey
import org.multipaz.crypto.X500Name
import org.multipaz.crypto.X509Cert
import org.multipaz.crypto.buildX509Cert
import org.multipaz.crypto.javaPrivateKey
import org.multipaz.crypto.javaX509Certificate
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.security.interfaces.ECPrivateKey
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/** An issuer's signature under a CA, both made for one test, so no key is kept in the repository. */
internal class TestSigner private constructor(
    private val caCertificate: X509Certificate,
    private val certificate: X509Certificate,
    private val key: EcPrivateKey,
) {
    /** The CA as a profile names the ones it trusts. */
    val ca: CaCertificate
        get() {
            val der = caCertificate.encoded
            return CaCertificate(
                label = "test CA",
                pem = "-----BEGIN CERTIFICATE-----\n${Base64.encode(der)}\n-----END CERTIFICATE-----",
                sha256 = MessageDigest.getInstance("SHA-256").digest(der).joinToString(":") { "%02X".format(it) },
            )
        }

    /** [metadata] as an issuer signs it (OpenID4VCI 1.0, section 12.2.3). */
    fun sign(issuer: String, metadata: JSONObject): String {
        val claims = JSONObject(metadata.toString())
            .put("sub", issuer)
            .put("iat", Clock.System.now().epochSeconds)
        val header = JWSHeader.Builder(JWSAlgorithm.ES256)
            .type(JOSEObjectType("openidvci-issuer-metadata+jwt"))
            .x509CertChain(listOf(Base64.encode(certificate.encoded)))
            .build()
        return SignedJWT(header, JWTClaimsSet.parse(claims.toString()))
            .apply { sign(ECDSASigner(key.javaPrivateKey as ECPrivateKey)) }
            .serialize()
    }

    companion object {
        suspend fun create(): TestSigner {
            val caKey = Crypto.createEcPrivateKey(EcCurve.P256)
            val key = Crypto.createEcPrivateKey(EcCurve.P256)
            return TestSigner(
                caCertificate = certificate(key = caKey, name = "CN=Test CA", signedBy = caKey, isCa = true),
                certificate = certificate(key = key, name = "CN=Test issuer", signedBy = caKey, isCa = false),
                key = key,
            )
        }

        private suspend fun certificate(
            key: EcPrivateKey,
            name: String,
            signedBy: EcPrivateKey,
            isCa: Boolean,
        ): X509Certificate {
            val now = Clock.System.now()
            val made: X509Cert = buildX509Cert(
                publicKey = key.publicKey,
                signingKey = AsymmetricKey.anonymous(signedBy),
                serialNumber = ASN1Integer(1),
                subject = X500Name.fromName(name),
                issuer = X500Name.fromName("CN=Test CA"),
                validFrom = now - 1.days,
                validUntil = now + 1.days,
            ) {
                setBasicConstraints(ca = isCa, pathLenConstraint = null)
            }
            return made.javaX509Certificate
        }
    }
}
