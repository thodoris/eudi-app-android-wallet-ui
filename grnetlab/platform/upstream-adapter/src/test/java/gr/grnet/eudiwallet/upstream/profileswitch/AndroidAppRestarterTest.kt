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
import gr.grnet.eudiwallet.upstream.restart.AndroidAppRestarter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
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

    /** The log lines and the end of the process, in the order they happened. */
    private val events = mutableListOf<String>()
    private val logController = mock<LogController>().also { log ->
        doAnswer { events += "i: " + it.getArgument<() -> String>(0)() }.whenever(log).i(any())
        doAnswer { events += "e: " + it.getArgument<() -> String>(0)() }.whenever(log).e(any<() -> String>())
    }
    private val exit = { events += "exit" }

    private fun restarter(foreground: Boolean, log: LogController = logController) =
        AndroidAppRestarter(application, log, isForeground = { foreground }, exit = exit)

    private fun registerLauncher() {
        val packageManager = shadowOf(application.packageManager)
        packageManager.addActivityIfNotPresent(launcher)
        packageManager.addIntentFilterForActivity(
            launcher,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
    }

    @Test
    fun `in the foreground the app's task starts again from its launcher, logged before the process ends`() {
        registerLauncher()

        restarter(foreground = true).restart()

        val started = shadowOf(application).nextStartedActivity
        assertEquals(launcher, started.component)
        assertEquals(Intent.makeRestartActivityTask(launcher).flags, started.flags)
        assertEquals(listOf(FOREGROUND, "exit"), events)
    }

    @Test
    fun `in the background the process only ends, logged before it ends`() {
        registerLauncher()

        restarter(foreground = false).restart()

        assertNull(shadowOf(application).nextStartedActivity)
        assertEquals(listOf(BACKGROUND, "exit"), events)
    }

    @Test
    fun `in the foreground without a launcher activity the process only ends, logged before it ends`() {
        restarter(foreground = true).restart()

        assertNull(shadowOf(application).nextStartedActivity)
        assertEquals(listOf(NO_LAUNCHER, "exit"), events)
    }

    @Test
    fun `a start that fails is logged with its cause, and the process still ends`() {
        registerLauncher()
        val refusing = object : ContextWrapper(application) {
            override fun startActivity(intent: Intent) {
                throw ActivityNotFoundException("no launcher")
            }
        }
        val restarter = AndroidAppRestarter(refusing, logController, isForeground = { true }, exit = exit)

        assertThrows(ActivityNotFoundException::class.java) { restarter.restart() }
        assertEquals(3, events.size)
        assertEquals(FOREGROUND, events[0])
        assertTrue(events[1], events[1].startsWith(START_FAILED))
        assertEquals("exit", events[2])
    }

    @Test
    fun `ending the process starts nothing, logged before it ends`() {
        registerLauncher()

        restarter(foreground = true).end()

        assertNull(shadowOf(application).nextStartedActivity)
        assertEquals(listOf(END, "exit"), events)
    }

    @Test
    fun `a log that cannot be written decides nothing, the app starts again and the process ends`() {
        registerLauncher()
        val failingLog = mock<LogController>()
        doThrow(IllegalStateException("log full")).whenever(failingLog).i(any())

        restarter(foreground = true, log = failingLog).restart()
        assertEquals(launcher, shadowOf(application).nextStartedActivity.component)
        restarter(foreground = false, log = failingLog).restart()
        restarter(foreground = false, log = failingLog).end()

        assertNull(shadowOf(application).nextStartedActivity)
        assertEquals(listOf("exit", "exit", "exit"), events)
    }

    private companion object {
        const val FOREGROUND = "i: grnetlab: restart in the foreground: starting the app again from its launcher"
        const val BACKGROUND =
            "i: grnetlab: restart in the background: this process ends; the app starts when next shown"
        const val NO_LAUNCHER = "i: grnetlab: restart in the foreground, but the app has no launcher activity to start"
        const val END = "i: grnetlab: this process ends without a restart; the next start reads the disk"
        const val START_FAILED =
            "e: grnetlab: the app could not be started again: android.content.ActivityNotFoundException: no launcher"
    }
}
