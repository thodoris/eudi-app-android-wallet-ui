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

import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.setup.FakeProfileSwitcher
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.upstream.profileswitch.SwitchOutcome
import gr.grnet.eudiwallet.upstream.profileswitch.SwitchOutcome.Failed.Stage
import gr.grnet.eudiwallet.upstream.profileswitch.SwitchOutcome.Refused.Reason
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock

class ProfileSwitchInteractorImplTest {
    private val switcher = FakeProfileSwitcher()
    private val resources = mock<ResourceProvider> { on { getString(any()) } doAnswer { "text ${it.arguments[0]}" } }
    private val interactor = ProfileSwitchInteractorImpl(switcher, resources)

    @Test
    fun `a switch, a pending switch and the end of the process go to the app's switcher`() = runTest {
        assertEquals(ProfileSwitchPartialState.Restarting, interactor.switchTo("upstream-dev"))
        assertEquals(ProfileSwitchPartialState.Restarting, interactor.finishPendingSwitch())
        interactor.endProcess()
        assertEquals(listOf("switchTo upstream-dev", "finishPendingSwitch", "endProcess"), switcher.calls)
    }

    @Test
    fun `a refusal shows its reason's text, with no Retry, and Close starts the wallet again`() = runTest {
        val texts = mapOf(
            Reason.NOT_ALLOWED to R.string.grnetlab_switch_refused_not_allowed,
            Reason.LOCKED to R.string.grnetlab_switch_refused_locked,
            Reason.ALREADY_RUNNING to R.string.grnetlab_switch_refused_already_running,
            Reason.NOTHING_PENDING to R.string.grnetlab_switch_refused_nothing_pending,
        )
        assertEquals(Reason.entries.toSet(), texts.keys)

        texts.forEach { (reason, text) ->
            switcher.outcome = SwitchOutcome.Refused(reason)
            assertEquals(
                ProfileSwitchPartialState.Failure("text $text", canRetry = false, closeEndsProcess = false),
                interactor.switchTo("upstream-dev"),
            )
        }
    }

    @Test
    fun `after a failed write the switcher's own Retry and Close are kept, and the text says the app closes`() =
        runTest {
            val locked = R.string.grnetlab_switch_refused_locked
            val closes = R.string.grnetlab_switch_closes_app
            switcher.outcome = SwitchOutcome.Refused(Reason.LOCKED, closeEndsProcess = true)
            assertEquals(
                ProfileSwitchPartialState.Failure(
                    error = "text $locked text $closes",
                    canRetry = false,
                    closeEndsProcess = true,
                ),
                interactor.switchTo("upstream-dev"),
            )

            val reset = R.string.grnetlab_switch_failed_reset
            switcher.outcome = SwitchOutcome.Failed(Stage.RESET, "x", canRetry = false, closeEndsProcess = true)
            assertEquals(
                ProfileSwitchPartialState.Failure(
                    error = "text $reset (x) text $closes",
                    canRetry = false,
                    closeEndsProcess = true,
                ),
                interactor.switchTo("upstream-dev"),
            )
        }

    @Test
    fun `a failure shows what its stage left, with the cause and the stage's Retry and Close`() = runTest {
        val texts = mapOf(
            Stage.BEFORE_RESET to R.string.grnetlab_switch_failed_before_reset,
            Stage.RESET to R.string.grnetlab_switch_failed_reset,
            Stage.RESET_MARK_KEPT to R.string.grnetlab_switch_failed_reset_mark_kept,
            Stage.AFTER_RESET to R.string.grnetlab_switch_failed_after_reset,
            Stage.RESTART to R.string.grnetlab_switch_failed_restart,
        )
        assertEquals(Stage.entries.toSet(), texts.keys)

        texts.forEach { (stage, text) ->
            switcher.outcome = SwitchOutcome.Failed(stage, "IOException: disk full")
            assertEquals(
                ProfileSwitchPartialState.Failure(
                    error = "text $text (IOException: disk full)",
                    canRetry = stage.canRetry,
                    closeEndsProcess = stage.closeEndsProcess,
                ),
                interactor.finishPendingSwitch(),
            )
        }
    }
}
