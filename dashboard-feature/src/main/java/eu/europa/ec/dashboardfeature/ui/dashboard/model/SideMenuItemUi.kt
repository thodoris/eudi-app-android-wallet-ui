/*
 * Copyright (c) 2026 European Commission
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

package eu.europa.ec.dashboardfeature.ui.dashboard.model

import eu.europa.ec.uilogic.component.ListItemDataUi

data class SideMenuItemUi(
    val type: SideMenuTypeUi,
    val route: String? = null, // grnetlab:H6 a variant's screen, opened instead of what the type does
    val endsGroup: Boolean = false, // grnetlab:H6 a stronger line after it
    val data: ListItemDataUi,
)

enum class SideMenuTypeUi(val itemId: String) {
    VARIANT("variantId"), // grnetlab:H6 an item of a variant, opened by its route
    CHANGE_PIN("changePinId"),
    SETTINGS("settingsId"),
    ABOUT("aboutId"),
}