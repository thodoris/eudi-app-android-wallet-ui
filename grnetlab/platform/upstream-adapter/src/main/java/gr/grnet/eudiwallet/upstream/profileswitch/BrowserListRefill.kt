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

package gr.grnet.eudiwallet.upstream.profileswitch

import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.eudi.wallet.dcapi.registration.DCAPIRegistration
import gr.grnet.eudiwallet.profile.ProfileStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Keeps the documents Android offers to websites (Digital Credentials API) the open profile's. */
interface BrowserListRefill {
    /** Fills the list in the background, on a phone that has switched profiles. */
    fun start()
}

/**
 * The list is one for the app and is kept outside it. Upstream fills it only when a document or the
 * setting changes, so after a switch it would stay empty, or another profile's if it could not be
 * emptied. It is filled at every start, not once: upstream hides a failure (it only logs it), and
 * a later start then puts it right. A phone that never switched keeps upstream's behaviour.
 *
 * [openWallet]: upstream's [browserList] reads the documents through the wallet, and does nothing
 * before that is built.
 */
class BrowserListRefillImpl(
    private val store: ProfileStore,
    private val openWallet: () -> Unit,
    private val browserList: () -> DCAPIRegistration,
    private val logController: LogController,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BrowserListRefill {
    override fun start() {
        scope.launch(dispatcher) {
            runCatching {
                if (store.hasSwitched()) {
                    openWallet()
                    browserList().registerCredentials()
                }
            }.onFailure { error ->
                logController.w { "grnetlab: the browsers' list of documents could not be filled: $error" }
            }
        }
    }
}
