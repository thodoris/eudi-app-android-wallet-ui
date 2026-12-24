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

package gr.grnet.eudiwallet.setup.ui.setup

import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.interactor.SetupInteractor
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupMenuUi
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupTool
import gr.grnet.eudiwallet.setup.ui.setup.model.ToolSection

/** The menu's interactor for its tests. */
class FakeSetupInteractor(
    var shown: SetupMenuUi = SetupMenuUi(profile = "First", language = "English", sections = listOf(SECTION)),
) : SetupInteractor {
    override fun getMenu(): SetupMenuUi = shown

    companion object {
        /** Any texts of this module's will do that the screen does not show itself. */
        val TOOL = SetupTool(
            title = R.string.grnetlab_profile_blocked_title,
            text = R.string.grnetlab_profile_blocked_switch,
            route = "TOOL_ROUTE",
        )

        val SECTION = ToolSection(title = R.string.grnetlab_profile_blocked_close, tools = listOf(TOOL))
    }
}
