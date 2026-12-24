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

package gr.grnet.eudiwallet.app

import eu.europa.ec.uilogic.component.AppIcons
import gr.grnet.eudiwallet.demos.navigation.DemoScreens
import gr.grnet.eudiwallet.knowndata.navigation.KnownDataScreens
import gr.grnet.eudiwallet.setup.ui.menu.model.MenuTool
import gr.grnet.eudiwallet.setup.ui.menu.model.MenuTools
import org.koin.core.module.Module
import org.koin.dsl.module
import gr.grnet.eudiwallet.demos.R as DemosR
import gr.grnet.eudiwallet.knowndata.R as KnownDataR

/**
 * The tools of this build, in the order the wallet's menu shows them, after the profile. A tool joins
 * here, with one entry, because the menu's module may not name other screen modules. The menu has at
 * most six entries, so the next tool joins or replaces one (grnetlab/docs/adr/0017-*).
 */
internal val buildTools = MenuTools(
    tools = listOf(
        MenuTool(
            title = KnownDataR.string.grnetlab_explain_title,
            text = KnownDataR.string.grnetlab_explain_tool,
            icon = AppIcons.Transactions,
            route = KnownDataScreens.LatestExplanation.screenRoute,
        ),
        MenuTool(
            title = KnownDataR.string.grnetlab_known_data_title,
            text = KnownDataR.string.grnetlab_known_data_tool,
            icon = AppIcons.Documents,
            route = KnownDataScreens.Parties.screenRoute,
        ),
        MenuTool(
            title = DemosR.string.grnetlab_demos_menu,
            text = DemosR.string.grnetlab_demos_title,
            icon = AppIcons.Bookmark,
            route = DemoScreens.All.screenRoute,
        ),
    ),
)

/** Binds [buildTools], which the menu reads. */
internal val buildToolsModule: Module = module { single { buildTools } }
