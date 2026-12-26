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

import eu.europa.ec.corelogic.extension.toUntrustedIssuerReasonOrNull
import eu.europa.ec.corelogic.model.UntrustedIssuerReasonDomain
import eu.europa.ec.eudi.openid4vci.CredentialIssuanceError.ResponseEncryptionError
import eu.europa.ec.eudi.openid4vci.CredentialOfferRequestError
import eu.europa.ec.eudi.openid4vci.CredentialOfferRequestException
import java.io.IOException
import javax.net.ssl.SSLException

/**
 * What [error] says about the server, told by its type and never by its text. A server that answers
 * with an error (404, 5xx) is neither gone nor refused, so an error that is not known here says only that
 * the check could not tell. Any other answer without signed data, such as a page that says "back soon", is
 * one the wallet refuses: wallet-core does not tell it from an issuer that signs nothing.
 */
internal fun verdictOf(error: Throwable, trustIsDownloaded: Boolean): Verdict {
    val causes = error.withCauses().toList()
    return when {
        error.toUntrustedIssuerReasonOrNull() == UntrustedIssuerReasonDomain.REGISTRATION_CERTIFICATE ->
            Verdict.DoesNotFit(Misfit.REGISTRATION)

        error.toUntrustedIssuerReasonOrNull() == UntrustedIssuerReasonDomain.ACCESS_CERTIFICATE ->
            if (trustIsDownloaded) {
                Verdict.CouldNotTell(detail = causes.wording(), reason = Misfit.TRUST)
            } else {
                Verdict.DoesNotFit(Misfit.TRUST)
            }

        causes.any { it is ResponseEncryptionError.ResponseEncryptionRequiredByWalletButNotSupportedByIssuer } ->
            Verdict.DoesNotFit(Misfit.PLAIN_ANSWERS)

        // Often an expired certificate of its website, which "check the network" would hide.
        causes.any { it is SSLException } -> Verdict.CouldNotTell(causes.wording())

        causes.any { it is IOException } -> Verdict.NoAnswer

        else -> Verdict.CouldNotTell(causes.wording())
    }
}

/** The last cause that says something, which is the one nearest to what happened. */
private fun List<Throwable>.wording(): String =
    mapNotNull { it.message }.lastOrNull { it.isNotBlank() } ?: last().javaClass.simpleName

private fun Throwable.withCauses(): Sequence<Throwable> =
    generateSequence(this) { it.next() }.take(MAX_CAUSES)

/** The offer's error keeps what happened in a property, not in its cause. */
private fun Throwable.next(): Throwable? = when (val error = (this as? CredentialOfferRequestException)?.error) {
    is CredentialOfferRequestError.UnableToResolveCredentialIssuerMetadata -> error.reason
    is CredentialOfferRequestError.UnableToResolveAuthorizationServerMetadata -> error.reason
    else -> cause
}

/** An end for causes that go round in a circle. */
private const val MAX_CAUSES = 20
