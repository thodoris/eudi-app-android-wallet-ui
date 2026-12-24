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

package gr.grnet.eudiwallet.setup.ui.menu.model

import androidx.annotation.StringRes
import eu.europa.ec.uilogic.component.IconDataUi

/** A screen of this build that the wallet's menu leads to; [route] is in the graph of the module that has it. */
data class MenuTool(
    @param:StringRes val title: Int,
    @param:StringRes val text: Int,
    val icon: IconDataUi,
    val route: String,
)

/**
 * The tools of this build, in the menu's order. The app's wiring lists them, so that this module
 * names no tool (grnetlab/docs/adr/0017-*).
 */
data class MenuTools(val tools: List<MenuTool>)
