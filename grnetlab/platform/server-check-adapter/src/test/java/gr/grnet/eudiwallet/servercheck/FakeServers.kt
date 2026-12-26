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

import com.nimbusds.jose.JWEAlgorithm
import com.nimbusds.jose.jwk.Curve
import com.nimbusds.jose.jwk.KeyUse
import com.nimbusds.jose.jwk.gen.ECKeyGenerator
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.awaitCancellation
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

/** What a server of the tests answers with. */
internal sealed interface Reply {
    data class Body(val text: String, val type: ContentType = ContentType.Application.Json) : Reply
    data class Status(val code: HttpStatusCode) : Reply
    data class Broken(val error: IOException) : Reply
    data object Never : Reply
}

/** The network of the tests: [replies] by address; any other address is not found. */
internal class FakeNetwork(private val replies: Map<String, Reply>) {
    val asked = CopyOnWriteArrayList<String>()

    /** One client for all, made as the app makes its own, so that closing it for good would show. */
    val client = HttpClient(MockEngine) {
        engine {
            addHandler { request ->
                val address = request.url.toString()
                asked += address
                when (val reply = replies[address] ?: Reply.Status(HttpStatusCode.NotFound)) {
                    is Reply.Body -> respond(
                        content = reply.text,
                        headers = headersOf(HttpHeaders.ContentType, "${reply.type}"),
                    )
                    is Reply.Status -> respond("", reply.code)
                    is Reply.Broken -> throw reply.error
                    Reply.Never -> awaitCancellation()
                }
            }
        }
    }
}

/** An issuer that is also its own sign-in server, with the data that live test issuers show. */
internal class FakeIssuer(
    val url: String,
    private val encrypts: Boolean = true,
    private val takesPushedRequests: Boolean = true,
    private val signInMethods: List<String> = listOf("attest_jwt_client_auth"),
    private val attestationAlgorithms: List<String> = listOf("ES256"),
    private val proofAlgorithms: List<String> = attestationAlgorithms,
) {
    val metadataAddress = "$url/.well-known/openid-credential-issuer"
    val serverAddress = "$url/.well-known/oauth-authorization-server"

    fun replies(signer: TestSigner): Map<String, Reply> = mapOf(
        metadataAddress to Reply.Body(signer.sign(url, metadata()), ContentType.parse("application/jwt")),
        serverAddress to Reply.Body(server().toString()),
    )

    /** The same, unsigned, for the library alone. */
    fun plainReplies(): Map<String, Reply> = mapOf(
        metadataAddress to Reply.Body(metadata().toString()),
        serverAddress to Reply.Body(server().toString()),
    )

    private fun metadata(): JSONObject = JSONObject()
        .put("credential_issuer", url)
        .put("credential_endpoint", "$url/credential")
        .put("credential_configurations_supported", JSONObject().put("pid", pid()))
        .apply {
            if (encrypts) {
                put(
                    "credential_response_encryption",
                    JSONObject()
                        .put("alg_values_supported", JSONArray(listOf("ECDH-ES")))
                        .put("enc_values_supported", JSONArray(listOf("A256GCM")))
                        .put("encryption_required", false),
                )
                put(
                    "credential_request_encryption",
                    JSONObject()
                        .put("jwks", JSONObject().put("keys", JSONArray().put(encryptionKey())))
                        .put("enc_values_supported", JSONArray(listOf("A256GCM")))
                        .put("encryption_required", false),
                )
            }
        }

    private fun pid(): JSONObject = JSONObject()
        .put("format", "mso_mdoc")
        .put("doctype", "eu.europa.ec.eudi.pid.1")
        .put("scope", "pid")
        .put("cryptographic_binding_methods_supported", JSONArray(listOf("cose_key")))
        .put("credential_signing_alg_values_supported", JSONArray(listOf(-7)))
        .put(
            "proof_types_supported",
            JSONObject().put(
                "jwt",
                JSONObject().put("proof_signing_alg_values_supported", JSONArray(listOf("ES256"))),
            ),
        )

    private fun server(): JSONObject = JSONObject()
        .put("issuer", url)
        .put("authorization_endpoint", "$url/authorize")
        .put("token_endpoint", "$url/token")
        .put("response_types_supported", JSONArray(listOf("code")))
        .put("code_challenge_methods_supported", JSONArray(listOf("S256")))
        .put("token_endpoint_auth_methods_supported", JSONArray(signInMethods))
        .put("client_attestation_signing_alg_values_supported", JSONArray(attestationAlgorithms))
        .put("client_attestation_pop_signing_alg_values_supported", JSONArray(proofAlgorithms))
        .put("dpop_signing_alg_values_supported", JSONArray(listOf("ES256")))
        .apply { if (takesPushedRequests) put("pushed_authorization_request_endpoint", "$url/par") }

    private fun encryptionKey(): JSONObject = JSONObject(
        ECKeyGenerator(Curve.P_256)
            .keyUse(KeyUse.ENCRYPTION)
            .algorithm(JWEAlgorithm.ECDH_ES)
            .keyID("test")
            .generate()
            .toPublicJWK()
            .toJSONString(),
    )
}
