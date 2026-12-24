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

import android.app.Application
import android.app.LocaleManager
import android.os.LocaleList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

/** The app's own locale config is given here: the test library does not read it from the manifest. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class AndroidAppLocalesTest {
    private val application = RuntimeEnvironment.getApplication()
    private val manager = application.getSystemService(LocaleManager::class.java)
    private val greek = Locale.forLanguageTag("el")

    private fun locales(config: LocaleList? = null) = AndroidAppLocales(application) { config }

    @Test
    fun `the languages are the locale config's, and none without one`() {
        assertEquals(
            setOf(Locale.ENGLISH, greek),
            locales(LocaleList.forLanguageTags("en,el")).translated().toSet(),
        )
        assertEquals(emptyList<Locale>(), locales(config = null).translated())
    }

    @Test
    fun `an app without a language of its own follows the phone's`() {
        assertNull(locales().chosen())
    }

    @Test
    fun `the language chosen is the one Android keeps for the app`() {
        locales().choose(greek)

        assertEquals("el", manager.applicationLocales.toLanguageTags())
        assertEquals(greek, locales().chosen())
    }

    @Test
    fun `choosing the phone's language leaves the app none of its own`() {
        locales().choose(greek)

        locales().choose(null)

        assertEquals(LocaleList.getEmptyLocaleList(), manager.applicationLocales)
        assertNull(locales().chosen())
    }
}
