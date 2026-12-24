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
 * Which profile is open and which is home, kept on the phone. Each write returns once it is on
 * disk, or fails.
 */
interface ProfileStorage {
    /**
     * The home profile, whose wallet is in upstream's own files: the default one on a first start,
     * or the one an earlier build had last switched to.
     */
    fun readHome(): String?

    fun writeHome(id: String)

    /** The open profile; null while no switch has left home. */
    fun readOpen(): String?

    /** Opens [id] from the next start on; an earlier build's unfinished switch goes, in the same write. */
    fun open(id: String)

    /** The target of a switch that an earlier build, whose switch reset the wallet, did not finish. */
    fun readUnfinishedSwitch(): String?

    fun clearUnfinishedSwitch()
}

/**
 * The rules of the profile store. A first start makes the default the home profile; a switch
 * changes only which profile is open; an unknown id stays unknown. The writes a start makes are
 * best effort, so that no write stops a start; [bestEffortFailed] hears of each that failed.
 */
class ProfileStore(
    private val storage: ProfileStorage,
    private val catalog: ProfileCatalog,
    private val bestEffortFailed: (Throwable) -> Unit = {},
) {
    /**
     * The open profile: home until a switch opens another. On a first start the catalogue's
     * default becomes home; if that write fails, the process runs with the default all the same
     * and the next start writes it again.
     */
    fun active(): ActiveProfile {
        if (storage.readHome() == null) bestEffort { storage.writeHome(catalog.default.id.value) }
        val id = finishEarlierSwitch() ?: storage.readOpen() ?: home()
        val profile = catalog.find(id)
        return if (profile != null) ActiveProfile.Known(profile) else ActiveProfile.Unknown(ProfileId(id))
    }

    /** Where the wallet of [active] is. */
    fun placeOf(active: ActiveProfile): WalletPlace =
        if (active.id.value == home()) WalletPlace.Upstream else WalletPlace.Own(active.id)

    /** [target] is the open profile from the next start on. */
    fun open(target: Profile) = storage.open(target.id.value)

    /** This phone has switched profiles, now or before: what is kept outside a wallet may be another's. */
    fun hasSwitched(): Boolean = storage.readOpen() != null

    private fun home(): String = storage.readHome() ?: catalog.default.id.value

    /**
     * An earlier build's switch that did not finish opens its target, which the user had
     * confirmed. What its reset had not deleted stays in the home profile. A target this build
     * does not have is forgotten.
     */
    private fun finishEarlierSwitch(): String? {
        val target = storage.readUnfinishedSwitch() ?: return null
        val known = catalog.find(target) != null
        bestEffort { if (known) storage.open(target) else storage.clearUnfinishedSwitch() }
        return target.takeIf { known }
    }

    /** The report is best effort too: a callback that fails does not stop the start either. */
    private fun bestEffort(write: () -> Unit) {
        runCatching(write).onFailure { error -> runCatching { bestEffortFailed(error) }.getOrDefault(Unit) }
    }
}
