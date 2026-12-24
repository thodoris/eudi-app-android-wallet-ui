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

package gr.grnet.eudiwallet.setup.ui.advanced

import eu.europa.ec.uilogic.component.ListItemDataUi
import eu.europa.ec.uilogic.component.ListItemMainContentDataUi
import eu.europa.ec.uilogic.component.ListItemTrailingContentDataUi
import eu.europa.ec.uilogic.component.wrap.SwitchDataUi
import gr.grnet.eudiwallet.setup.interactor.AdvancedInteractor
import gr.grnet.eudiwallet.setup.ui.advanced.model.AdvancedSwitch
import gr.grnet.eudiwallet.setup.ui.advanced.model.AdvancedSwitchUi

/** The page's switches for its tests, all off at first, each titled with its name. */
class FakeAdvancedInteractor : AdvancedInteractor {
    val on = mutableSetOf<AdvancedSwitch>()

    override suspend fun getSwitches(): List<AdvancedSwitchUi> = AdvancedSwitch.entries.map { switch ->
        AdvancedSwitchUi(
            switch = switch,
            data = ListItemDataUi(
                itemId = switch.name,
                mainContentData = ListItemMainContentDataUi.Text(switch.name),
                trailingContentData = ListItemTrailingContentDataUi.Switch(
                    SwitchDataUi(isChecked = switch in on, enabled = true),
                ),
            ),
        )
    }

    override suspend fun toggle(switch: AdvancedSwitch) {
        if (!on.remove(switch)) on.add(switch)
    }
}
