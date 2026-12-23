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

package gr.grnet.eudiwallet.profile.wallet

import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.corelogic.controller.ResetWalletPartialState
import eu.europa.ec.corelogic.controller.WalletCoreResetController
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class AllWalletsResetControllerTest {
    private val events = mutableListOf<String>()
    private var closedFailure: Exception? = null
    private var upstreamResult: ResetWalletPartialState = ResetWalletPartialState.Success
    private val logController = mock<LogController>()

    private val controller = AllWalletsResetController(
        eraseClosedWallets = {
            events += "closed wallets"
            closedFailure?.let { throw it }
        },
        upstream = {
            object : WalletCoreResetController {
                override suspend fun resetWallet(): ResetWalletPartialState {
                    events += "upstream"
                    return upstreamResult
                }
            }
        },
        resourceProvider = mock<ResourceProvider> {
            on { getString(R.string.grnetlab_reset_closed_failed) } doReturn "stopped"
        },
        logController = logController,
    )

    @Test
    fun `the closed wallets go first, then upstream resets the open one, and its result counts`() = runTest {
        assertEquals(ResetWalletPartialState.Success, controller.resetWallet())
        assertEquals(listOf("closed wallets", "upstream"), events)

        upstreamResult = ResetWalletPartialState.Failure("upstream's text")
        assertEquals(upstreamResult, controller.resetWallet())
    }

    /** Upstream's reset removes the PIN, which must stay while another wallet is left. */
    @Test
    fun `a closed wallet that cannot be deleted stops the reset before upstream's, says so and is logged`() = runTest {
        closedFailure = IllegalStateException("keystore busy")

        assertEquals(ResetWalletPartialState.Failure("stopped"), controller.resetWallet())

        assertEquals(listOf("closed wallets"), events)
        val line = argumentCaptor<() -> String>()
        verify(logController).e(line.capture())
        assertTrue(line.firstValue().contains("keystore busy"))
    }
}
