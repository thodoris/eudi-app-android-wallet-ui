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

import android.app.LocaleConfig
import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/** The language Android keeps for this app, the one its "App languages" setting shows and changes. */
interface AppLocales {
    /** The languages the app has texts in; none where Android keeps no language per app. */
    fun translated(): List<Locale>

    /** The language chosen for the app; null when it follows the phone's. */
    fun chosen(): Locale?

    /** Chooses [locale] for the app, or with null the phone's; Android has it when this returns. */
    fun choose(locale: Locale?)
}

/**
 * Android 13 and later. The languages are those of the app's locale config, so this list and
 * Android's own are one. That file's order is lost in Android's reader. It is read once: it does not
 * change while the app runs.
 */
class AndroidAppLocales(
    private val context: Context,
    private val localeConfig: () -> LocaleList? = { localeConfigOf(context) },
) : AppLocales {
    private val languages by lazy { localeConfig().toLocales() }

    override fun translated(): List<Locale> = languages

    override fun chosen(): Locale? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.toLocales().firstOrNull()
        } else {
            null
        }

    override fun choose(locale: Locale?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                if (locale == null) LocaleList.getEmptyLocaleList() else LocaleList(locale)
        } else {
            error("Android keeps a language per app from version 13 on")
        }
    }
}

private fun localeConfigOf(context: Context): LocaleList? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) LocaleConfig(context).supportedLocales else null

private fun LocaleList?.toLocales(): List<Locale> = if (this == null) emptyList() else List(size()) { get(it) }
