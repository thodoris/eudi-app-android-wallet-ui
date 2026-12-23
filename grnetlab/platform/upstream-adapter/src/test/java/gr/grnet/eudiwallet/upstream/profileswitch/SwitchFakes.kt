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

import eu.europa.ec.eudi.wallet.dcapi.registration.DCAPIRegistration
import gr.grnet.eudiwallet.profile.ProfileStorage

/** Upstream demo's wallet at home; notes each write in [events], or fails it. */
class FakeProfileStorage(private val events: MutableList<String>) : ProfileStorage {
    var writesFail = false
    var opened: String? = null

    override fun readHome(): String = "upstream-demo"

    override fun writeHome(id: String) = write("home $id") {}

    override fun readOpen(): String? = opened

    override fun open(id: String) = write("open $id") { opened = id }

    override fun readUnfinishedSwitch(): String? = null

    override fun clearUnfinishedSwitch() = write("forget") {}

    private fun write(event: String, change: () -> Unit) {
        check(!writesFail) { "disk full" }
        change()
        events += event
    }
}

/** The list Android keeps for websites: notes each call in [events], after [before]. */
class FakeBrowserList(private val events: MutableList<String>) : DCAPIRegistration {
    var before: suspend () -> Unit = {}

    override suspend fun registerCredentials() {
        before()
        events += "fill list"
    }

    override suspend fun unregisterCredentials() {
        before()
        events += "empty list"
    }
}
