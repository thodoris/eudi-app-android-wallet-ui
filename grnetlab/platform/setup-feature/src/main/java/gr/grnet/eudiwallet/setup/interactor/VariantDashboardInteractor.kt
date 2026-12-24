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

import eu.europa.ec.dashboardfeature.interactor.DashboardInteractor
import eu.europa.ec.dashboardfeature.ui.dashboard.model.SideMenuItemUi
import eu.europa.ec.dashboardfeature.ui.dashboard.model.SideMenuTypeUi
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.uilogic.component.AppIcons
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.setup.ui.component.menuRowData
import gr.grnet.eudiwallet.setup.ui.menu.model.MenuTool
import gr.grnet.eudiwallet.setup.ui.menu.model.MenuTools
import gr.grnet.eudiwallet.setup.ui.profiles.model.shownName

/**
 * Upstream's side menu with what this build adds for daily use (hook H6): the open profile and the
 * [tools] first, then a stronger line and upstream's own items (grnetlab/docs/adr/0017-*). "Change
 * PIN" is in Settings instead, and "About EUDI Wallet" opens our page, which leads to upstream's.
 * An item that upstream adds later shows where upstream puts it.
 */
class VariantDashboardInteractor(
    val base: DashboardInteractor,
    private val active: ActiveProfile,
    private val tools: MenuTools,
    private val resourceProvider: ResourceProvider,
) : DashboardInteractor by base {
    override fun getSideMenuOptions(): List<SideMenuItemUi> {
        val ours = listOf(profileItem()) + tools.tools.map { it.toItem() }
        val upstreams = base.getSideMenuOptions()
            .filterNot { it.type == SideMenuTypeUi.CHANGE_PIN }
            .map { if (it.type == SideMenuTypeUi.ABOUT) it.copy(route = GrnetlabScreens.About.screenRoute) else it }
        return ours.dropLast(1) + ours.last().copy(endsGroup = true) + upstreams
    }

    private fun profileItem() = GrnetlabScreens.Profiles.screenRoute.let { route ->
        SideMenuItemUi(
            type = SideMenuTypeUi.VARIANT,
            data = menuRowData(
                id = route,
                title = resourceProvider.getString(R.string.grnetlab_menu_profile),
                note = active.shownName,
                icon = AppIcons.Id,
            ),
            route = route,
        )
    }

    private fun MenuTool.toItem() = SideMenuItemUi(
        type = SideMenuTypeUi.VARIANT,
        data = menuRowData(
            id = route,
            title = resourceProvider.getString(title),
            note = resourceProvider.getString(text),
            icon = icon,
        ),
        route = route,
    )
}
