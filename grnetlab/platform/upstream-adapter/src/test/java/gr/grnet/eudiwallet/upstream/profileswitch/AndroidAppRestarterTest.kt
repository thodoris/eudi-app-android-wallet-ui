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

package gr.grnet.eudiwallet.upstream.profileswitch

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class AndroidAppRestarterTest {
    private val application = RuntimeEnvironment.getApplication()
    private val launcher = ComponentName(application, "gr.grnet.test.LauncherActivity")
    private var exits = 0

    private fun restarter(foreground: Boolean) =
        AndroidAppRestarter(application, isForeground = { foreground }, exit = { exits++ })

    private fun registerLauncher() {
        val packageManager = shadowOf(application.packageManager)
        packageManager.addActivityIfNotPresent(launcher)
        packageManager.addIntentFilterForActivity(
            launcher,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
    }

    @Test
    fun `in the foreground the app's task starts again from its launcher, then the process ends`() {
        registerLauncher()

        restarter(foreground = true).restart()

        val started = shadowOf(application).nextStartedActivity
        assertEquals(launcher, started.component)
        assertEquals(Intent.makeRestartActivityTask(launcher).flags, started.flags)
        assertEquals(1, exits)
    }

    @Test
    fun `in the background the process only ends`() {
        registerLauncher()

        restarter(foreground = false).restart()

        assertNull(shadowOf(application).nextStartedActivity)
        assertEquals(1, exits)
    }

    @Test
    fun `the process ends even when the app cannot be started again`() {
        registerLauncher()
        val refusing = object : ContextWrapper(application) {
            override fun startActivity(intent: Intent) {
                throw ActivityNotFoundException("no launcher")
            }
        }
        val restarter = AndroidAppRestarter(refusing, isForeground = { true }, exit = { exits++ })

        assertThrows(ActivityNotFoundException::class.java) { restarter.restart() }
        assertEquals(1, exits)
    }

    @Test
    fun `ending the process starts nothing`() {
        registerLauncher()

        restarter(foreground = true).end()

        assertNull(shadowOf(application).nextStartedActivity)
        assertEquals(1, exits)
    }
}
