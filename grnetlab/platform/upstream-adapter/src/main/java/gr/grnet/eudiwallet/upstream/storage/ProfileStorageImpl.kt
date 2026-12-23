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

package gr.grnet.eudiwallet.upstream.storage

import android.content.SharedPreferences
import gr.grnet.eudiwallet.profile.ProfileStorage

/**
 * The home and the open profile in our own SharedPreferences file, read without a coroutine
 * before the wallet starts. Upstream's reset clears only upstream's own preferences, so both
 * survive it. Every write uses commit(), not apply(), and fails if it did not reach the disk.
 *
 * Earlier builds kept one id under [HOME_KEY], the profile of the wallet in upstream's files:
 * it is the home profile's here, so an earlier build installed again opens that wallet.
 */
class ProfileStorageImpl(private val preferences: SharedPreferences) : ProfileStorage {
    override fun readHome(): String? = preferences.getString(HOME_KEY, null)

    override fun writeHome(id: String) = commit("the home profile $id") { putString(HOME_KEY, id) }

    override fun readOpen(): String? = preferences.getString(OPEN_KEY, null)

    override fun open(id: String) = commit("the open profile $id") {
        putString(OPEN_KEY, id).remove(UNFINISHED_SWITCH_KEY)
    }

    override fun readUnfinishedSwitch(): String? = preferences.getString(UNFINISHED_SWITCH_KEY, null)

    override fun clearUnfinishedSwitch() =
        commit("the removal of an unfinished switch") { remove(UNFINISHED_SWITCH_KEY) }

    private fun commit(what: String, change: SharedPreferences.Editor.() -> SharedPreferences.Editor) {
        check(preferences.edit().change().commit()) { "grnetlab: $what was not saved" }
    }

    companion object {
        const val FILE = "grnetlab_profile"
        const val HOME_KEY = "active_profile"
        const val OPEN_KEY = "open_profile"

        /** Written by earlier builds only. */
        const val UNFINISHED_SWITCH_KEY = "pending_switch"
    }
}
