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

package gr.grnet.eudiwallet.setup.ui.diagnostics

import android.net.Uri
import gr.grnet.eudiwallet.setup.interactor.AboutWalletPartialState
import gr.grnet.eudiwallet.setup.interactor.DiagnosticsInteractor
import gr.grnet.eudiwallet.setup.ui.diagnostics.model.AboutWalletUi
import kotlinx.coroutines.CompletableDeferred

/**
 * The diagnostics screen's interactor for its tests: returns [about] when read, after [readGate] if
 * the test sets one; "Check again" waits until the test completes [checked].
 */
class FakeDiagnosticsInteractor(
    var about: AboutWalletPartialState = AboutWalletPartialState.Success(card()),
    override var keepsLog: Boolean = true,
) : DiagnosticsInteractor {
    var logFiles: List<Uri> = emptyList()
    val checked = CompletableDeferred<AboutWalletPartialState>()
    var readGate: CompletableDeferred<Unit>? = null
    var reads = 0
        private set
    var checks = 0
        private set

    override suspend fun getLogFiles(): List<Uri> = logFiles

    override suspend fun getAboutWallet(): AboutWalletPartialState {
        reads++
        readGate?.await()
        return about
    }

    override suspend fun checkKeysAgain(): AboutWalletPartialState {
        checks++
        return checked.await()
    }

    companion object {
        fun card(newKeys: String = "StrongBox", canCheckKeysAgain: Boolean = true) = AboutWalletUi(
            activeProfile = "First",
            issuers = listOf("https://issuer.example"),
            walletProviderHost = "https://provider.example",
            newKeys = newKeys,
            canCheckKeysAgain = canCheckKeysAgain,
        )
    }
}
