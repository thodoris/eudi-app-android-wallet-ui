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

package gr.grnet.eudiwallet.demos

/**
 * A text in both languages of our screens. A demo's texts stand here, not in Android's resources, so
 * that a whole demo is read and changed in one place and none can lack a language.
 */
data class LocalText(val english: String, val greek: String) {
    init {
        require(english.isNotBlank() && greek.isNotBlank()) { "A text is missing: [$english], [$greek]" }
    }

    /** The text for a [language] as Java and Android name it; as our screens, English for any but Greek. */
    fun inLanguage(language: String): String = if (language == GREEK) greek else english

    private companion object {
        const val GREEK = "el"
    }
}
