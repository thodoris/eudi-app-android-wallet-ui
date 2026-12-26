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

import eu.europa.ec.eudi.wallet.issue.openid4vci.Offer
import eu.europa.ec.eudi.wallet.issue.openid4vci.OfferResult
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.Executor
import kotlin.coroutines.resume

/**
 * Reads an offer of [issuer]'s first document type that the wallet writes itself, as if its QR code
 * had been scanned. wallet-core then checks the issuer's signed data, its sign-in server, encryption
 * and DPoP against this manager's settings. It makes no key and sends no request to sign in.
 */
internal suspend fun OpenId4VciManager.readOwnOffer(issuer: String): Offer {
    val types = getIssuerMetadata(issuer).getOrThrow().credentialConfigurationsSupported.keys
    val type = checkNotNull(types.firstOrNull()) { "$issuer offers no documents" }
    return readOffer(offerOf(issuer, type.value))
}

private suspend fun OpenId4VciManager.readOffer(uri: String): Offer {
    val result = suspendCancellableCoroutine<OfferResult> { waiting ->
        // On the thread the answer comes on. An answer after the check has ended is dropped.
        resolveDocumentOffer(uri, Executor { it.run() }) { waiting.resume(it) }
    }
    return when (result) {
        is OfferResult.Success -> result.offer
        is OfferResult.Failure -> throw result.cause
    }
}

/** By value (OpenID4VCI 1.0, section 4.1). Only with this grant does the library look for a sign-in page. */
internal fun offerOf(issuer: String, type: String): String {
    val offer = JSONObject()
        .put("credential_issuer", issuer)
        .put("credential_configuration_ids", JSONArray().put(type))
        .put("grants", JSONObject().put("authorization_code", JSONObject()))
    return "openid-credential-offer://?credential_offer=" + URLEncoder.encode(offer.toString(), "UTF-8")
}
