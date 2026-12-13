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

/**
 * Where the active profile's id is kept on the phone, with the mark of a switch under way. Each
 * write returns once it is on disk, or fails.
 */
interface ProfileStorage {
    fun read(): String?

    fun write(id: String)

    /** The target of a switch whose reset has started and whose save has not happened. */
    fun readPendingSwitch(): String?

    fun writePendingSwitch(id: String)

    /** Saves [id] as the active profile and removes the pending mark, in one write. */
    fun completeSwitch(id: String)

    fun clearPendingSwitch()
}

/**
 * The rules of the profile store: a first start writes the default; an unknown id stays
 * unknown; a switch is marked before its reset starts and completed by one write. The writes a
 * start makes are best effort, so that no write stops a start; [bestEffortFailed] hears of each
 * that failed.
 */
class ProfileStore(
    private val storage: ProfileStorage,
    private val catalog: ProfileCatalog,
    private val bestEffortFailed: (Throwable) -> Unit = {},
) {
    /**
     * The stored profile; on a first start the catalogue's default, which is then written. That
     * write is best effort, as the read runs before the wallet starts and a failure there would
     * stop every start: the process runs with the default either way, and the next start writes
     * it again.
     */
    fun active(): ActiveProfile {
        val stored = storage.read()
        if (stored == null) {
            runCatching { storage.write(catalog.default.id.value) }.onFailure(::reportBestEffortFailure)
            return ActiveProfile.Known(catalog.default)
        }
        val profile = catalog.find(stored)
        return if (profile != null) ActiveProfile.Known(profile) else ActiveProfile.Unknown(ProfileId(stored))
    }

    /**
     * The profile a switch was going to when its process ended after the reset started: the next
     * start finishes it without asking again, since the PIN was given before. A target this build
     * does not have (only after another build is installed) is forgotten, and the stored profile
     * stays. Forgetting it is best effort: a failed write leaves it on the disk, and the next start
     * forgets it again, so it never stops a start.
     */
    fun pendingSwitch(): Profile? {
        val stored = storage.readPendingSwitch() ?: return null
        val profile = catalog.find(stored)
        if (profile == null) runCatching { storage.clearPendingSwitch() }.onFailure(::reportBestEffortFailure)
        return profile
    }

    /** Before the reset: a process that ends from here on finishes the switch at its next start. */
    fun markSwitch(target: Profile) = storage.writePendingSwitch(target.id.value)

    /** After a successful reset: [target] becomes the stored profile and the mark goes, at once. */
    fun completeSwitch(target: Profile) = storage.completeSwitch(target.id.value)

    /** After a failed reset: the stored profile stays, and so does the wallet's state. */
    fun clearSwitchMark() = storage.clearPendingSwitch()

    /** The report is best effort too: a callback that fails does not stop the start either. */
    private fun reportBestEffortFailure(error: Throwable) {
        runCatching { bestEffortFailed(error) }
    }
}
