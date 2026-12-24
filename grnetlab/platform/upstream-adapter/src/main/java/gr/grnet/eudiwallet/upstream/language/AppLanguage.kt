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

package gr.grnet.eudiwallet.upstream.language

import eu.europa.ec.businesslogic.controller.log.LogController
import gr.grnet.eudiwallet.upstream.profileswitch.AppRestarter
import gr.grnet.eudiwallet.upstream.profileswitch.BestEffort
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How a change of language ended, as far as its caller sees it. */
sealed interface LanguageOutcome {
    /** Android has the new language and the app restarts: this process ends. */
    data object Restarting : LanguageOutcome

    /** Android refused the new language: nothing was changed. */
    data class Failed(val message: String) : LanguageOutcome
}

/** The app's own language, apart from the phone's. */
interface AppLanguage {
    /** The languages the app has texts in, in a fixed order; none before Android 13. */
    fun translated(): List<Locale>

    /** The one of [translated] chosen for the app; null when it follows the phone's language. */
    fun chosen(): Locale?

    /**
     * Changes the app's language to [locale], or with null to the phone's, and restarts the app,
     * which starts locked. It runs in a scope of its own: the caller's cancel ends only its wait.
     */
    suspend fun change(locale: Locale?): LanguageOutcome
}

/**
 * Android alone would only make the open activity again. Upstream's screens read many of their
 * texts once, into view models that outlive it, so parts of them would stay in the old language;
 * a new process has none (grnetlab/docs/adr/0014-*).
 *
 * Before the restart, as before a profile switch's, [stopBackgroundWork] (upstream's own) waits up
 * to [workWait] for a renewal of a document that is running.
 */
class AppLanguageImpl(
    private val locales: AppLocales,
    private val stopBackgroundWork: suspend () -> Boolean,
    private val restarter: AppRestarter,
    private val logController: LogController,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val workWait: Duration = 5.seconds,
) : AppLanguage {
    override fun translated(): List<Locale> = locales.translated().sortedBy { it.toLanguageTag() }

    /** By language alone: Android's own setting may add a region to the one chosen there. */
    override fun chosen(): Locale? = locales.chosen()?.let { chosen ->
        locales.translated().find { it.language == chosen.language }
    }

    override suspend fun change(locale: Locale?): LanguageOutcome = scope.async(dispatcher) {
        val name = locale?.toLanguageTag() ?: "the phone's"
        runCatching { locales.choose(locale) }.fold(
            onSuccess = {
                BestEffort(logController).run("the background work did not stop", workWait) { stopBackgroundWork() }
                logController.i { "grnetlab: the app's language is now $name; the app restarts" }
                restarter.restart()
                LanguageOutcome.Restarting
            },
            onFailure = { error ->
                logController.e { "grnetlab: the language $name was refused: ${error.stackTraceToString()}" }
                LanguageOutcome.Failed("${error::class.simpleName}: ${error.message}")
            },
        )
    }.await()
}
