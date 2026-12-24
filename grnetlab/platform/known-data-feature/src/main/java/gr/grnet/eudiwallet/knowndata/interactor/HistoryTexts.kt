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

package gr.grnet.eudiwallet.knowndata.interactor

import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.knowndata.Identity
import gr.grnet.eudiwallet.knowndata.Party
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.Recognition
import kotlinx.coroutines.CancellationException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** What the screens on the history say in the same words. */
internal class HistoryTexts(
    private val resources: ResourceProvider,
    private val logController: LogController,
) {
    val names = KnownDataNames(resources)

    fun party(name: String?): String = name ?: resources.getString(R.string.grnetlab_known_data_unknown)

    /** Set when the party has a name that may not be its own. */
    fun warning(party: Party): String? =
        if (party.identity == Identity.UNVERIFIED && party.name != null) {
            resources.getString(R.string.grnetlab_known_data_not_verified)
        } else {
            null
        }

    fun recognition(recognition: Recognition): String = resources.getString(
        when (recognition) {
            Recognition.YES -> R.string.grnetlab_known_data_recognition_yes
            Recognition.POSSIBLY -> R.string.grnetlab_known_data_recognition_possibly
        },
    )

    fun date(time: LocalDateTime): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(resources.getLocale()).format(time)

    fun dateTime(time: LocalDateTime): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(resources.getLocale())
            .format(time)

    /** What to show when the history could not be read; the log gets the cause. */
    fun readFailure(error: Throwable): String {
        if (error is CancellationException) throw error
        logController.e { "grnetlab: the history could not be read: ${error.stackTraceToString()}" }
        return "${resources.genericErrorMessage()} (${error::class.simpleName}: ${error.message})"
    }
}
