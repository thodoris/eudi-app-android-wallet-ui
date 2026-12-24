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

import gr.grnet.eudiwallet.demos.navigation.DemoScreens
import gr.grnet.eudiwallet.knowndata.navigation.KnownDataScreens
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupTool
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupTools
import gr.grnet.eudiwallet.setup.ui.setup.model.ToolSection
import org.koin.core.module.Module
import org.koin.dsl.module
import gr.grnet.eudiwallet.demos.R as DemosR
import gr.grnet.eudiwallet.knowndata.R as KnownDataR
import gr.grnet.eudiwallet.setup.R as SetupR

/**
 * The tools of this build, in the sections and the order the menu "Wallet setup" shows them. A tool
 * joins here, with one entry, because the setup screen may not name other screen modules (grnetlab/docs/adr/0013-*).
 */
internal val buildTools = SetupTools(
    sections = listOf(
        ToolSection(
            title = SetupR.string.grnetlab_setup_my_data,
            tools = listOf(
                SetupTool(
                    title = KnownDataR.string.grnetlab_explain_title,
                    text = KnownDataR.string.grnetlab_explain_tool,
                    route = KnownDataScreens.LatestExplanation.screenRoute,
                ),
                SetupTool(
                    title = KnownDataR.string.grnetlab_known_data_title,
                    text = KnownDataR.string.grnetlab_known_data_tool,
                    route = KnownDataScreens.Parties.screenRoute,
                ),
            ),
        ),
        ToolSection(
            title = DemosR.string.grnetlab_demos_section,
            tools = listOf(
                SetupTool(
                    title = DemosR.string.grnetlab_demos_title,
                    text = DemosR.string.grnetlab_demos_tool,
                    route = DemoScreens.All.screenRoute,
                ),
            ),
        ),
    ),
)

/** Binds [buildTools], which the setup screen reads. */
internal val buildToolsModule: Module = module { single { buildTools } }
