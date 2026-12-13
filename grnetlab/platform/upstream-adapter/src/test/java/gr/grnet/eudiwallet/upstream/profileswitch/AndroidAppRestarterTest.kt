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
import eu.europa.ec.businesslogic.controller.log.LogController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class AndroidAppRestarterTest {
    private val application = RuntimeEnvironment.getApplication()
    private val launcher = ComponentName(application, "gr.grnet.test.LauncherActivity")
    private val logController = mock<LogController>()
    private var exits = 0

    private fun restarter(foreground: Boolean) =
        AndroidAppRestarter(application, logController, isForeground = { foreground }, exit = { exits++ })

    private fun registerLauncher() {
        val packageManager = shadowOf(application.packageManager)
        packageManager.addActivityIfNotPresent(launcher)
        packageManager.addIntentFilterForActivity(
            launcher,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
    }

    /** The one line the restarter logged: which way the process ended. */
    private fun loggedLine(): String {
        val line = argumentCaptor<() -> String>()
        verify(logController).i(line.capture())
        return line.firstValue()
    }

    @Test
    fun `in the foreground the app's task starts again from its launcher, then the process ends`() {
        registerLauncher()

        restarter(foreground = true).restart()

        val started = shadowOf(application).nextStartedActivity
        assertEquals(launcher, started.component)
        assertEquals(Intent.makeRestartActivityTask(launcher).flags, started.flags)
        assertEquals(1, exits)
        assertEquals("grnetlab: restart in the foreground: the app starts again from its launcher", loggedLine())
    }

    @Test
    fun `in the background the process only ends, and the log says so`() {
        registerLauncher()

        restarter(foreground = false).restart()

        assertNull(shadowOf(application).nextStartedActivity)
        assertEquals(1, exits)
        assertEquals(
            "grnetlab: restart in the background: this process ends; the app starts when opened",
            loggedLine(),
        )
    }

    @Test
    fun `in the foreground without a launcher activity the process only ends, and the log says so`() {
        restarter(foreground = true).restart()

        assertNull(shadowOf(application).nextStartedActivity)
        assertEquals(1, exits)
        assertEquals(
            "grnetlab: restart in the foreground, but the app has no launcher activity to start",
            loggedLine(),
        )
    }

    @Test
    fun `the process ends even when the app cannot be started again`() {
        registerLauncher()
        val refusing = object : ContextWrapper(application) {
            override fun startActivity(intent: Intent) {
                throw ActivityNotFoundException("no launcher")
            }
        }
        val restarter = AndroidAppRestarter(refusing, logController, isForeground = { true }, exit = { exits++ })

        assertThrows(ActivityNotFoundException::class.java) { restarter.restart() }
        assertEquals(1, exits)
        assertEquals("grnetlab: restart in the foreground: the app starts again from its launcher", loggedLine())
    }

    @Test
    fun `ending the process starts nothing, and the log says so`() {
        registerLauncher()

        restarter(foreground = true).end()

        assertNull(shadowOf(application).nextStartedActivity)
        assertEquals(1, exits)
        assertEquals("grnetlab: this process ends without a restart; the next start reads the disk", loggedLine())
    }

    @Test
    fun `the process ends even when the log cannot be written`() {
        val failingLog = mock<LogController>()
        doThrow(IllegalStateException("log full")).whenever(failingLog).i(any())

        listOf<AppRestarter.() -> Unit>({ restart() }, { end() }).forEach { leave ->
            val restarter = AndroidAppRestarter(application, failingLog, isForeground = { false }, exit = { exits++ })
            assertThrows(IllegalStateException::class.java) { restarter.leave() }
        }
        assertEquals(2, exits)
    }
}
