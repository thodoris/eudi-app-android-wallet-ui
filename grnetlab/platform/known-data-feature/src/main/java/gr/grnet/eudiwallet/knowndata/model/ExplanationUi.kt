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

package gr.grnet.eudiwallet.knowndata.model

/** One request for data in the list. */
data class RequestRowUi(
    val requestId: String,
    val name: String,
    /** When it was, and what became of it. */
    val summary: String,
    /** Set when the name may not be its own. */
    val warning: String?,
)

/** One request for data, in plain words. */
data class ExplanationUi(
    val requestId: String,
    /** Who asked. */
    val name: String,
    /** What happened, in one or two sentences. */
    val outcome: String,
    val sections: List<ExplanationSectionUi>,
)

/** A part of the explanation: the [items] it is about, then the [text] on them. */
data class ExplanationSectionUi(
    val title: String,
    val items: List<String> = emptyList(),
    val text: String? = null,
    /** Whether the text is a warning. */
    val isWarning: Boolean = false,
)
