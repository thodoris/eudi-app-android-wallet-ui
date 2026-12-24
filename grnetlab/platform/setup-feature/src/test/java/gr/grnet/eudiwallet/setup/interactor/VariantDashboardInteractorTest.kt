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
import eu.europa.ec.uilogic.component.ListItemDataUi
import eu.europa.ec.uilogic.component.ListItemMainContentDataUi
import eu.europa.ec.uilogic.component.ListItemSupportingContentDataUi
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.menu.model.MenuTool
import gr.grnet.eudiwallet.setup.ui.menu.model.MenuTools
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class VariantDashboardInteractorTest {
    /** Any texts of this module's will do. */
    private val tool = MenuTool(
        title = R.string.grnetlab_setup_log,
        text = R.string.grnetlab_setup_about,
        icon = AppIcons.Message,
        route = "TOOL_ROUTE",
    )
    private val resources = mock<ResourceProvider> {
        on { getString(R.string.grnetlab_menu_profile) } doReturn "Profile"
        on { getString(tool.title) } doReturn "Tool"
        on { getString(tool.text) } doReturn "What it does"
    }
    private val upstream = mock<DashboardInteractor> {
        on { getSideMenuOptions() } doReturn listOf(
            item(SideMenuTypeUi.CHANGE_PIN),
            item(SideMenuTypeUi.SETTINGS),
            item(SideMenuTypeUi.ABOUT),
        )
    }

    private fun item(type: SideMenuTypeUi) = SideMenuItemUi(
        type = type,
        data = ListItemDataUi(itemId = type.itemId, mainContentData = ListItemMainContentDataUi.Text(type.name)),
    )

    private fun interactor(
        active: ActiveProfile = ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEV),
        tools: List<MenuTool> = listOf(tool),
    ) = VariantDashboardInteractor(upstream, active, MenuTools(tools), resources)

    private val SideMenuItemUi.title get() = (data.mainContentData as ListItemMainContentDataUi.Text).text
    private val SideMenuItemUi.note get() = (data.supportingContentData as? ListItemSupportingContentDataUi.Text)?.text

    @Test
    fun `the profile and the tools come first, then Settings and About, and Change PIN is not here`() {
        assertEquals(
            listOf("Profile" to "Upstream dev", "Tool" to "What it does", "SETTINGS" to null, "ABOUT" to null),
            interactor().getSideMenuOptions().map { it.title to it.note },
        )
    }

    @Test
    fun `each of ours opens its screen, About opens our page, and Settings stays upstream's`() {
        assertEquals(
            listOf(
                SideMenuTypeUi.VARIANT to "GRNETLAB_PROFILES",
                SideMenuTypeUi.VARIANT to "TOOL_ROUTE",
                SideMenuTypeUi.SETTINGS to null,
                SideMenuTypeUi.ABOUT to "GRNETLAB_ABOUT",
            ),
            interactor().getSideMenuOptions().map { it.type to it.route },
        )
    }

    @Test
    fun `the stronger line comes after the last of ours, with tools or without`() {
        assertEquals(listOf("Tool"), interactor().getSideMenuOptions().filter { it.endsGroup }.map { it.title })
        assertEquals(
            listOf("Profile"),
            interactor(tools = emptyList()).getSideMenuOptions().filter { it.endsGroup }.map { it.title },
        )
    }

    @Test
    fun `a profile this build does not have is named by its stored id`() {
        val menu = interactor(active = ActiveProfile.Unknown(ProfileId("gone"))).getSideMenuOptions()

        assertEquals("gone", menu.first().note)
    }

    /** One upstream adds shows where upstream puts it; this fails at that update, so that we choose its place. */
    @Test
    fun `every kind of item that upstream has was given its place`() {
        assertEquals(
            listOf("VARIANT", "CHANGE_PIN", "SETTINGS", "ABOUT"),
            SideMenuTypeUi.entries.map { it.name },
        )
    }

    @Test
    fun `everything else is upstream's`() {
        interactor().scheduleBackgroundWork()

        verify(upstream).scheduleBackgroundWork()
    }
}
