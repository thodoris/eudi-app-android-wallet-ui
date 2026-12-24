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

package gr.grnet.eudiwallet.setup.ui.setup.model

import androidx.annotation.StringRes

/** A screen the setup screen leads to; [route] is in the navigation graph of the module that has it. */
data class SetupTool(
    @param:StringRes val title: Int,
    @param:StringRes val text: Int,
    val route: String,
)

/** Tools that belong together, under their [title] in the menu. */
data class ToolSection(
    @param:StringRes val title: Int,
    val tools: List<SetupTool>,
)

/**
 * The tools of this build, in their order. The app's wiring lists them, so that the setup screen
 * names no tool (grnetlab/docs/adr/0013-*).
 */
data class SetupTools(val sections: List<ToolSection>)
