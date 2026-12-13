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

import androidx.annotation.StringRes
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.upstream.profileswitch.ProfileSwitcher
import gr.grnet.eudiwallet.upstream.profileswitch.SwitchOutcome

sealed interface ProfileSwitchPartialState {
    /** The new profile is saved and the app restarts. */
    data object Restarting : ProfileSwitchPartialState

    /**
     * [canRetry]: running the switch again can help. [closeEndsProcess]: leaving the step must end
     * the app, so that the next start finishes the switch from what is on the disk.
     */
    data class Failure(
        val error: String,
        val canRetry: Boolean,
        val closeEndsProcess: Boolean,
    ) : ProfileSwitchPartialState
}

/** What the switch step does. */
interface ProfileSwitchInteractor {
    /** Switches to the profile [profileId] names (ProfileSwitcher.switchTo). */
    suspend fun switchTo(profileId: String): ProfileSwitchPartialState

    /** Finishes the switch a process left unfinished (ProfileSwitcher.finishPendingSwitch). */
    suspend fun finishPendingSwitch(): ProfileSwitchPartialState

    /** Ends the app without starting it again (ProfileSwitcher.endProcess). */
    fun endProcess()
}

/** [switcher]: the app's one profile switch; each outcome becomes the text the step shows. */
class ProfileSwitchInteractorImpl(
    private val switcher: ProfileSwitcher,
    private val resourceProvider: ResourceProvider,
) : ProfileSwitchInteractor {
    override suspend fun switchTo(profileId: String): ProfileSwitchPartialState =
        switcher.switchTo(ProfileId(profileId)).toPartialState()

    override suspend fun finishPendingSwitch(): ProfileSwitchPartialState =
        switcher.finishPendingSwitch().toPartialState()

    override fun endProcess() = switcher.endProcess()

    /**
     * A refusal changed nothing: Retry would refuse again, and Close leads back to the splash
     * unless the switcher says otherwise. Where Close ends the app though the text does not say
     * so (after a failed write), a sentence says it.
     */
    private fun SwitchOutcome.toPartialState(): ProfileSwitchPartialState = when (this) {
        SwitchOutcome.Restarting -> ProfileSwitchPartialState.Restarting
        is SwitchOutcome.Refused -> ProfileSwitchPartialState.Failure(
            error = withClosing(resourceProvider.getString(reason.text), closeEndsProcess),
            canRetry = false,
            closeEndsProcess = closeEndsProcess,
        )
        is SwitchOutcome.Failed -> ProfileSwitchPartialState.Failure(
            error = withClosing(
                "${resourceProvider.getString(stage.text)} ($message)",
                closeEndsProcess && !stage.closeEndsProcess,
            ),
            canRetry = canRetry,
            closeEndsProcess = closeEndsProcess,
        )
    }

    private fun withClosing(text: String, closes: Boolean): String =
        if (closes) "$text ${resourceProvider.getString(R.string.grnetlab_switch_closes_app)}" else text

    @get:StringRes
    private val SwitchOutcome.Refused.Reason.text: Int
        get() = when (this) {
            SwitchOutcome.Refused.Reason.NOT_ALLOWED -> R.string.grnetlab_switch_refused_not_allowed
            SwitchOutcome.Refused.Reason.LOCKED -> R.string.grnetlab_switch_refused_locked
            SwitchOutcome.Refused.Reason.ALREADY_RUNNING -> R.string.grnetlab_switch_refused_already_running
            SwitchOutcome.Refused.Reason.NOTHING_PENDING -> R.string.grnetlab_switch_refused_nothing_pending
        }

    @get:StringRes
    private val SwitchOutcome.Failed.Stage.text: Int
        get() = when (this) {
            SwitchOutcome.Failed.Stage.BEFORE_RESET -> R.string.grnetlab_switch_failed_before_reset
            SwitchOutcome.Failed.Stage.RESET -> R.string.grnetlab_switch_failed_reset
            SwitchOutcome.Failed.Stage.RESET_MARK_KEPT -> R.string.grnetlab_switch_failed_reset_mark_kept
            SwitchOutcome.Failed.Stage.AFTER_RESET -> R.string.grnetlab_switch_failed_after_reset
            SwitchOutcome.Failed.Stage.RESTART -> R.string.grnetlab_switch_failed_restart
        }
}
