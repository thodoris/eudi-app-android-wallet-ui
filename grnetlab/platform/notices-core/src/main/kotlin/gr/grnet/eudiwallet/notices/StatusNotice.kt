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

/** Why a document cannot be used, as its issuer's status says; a document without one can be used. */
enum class DocumentBlock {
    REVOKED,
    SUSPENDED,

    /** A status that the wallet does not know. */
    UNRECOGNISED,
}

/** What a notice says about a document. */
enum class StatusNews {
    REVOKED,
    SUSPENDED,
    UNRECOGNISED,
    WORKS_AGAIN,
}

/** One notice: the document it is about and what is new. */
data class StatusNotice(
    val documentId: String,
    val documentName: String,
    val news: StatusNews,
)

/** What to do about a document's notice when its recorded status is written. */
sealed interface NoticeStep {
    data class Tell(val news: StatusNews) : NoticeStep

    /** The document is gone, so what an earlier notice says of it is no longer true. */
    data object Remove : NoticeStep

    data object Unchanged : NoticeStep
}

/** [before] and [after]: what blocks the document as recorded until now and from now on, null for nothing. */
fun noticeStep(before: DocumentBlock?, after: DocumentBlock?, isInWallet: Boolean): NoticeStep = when {
    !isInWallet -> NoticeStep.Remove
    before == after -> NoticeStep.Unchanged
    else -> NoticeStep.Tell(
        when (after) {
            DocumentBlock.REVOKED -> StatusNews.REVOKED
            DocumentBlock.SUSPENDED -> StatusNews.SUSPENDED
            DocumentBlock.UNRECOGNISED -> StatusNews.UNRECOGNISED
            null -> StatusNews.WORKS_AGAIN
        },
    )
}
