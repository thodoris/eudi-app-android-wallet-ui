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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * "Reset wallet" for every profile: the wallets that are not open, then upstream's reset
 * ([upstream]) of the open one. Upstream's comes last because it removes the PIN, which protects
 * what is left until then. When a closed wallet cannot be deleted, upstream's does not run.
 */
class AllWalletsResetController(
    private val eraseClosedWallets: suspend () -> Unit,
    private val upstream: () -> WalletCoreResetController,
    private val removeNotices: () -> Unit,
    private val resourceProvider: ResourceProvider,
    private val logController: LogController,
) : WalletCoreResetController {
    /** Like upstream's, a reset that has started is not cancelled. */
    override suspend fun resetWallet(): ResetWalletPartialState = withContext(NonCancellable) {
        deleteWallets().also { result ->
            if (result == ResetWalletPartialState.Success) removeNoticesOrLog()
        }
    }

    private suspend fun deleteWallets(): ResetWalletPartialState =
        runCatching { eraseClosedWallets() }.fold(
            onSuccess = { upstream().resetWallet() },
            onFailure = { error ->
                logController.e {
                    "grnetlab: a closed profile's wallet could not be deleted: ${error.stackTraceToString()}"
                }
                ResetWalletPartialState.Failure(resourceProvider.getString(R.string.grnetlab_reset_closed_failed))
            },
        )

    /**
     * Only once every document is gone. After a reset that stopped, a removed notice about a document that is
     * still there would never be told again; the next reset removes what is left.
     */
    private fun removeNoticesOrLog() = runCatching(removeNotices).getOrElse { error ->
        logController.e {
            "grnetlab: the notices about documents could not be removed: ${error.stackTraceToString()}"
        }
    }
}
