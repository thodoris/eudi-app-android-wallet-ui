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

package gr.grnet.eudiwallet.profile

/** The profile the wallet runs with, read once when it starts. */
sealed interface ActiveProfile {
    /** The stored id, known to this build or not. */
    val id: ProfileId

    data class Known(val profile: Profile) : ActiveProfile {
        override val id: ProfileId get() = profile.id
    }

    /**
     * A stored id that no compiled profile has; the id is kept. The start gate stops such a
     * wallet at a blocking screen, before upstream builds the wallet, and upstream's background
     * workers do nothing.
     */
    data class Unknown(override val id: ProfileId) : ActiveProfile
}

/** Where the active profile's id is kept on the phone. [write] returns once the id is on disk, or fails. */
interface ProfileStorage {
    fun read(): String?

    fun write(id: String)
}

/** The rules of the profile store: a first start writes the default; an unknown id stays unknown. */
class ProfileStore(
    private val storage: ProfileStorage,
    private val profiles: List<Profile> = BuiltInProfiles.ALL,
    private val default: Profile = BuiltInProfiles.DEFAULT,
) {
    fun active(): ActiveProfile {
        val stored = storage.read()
        if (stored == null) {
            storage.write(default.id.value)
            return ActiveProfile.Known(default)
        }
        val profile = profiles.find { it.id.value == stored }
        return if (profile != null) ActiveProfile.Known(profile) else ActiveProfile.Unknown(ProfileId(stored))
    }
}
