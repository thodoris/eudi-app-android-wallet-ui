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

package gr.grnet.eudiwallet.keyprotection

/** The outcome of one StrongBox check: a control key in the TEE, then the same key in StrongBox. */
enum class StrongBoxCheckResult {
    /** Both keys were made, signed with and verified: StrongBox works. */
    PASSED,

    /** The TEE control worked and StrongBox did not: the keys go to the TEE. */
    FAILED,

    /**
     * The TEE control failed, our code failed before the keystore, or three attempts never
     * finished. Upstream's settings stay, so a fault of ours shows as upstream's failure, never as
     * a quiet move to the TEE. It replaces no earlier PASSED or FAILED
     * ([StrongBoxCheckStore.resultAfter]).
     */
    INCONCLUSIVE,
}

/** Where wallet-core makes the document keys and the DPoP key. */
enum class KeyPlacement {
    /** Upstream's settings: StrongBox whenever the phone declares it. */
    UPSTREAM,

    /** The TEE: StrongBox off where upstream's settings would use it if the phone has it. */
    TEE,
}

/** What the rule reads. */
data class KeyProtectionState(
    /** The phone declares StrongBox (`FEATURE_STRONGBOX_KEYSTORE`). */
    val strongBoxDeclared: Boolean,
    /**
     * This process's check result once it has finished, else the last stored one, also of an
     * earlier OS build; null while no check has ever finished.
     */
    val latestResult: StrongBoxCheckResult?,
)

/**
 * Upstream's settings unless StrongBox is declared and does not work. While no check has
 * finished, the TEE: a first start on a phone whose StrongBox fails must not ask it for keys.
 * After an OS update the previous result applies until the new check finishes.
 */
object KeyProtectionRule {
    fun placement(state: KeyProtectionState): KeyPlacement {
        if (!state.strongBoxDeclared) return KeyPlacement.UPSTREAM
        return when (state.latestResult) {
            StrongBoxCheckResult.PASSED, StrongBoxCheckResult.INCONCLUSIVE -> KeyPlacement.UPSTREAM
            StrongBoxCheckResult.FAILED, null -> KeyPlacement.TEE
        }
    }

    /**
     * Does the start gate wait for this process's check before upstream builds the wallet? Only
     * on a first start: StrongBox declared and no check ever finished. A healthy StrongBox then
     * gets the first keys; later starts use the stored result and never wait.
     */
    fun waitsAtStart(state: KeyProtectionState): Boolean =
        state.strongBoxDeclared && state.latestResult == null
}
