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
 * The active profile's id in its own SharedPreferences file, read without a coroutine before the
 * wallet starts. [write] uses commit(), not apply(), and fails if the id did not reach the disk.
 */
class ProfileStorageImpl(private val preferences: SharedPreferences) : ProfileStorage {
    override fun read(): String? = preferences.getString(KEY, null)

    override fun write(id: String) {
        check(preferences.edit().putString(KEY, id).commit()) { "grnetlab: the profile id $id was not saved" }
    }

    companion object {
        const val FILE = "grnetlab_profile"
        const val KEY = "active_profile"
    }
}
