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

package gr.grnet.eudiwallet.notices

import kotlin.test.Test
import kotlin.test.assertEquals

class StatusNoticeTest {
    private val every = DocumentBlock.entries + null

    @Test
    fun `a document that becomes blocked is told with the reason, whatever it was before`() {
        val told = mapOf(
            DocumentBlock.REVOKED to StatusNews.REVOKED,
            DocumentBlock.SUSPENDED to StatusNews.SUSPENDED,
            DocumentBlock.UNRECOGNISED to StatusNews.UNRECOGNISED,
        )

        told.forEach { (after, news) ->
            (every - after).forEach { before ->
                assertEquals(NoticeStep.Tell(news), noticeStep(before, after, isInWallet = true), "$before to $after")
            }
        }
    }

    @Test
    fun `a blocked document that can be used again is told`() {
        DocumentBlock.entries.forEach { before ->
            assertEquals(NoticeStep.Tell(StatusNews.WORKS_AGAIN), noticeStep(before, null, isInWallet = true))
        }
    }

    @Test
    fun `what did not change is not told`() {
        every.forEach { same -> assertEquals(NoticeStep.Unchanged, noticeStep(same, same, isInWallet = true)) }
    }

    /** Also without a record: "works again" leaves none, and its notice must go with the document. */
    @Test
    fun `a document that is gone takes its notice with it and is never told`() {
        every.forEach { before ->
            every.forEach { after ->
                assertEquals(NoticeStep.Remove, noticeStep(before, after, isInWallet = false), "$before to $after")
            }
        }
    }
}
