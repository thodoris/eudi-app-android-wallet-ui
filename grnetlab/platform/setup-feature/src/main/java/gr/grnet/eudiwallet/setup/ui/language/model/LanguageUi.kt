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

package gr.grnet.eudiwallet.setup.ui.language.model

import java.util.Locale

/** One choice on the language screen; without a [locale], the phone's language. */
data class LanguageUi(
    val locale: Locale?,
    val name: String,
    val isActive: Boolean,
)

/** The language's name in itself, as someone who reads only that language looks for it. */
internal val Locale.ownName: String
    get() = getDisplayName(this).replaceFirstChar { it.titlecase(this) }
