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

import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.setup.FakeProfileSwitcher
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.upstream.profileswitch.SwitchOutcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock

class ProfileSwitchInteractorImplTest {
    private val switcher = FakeProfileSwitcher()
    private val resources = mock<ResourceProvider> {
        on { getString(any<Int>()) } doAnswer { "text ${it.getArgument<Int>(0)}" }
    }
    private val interactor = ProfileSwitchInteractorImpl(switcher, resources)

    @Test
    fun `a switch and the end of the process go to the app's switcher`() = runTest {
        assertEquals(ProfileSwitchPartialState.Restarting, interactor.switchTo("upstream-dev"))
        interactor.endProcess()

        assertEquals(listOf("switchTo upstream-dev", "endProcess"), switcher.calls)
    }

    @Test
    fun `a refusal and a failure show their own text, the failure with its cause`() = runTest {
        val texts = mapOf(
            SwitchOutcome.Refused to "text ${R.string.grnetlab_switch_refused}",
            SwitchOutcome.Failed("disk full") to "text ${R.string.grnetlab_switch_not_saved} (disk full)",
        )

        texts.forEach { (outcome, text) ->
            switcher.outcome = outcome
            assertEquals(ProfileSwitchPartialState.Failure(text), interactor.switchTo("upstream-dev"))
        }
    }
}
