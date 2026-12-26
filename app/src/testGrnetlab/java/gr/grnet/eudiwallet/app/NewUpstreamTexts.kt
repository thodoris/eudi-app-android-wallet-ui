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

package gr.grnet.eudiwallet.app

import java.io.File

/**
 * The environment variable that names the file for [NewUpstreamTexts]' list. Only the weekly
 * rehearsal onto upstream's `main` sets it (`.github/workflows/grnetlab-drift.yml`).
 */
internal const val TEXTS_REPORT = "GRNETLAB_TEXTS_REPORT"

/**
 * What follows when upstream's texts are not the ones our translations were made from (ADR-0011).
 * In a pull request and in a port it is a mistake, so no release has texts without a translation.
 * In the weekly rehearsal it is work for the next port, and nothing is wrong with the app: a list.
 */
internal object NewUpstreamTexts {

    /**
     * The [changes] that are mistakes: all of them, or none when there is a [report] to write them
     * to. The list is added at the report's end, as Markdown.
     */
    fun mistakesIn(changes: List<String>, report: File?): List<String> {
        if (report == null || changes.isEmpty()) return changes
        val lines = listOf("", "", "### Texts to translate at the next port", "") + changes.map { "- $it" }
        report.appendText(lines.joinToString("\n", postfix = "\n"))
        return emptyList()
    }
}
