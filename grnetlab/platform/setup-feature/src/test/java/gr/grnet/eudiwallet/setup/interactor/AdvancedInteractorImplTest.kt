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
import eu.europa.ec.dashboardfeature.ui.settings.model.SettingsItemUi
import eu.europa.ec.dashboardfeature.ui.settings.model.SettingsMenuItemType
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.uilogic.component.ListItemDataUi
import eu.europa.ec.uilogic.component.ListItemMainContentDataUi
import eu.europa.ec.uilogic.component.ListItemSupportingContentDataUi
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.advanced.model.AdvancedSwitch
import gr.grnet.eudiwallet.setup.ui.advanced.model.AdvancedSwitchUi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

class AdvancedInteractorImplTest {
    private val resources = mock<ResourceProvider> {
        on { getString(R.string.grnetlab_advanced_after_restart) } doReturn "after a restart"
    }

    private fun item(type: SettingsMenuItemType) = SettingsItemUi(
        type = type,
        data = ListItemDataUi(itemId = type.itemId, mainContentData = ListItemMainContentDataUi.Text(type.name)),
    )

    private val AdvancedSwitchUi.note
        get() = (data.supportingContentData as? ListItemSupportingContentDataUi.Text)?.text

    private fun upstream(types: List<SettingsMenuItemType>) = mock<SettingsInteractor> {
        on { getSettingsItemsUi(null) } doReturn types.map(::item)
    }

    @Test
    fun `the switches come in the page's order, and the one that needs a restart says so`() = runTest {
        val switches = AdvancedInteractorImpl(upstream(SettingsMenuItemType.entries), resources).getSwitches()

        assertEquals(
            listOf(
                AdvancedSwitch.REGISTRATION_CHECK to "after a restart",
                AdvancedSwitch.DC_API to null,
                AdvancedSwitch.BATCH_ISSUANCE_COUNTER to null,
            ),
            switches.map { it.switch to it.note },
        )
        assertEquals(switches.map { it.switch.type.itemId }, switches.map { it.data.itemId })
    }

    @Test
    fun `a switch that upstream leaves out on this phone is not here`() = runTest {
        val interactor = AdvancedInteractorImpl(upstream(listOf(SettingsMenuItemType.REGISTRATION_CHECK)), resources)

        assertEquals(listOf(AdvancedSwitch.REGISTRATION_CHECK), interactor.getSwitches().map { it.switch })
    }

    @Test
    fun `each switch makes its own change in upstream's Settings`() = runTest {
        val upstream = mock<SettingsInteractor>()
        val interactor = AdvancedInteractorImpl(upstream, resources)

        interactor.toggle(AdvancedSwitch.REGISTRATION_CHECK)
        verify(upstream).toggleRegistrationCheck()
        interactor.toggle(AdvancedSwitch.DC_API)
        verify(upstream).toggleDCAPI()
        interactor.toggle(AdvancedSwitch.BATCH_ISSUANCE_COUNTER)
        verify(upstream).toggleShowBatchIssuanceCounter()

        verifyNoMoreInteractions(upstream)
    }
}
