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

package gr.grnet.eudiwallet.demos.adapter

import eu.europa.ec.corelogic.controller.WalletCoreDocumentsController
import eu.europa.ec.eudi.sdjwt.vc.ClaimPathElement
import eu.europa.ec.eudi.wallet.document.IssuedDocument
import eu.europa.ec.eudi.wallet.document.format.DocumentData
import eu.europa.ec.eudi.wallet.document.format.DocumentFormat
import eu.europa.ec.eudi.wallet.document.format.MsoMdocClaim
import eu.europa.ec.eudi.wallet.document.format.MsoMdocData
import eu.europa.ec.eudi.wallet.document.format.MsoMdocFormat
import eu.europa.ec.eudi.wallet.document.format.SdJwtVcClaim
import eu.europa.ec.eudi.wallet.document.format.SdJwtVcData
import eu.europa.ec.eudi.wallet.document.format.SdJwtVcFormat
import gr.grnet.eudiwallet.demos.WalletDocument
import gr.grnet.eudiwallet.demos.WalletNow
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.ProfileId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.multipaz.credential.SecureAreaBoundCredential

class WalletStateImplTest {
    private val controller = mock<WalletCoreDocumentsController>()
    private val state = WalletStateImpl(ActiveProfile.Unknown(ProfileId("one")), controller)

    private suspend fun document(
        id: String,
        format: DocumentFormat,
        data: DocumentData = mdoc(),
        hasCredential: Boolean = true,
        isRevoked: Boolean = false,
    ): IssuedDocument {
        val credential = if (hasCredential) mock<SecureAreaBoundCredential>() else null
        val document = mock<IssuedDocument>()
        whenever(document.id).thenReturn(id)
        whenever(document.format).thenReturn(format)
        whenever(document.data).thenReturn(data)
        whenever(document.findCredential()).thenReturn(credential)
        whenever(controller.isDocumentRevoked(id)).thenReturn(isRevoked)
        return document
    }

    private fun mdoc(vararg names: String): DocumentData {
        val claims = names.map { name ->
            mock<MsoMdocClaim>().also { whenever(it.dataElementName).thenReturn(name) }
        }
        return mock<MsoMdocData>().also { whenever(it.claims).thenReturn(claims) }
    }

    private fun sdJwtVc(vararg names: String): DocumentData {
        val claims = names.map { name ->
            mock<SdJwtVcClaim>().also { whenever(it.pathElement).thenReturn(ClaimPathElement.Claim(name)) }
        }
        return mock<SdJwtVcData>().also { whenever(it.claims).thenReturn(claims) }
    }

    private suspend fun read(vararg documents: IssuedDocument): WalletNow {
        whenever(controller.getAllIssuedDocuments()).thenReturn(documents.toList())
        return state.read()
    }

    @Test
    fun `the open profile and its documents are read, in both formats, with the names of their details`() = runTest {
        assertEquals(
            WalletNow(
                profile = ProfileId("one"),
                documents = listOf(
                    WalletDocument("licence", setOf("family_name", "age_over_18")),
                    WalletDocument("urn:id", setOf("family_name")),
                ),
            ),
            read(
                document("a", MsoMdocFormat("licence"), mdoc("family_name", "age_over_18")),
                document("b", SdJwtVcFormat("urn:id"), sdJwtVc("family_name")),
            ),
        )
    }

    @Test
    fun `a document that cannot be shown now does not count`() = runTest {
        assertEquals(
            WalletNow(profile = ProfileId("one"), documents = emptyList()),
            read(
                document("expired or used up", MsoMdocFormat("licence"), hasCredential = false),
                document("revoked", SdJwtVcFormat("urn:id"), isRevoked = true),
            ),
        )
    }

    @Test
    fun `a wallet without documents has none`() = runTest {
        assertEquals(WalletNow(profile = ProfileId("one"), documents = emptyList()), read())
    }
}
