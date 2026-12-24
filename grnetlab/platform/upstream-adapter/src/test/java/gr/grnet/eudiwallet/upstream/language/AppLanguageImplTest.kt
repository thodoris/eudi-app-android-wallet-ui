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

import gr.grnet.eudiwallet.upstream.profileswitch.AppRestarter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.mock
import java.util.Locale
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class AppLanguageImplTest {
    private val greek = Locale.forLanguageTag("el")

    /** What happened, in order. */
    private val events = mutableListOf<String>()

    private val locales = object : AppLocales {
        var chosen: Locale? = null
        var refusal: String? = null

        override fun translated(): List<Locale> = listOf(Locale.ENGLISH, greek)

        override fun chosen(): Locale? = chosen

        override fun choose(locale: Locale?) {
            refusal?.let { error(it) }
            events += "choose ${locale?.toLanguageTag()}"
        }
    }

    /** Upstream's stop: true once the work has ended. */
    private var stopWork: suspend () -> Boolean = { true }

    private fun TestScope.language() = AppLanguageImpl(
        locales = locales,
        stopBackgroundWork = {
            stopWork().also { events += "work stopped" }
        },
        restarter = object : AppRestarter {
            override fun restart() {
                events += "restart"
            }

            override fun end() {
                events += "end"
            }
        },
        logController = mock(),
        scope = backgroundScope,
        dispatcher = StandardTestDispatcher(testScheduler),
        workWait = 5.seconds,
    )

    @Test
    fun `a change saves the language, lets the work end and restarts`() = runTest {
        assertEquals(LanguageOutcome.Restarting, language().change(greek))
        assertEquals(listOf("choose el", "work stopped", "restart"), events)
    }

    @Test
    fun `the phone's language is a change like any other`() = runTest {
        assertEquals(LanguageOutcome.Restarting, language().change(null))
        assertEquals(listOf("choose null", "work stopped", "restart"), events)
    }

    @Test
    fun `a language Android refuses changes nothing, and the app does not restart`() = runTest {
        locales.refusal = "not allowed"

        assertEquals(LanguageOutcome.Failed("IllegalStateException: not allowed"), language().change(greek))
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `work that fails or hangs does not stop the change`() = runTest {
        stopWork = { error("no WorkManager") }
        assertEquals(LanguageOutcome.Restarting, language().change(greek))
        stopWork = { awaitCancellation() }
        assertEquals(LanguageOutcome.Restarting, language().change(null))

        assertEquals(5.seconds.inWholeMilliseconds, currentTime)
        assertEquals(listOf("choose el", "restart", "choose null", "restart"), events)
    }

    @Test
    fun `a change outlives its caller`() = runTest {
        val gate = CompletableDeferred<Boolean>()
        stopWork = { gate.await() }
        val caller = launch { language().change(greek) }
        runCurrent()

        caller.cancel()
        gate.complete(true)
        runCurrent()

        assertEquals(listOf("choose el", "work stopped", "restart"), events)
    }

    @Test
    fun `the languages keep one order, whatever Android's is`() = runTest {
        assertEquals(listOf(greek, Locale.ENGLISH), language().translated())
    }

    @Test
    fun `a region added in Android's own setting still counts as the language`() = runTest {
        assertNull(language().chosen())

        locales.chosen = Locale.forLanguageTag("el-GR")
        assertEquals(greek, language().chosen())

        locales.chosen = Locale.FRENCH
        assertNull(language().chosen())
    }
}
