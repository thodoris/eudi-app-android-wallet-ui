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

import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.uilogic.component.ListItemDataUi
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.advanced.model.AdvancedSwitch
import gr.grnet.eudiwallet.setup.ui.advanced.model.AdvancedSwitchUi
import gr.grnet.eudiwallet.setup.ui.component.noteOf

/** The switches of the page "Advanced". */
interface AdvancedInteractor {
    /** Those this phone and this build have, each as it is set now. */
    suspend fun getSwitches(): List<AdvancedSwitchUi>

    suspend fun toggle(switch: AdvancedSwitch)
}

/** [upstream]: upstream's own Settings, which has these rows and makes their changes. */
class AdvancedInteractorImpl(
    private val upstream: SettingsInteractor,
    private val resourceProvider: ResourceProvider,
) : AdvancedInteractor {
    override suspend fun getSwitches(): List<AdvancedSwitchUi> {
        val rows = upstream.getSettingsItemsUi(changelogUrl = null).associate { it.type to it.data }
        return AdvancedSwitch.entries.mapNotNull { switch ->
            rows[switch.type]?.let { AdvancedSwitchUi(switch, it.withNoteOf(switch)) }
        }
    }

    override suspend fun toggle(switch: AdvancedSwitch) = when (switch) {
        AdvancedSwitch.REGISTRATION_CHECK -> upstream.toggleRegistrationCheck()
        AdvancedSwitch.DC_API -> upstream.toggleDCAPI()
        AdvancedSwitch.BATCH_ISSUANCE_COUNTER -> upstream.toggleShowBatchIssuanceCounter()
    }

    /** Upstream's Settings says it in a message after the change; here the row always does. */
    private fun ListItemDataUi.withNoteOf(switch: AdvancedSwitch): ListItemDataUi =
        if (switch == AdvancedSwitch.REGISTRATION_CHECK) {
            copy(supportingContentData = noteOf(resourceProvider.getString(R.string.grnetlab_advanced_after_restart)))
        } else {
            this
        }
}
