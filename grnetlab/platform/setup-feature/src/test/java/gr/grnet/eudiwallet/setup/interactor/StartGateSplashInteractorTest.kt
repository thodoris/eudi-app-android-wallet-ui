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

package gr.grnet.eudiwallet.setup.interactor

import eu.europa.ec.startupfeature.interactor.SplashInteractor
import eu.europa.ec.startupfeature.interactor.SplashRoutePartialState
import gr.grnet.eudiwallet.keyprotection.KeyProtectionState
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult
import gr.grnet.eudiwallet.keyprotection.adapter.check.StrongBoxCheck
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.upstream.profileswitch.BrowserListRefill
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class StartGateSplashInteractorTest {
    private class FakeCheck(override val state: KeyProtectionState, private val job: Job) : StrongBoxCheck {
        var starts = 0

        override fun start(again: Boolean): Job {
            starts++
            return job
        }
    }

    /** Upstream's interactor: notes the virtual time of each call. */
    private class FakeSplash(private val scope: TestScope) : SplashInteractor {
        val calledAt = mutableListOf<Long>()
        val route = SplashRoutePartialState.Success(route = "TRUST_MARK")

        override suspend fun getAfterSplashRoute(): SplashRoutePartialState {
            calledAt += scope.testScheduler.currentTime
            return route
        }
    }

    /** Counts how often the browsers' list is asked for. */
    private class FakeRefill : BrowserListRefill {
        var starts = 0

        override fun start() {
            starts++
        }
    }

    private val refill = FakeRefill()

    private val firstStart = KeyProtectionState(strongBoxDeclared = true, latestResult = null)

    private fun TestScope.gate(
        inner: SplashInteractor,
        check: StrongBoxCheck,
        active: ActiveProfile = ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO),
    ) = StartGateSplashInteractor(inner, check, active, refill, dispatcher = StandardTestDispatcher(testScheduler))

    @Test
    fun `a stored profile this build does not have goes to the blocking screen, before upstream and the check`() =
        runTest {
            val check = FakeCheck(firstStart, Job())
            val upstream = FakeSplash(this)

            val route = gate(upstream, check, ActiveProfile.Unknown(ProfileId("gone"))).getAfterSplashRoute()

            assertEquals(SplashRoutePartialState.Success(route = GrnetlabScreens.ProfileBlocked.screenRoute), route)
            assertEquals(emptyList<Long>(), upstream.calledAt)
            assertEquals(0, check.starts)
            assertEquals(0, refill.starts)
        }

    @Test
    fun `on a first start a check that does not end is waited for 5 s, then left running`() = runTest {
        val running = Job()
        val check = FakeCheck(firstStart, running)
        val upstream = FakeSplash(this)

        val route = gate(upstream, check).getAfterSplashRoute()

        assertSame(upstream.route, route)
        assertEquals(listOf(5.seconds.inWholeMilliseconds), upstream.calledAt)
        assertEquals(1, check.starts)
        assertTrue("the check must never be cancelled", running.isActive)
        running.cancel()
    }

    @Test
    fun `on a first start a check that ends sooner lets upstream go on at once`() = runTest {
        val running = backgroundScope.launch { delay(2.seconds) }
        val upstream = FakeSplash(this)

        gate(upstream, FakeCheck(firstStart, running)).getAfterSplashRoute()

        assertEquals(listOf(2.seconds.inWholeMilliseconds), upstream.calledAt)
    }

    @Test
    fun `with a stored result the check starts but upstream does not wait`() = runTest {
        StrongBoxCheckResult.entries.forEach { stored ->
            val running = Job()
            val check = FakeCheck(KeyProtectionState(strongBoxDeclared = true, latestResult = stored), running)
            val upstream = FakeSplash(this)

            gate(upstream, check).getAfterSplashRoute()

            assertEquals("stored $stored", listOf(testScheduler.currentTime), upstream.calledAt)
            assertEquals(1, check.starts)
            assertTrue(running.isActive)
            running.cancel()
        }
    }

    @Test
    fun `a phone without StrongBox never waits`() = runTest {
        val running = Job()
        val upstream = FakeSplash(this)

        gate(upstream, FakeCheck(KeyProtectionState(strongBoxDeclared = false, latestResult = null), running))
            .getAfterSplashRoute()

        assertEquals(listOf(0L), upstream.calledAt)
        running.cancel()
    }

    /** Filling it opens the wallet, which must wait for the StrongBox check as upstream does. */
    @Test
    fun `the browsers' list is asked for once upstream has given its route`() = runTest {
        val done = Job().apply { complete() }
        var askedBefore = -1
        val upstream = object : SplashInteractor {
            override suspend fun getAfterSplashRoute(): SplashRoutePartialState {
                askedBefore = refill.starts
                return SplashRoutePartialState.Success(route = "TRUST_MARK")
            }
        }

        gate(upstream, FakeCheck(firstStart, done)).getAfterSplashRoute()

        assertEquals(0, askedBefore)
        assertEquals(1, refill.starts)
    }

    @Test
    fun `upstream's failure passes through`() = runTest {
        val failure = SplashRoutePartialState.Failure(error = "generic error")
        val upstream = object : SplashInteractor {
            override suspend fun getAfterSplashRoute() = failure
        }
        val done = Job().apply { complete() }

        assertSame(failure, gate(upstream, FakeCheck(firstStart, done)).getAfterSplashRoute())
    }
}
