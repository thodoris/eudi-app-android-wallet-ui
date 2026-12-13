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
 * The active profile's id and a switch's pending mark in their own SharedPreferences file, read
 * without a coroutine before the wallet starts. Upstream's reset clears only upstream's own
 * preferences, so both survive it. Every write uses commit(), not apply(), and fails if it did
 * not reach the disk.
 */
class ProfileStorageImpl(private val preferences: SharedPreferences) : ProfileStorage {
    override fun read(): String? = preferences.getString(KEY, null)

    override fun write(id: String) = commit("the profile id $id") { putString(KEY, id) }

    override fun readPendingSwitch(): String? = preferences.getString(PENDING_KEY, null)

    override fun writePendingSwitch(id: String) = commit("the mark of the switch to $id") { putString(PENDING_KEY, id) }

    override fun completeSwitch(id: String) =
        commit("the profile id $id, after the switch") { putString(KEY, id).remove(PENDING_KEY) }

    override fun clearPendingSwitch() = commit("the removal of the switch's mark") { remove(PENDING_KEY) }

    private fun commit(what: String, change: SharedPreferences.Editor.() -> SharedPreferences.Editor) {
        check(preferences.edit().change().commit()) { "grnetlab: $what was not saved" }
    }

    companion object {
        const val FILE = "grnetlab_profile"
        const val KEY = "active_profile"
        const val PENDING_KEY = "pending_switch"
    }
}
