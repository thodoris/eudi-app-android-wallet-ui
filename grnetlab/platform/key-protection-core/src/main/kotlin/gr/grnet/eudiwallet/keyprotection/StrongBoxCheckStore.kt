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

/**
 * What the phone keeps about the StrongBox checks, each value with an OS build
 * (`Build.FINGERPRINT`), so an OS update leads to a new check.
 */
data class StrongBoxCheckRecord(
    val result: StrongBoxCheckResult? = null,
    /**
     * The OS build whose check last decided [result]: the check found it there, or, when that
     * check was inconclusive or gave up, kept it from an earlier build
     * ([StrongBoxCheckStore.resultAfter]). The record does not tell the two apart.
     */
    val resultOsBuild: String? = null,
    /** Checks started on [attemptsOsBuild] that have not stored a result. */
    val attemptsStarted: Int = 0,
    val attemptsOsBuild: String? = null,
)

/** What [StrongBoxCheckStore.beginAttempt] decided. */
enum class AttemptDecision {
    /** Start the check: its attempt is saved. */
    START,

    /** No check: the phone does not declare StrongBox, or this OS build has a result. */
    NOT_NEEDED,

    /**
     * No check: too many attempts never finished, so this OS build is done now, with
     * "inconclusive" or an earlier PASSED or FAILED kept ([StrongBoxCheckStore.resultAfter]).
     */
    GAVE_UP,
}

/** Where the record is kept. [write] returns once the record is on disk, or fails. */
interface StrongBoxCheckStorage {
    fun read(): StrongBoxCheckRecord

    fun write(record: StrongBoxCheckRecord)
}

/**
 * The rules of the stored checks on the OS build [osBuild]: one check for each OS build, an
 * attempt saved before it starts, and at most [MAX_ATTEMPTS] attempts without a result.
 */
class StrongBoxCheckStore(
    private val storage: StrongBoxCheckStorage,
    private val osBuild: String,
) {
    /** The last stored result, also of an earlier OS build; null if no check ever finished. */
    fun latestResult(): StrongBoxCheckResult? = storage.read().result

    /**
     * Called before a check would start. Not needed when the phone does not declare StrongBox, or
     * this OS build has a result. The [MAX_ATTEMPTS] + 1st attempt without one gives up and
     * stores [StrongBoxCheckResult.INCONCLUSIVE], or keeps an earlier PASSED or FAILED
     * ([resultAfter]): a check that kills the app must not run at every start. [again] ("Check
     * again") starts it even so, counting from a first attempt. A started attempt is on disk
     * before this returns.
     */
    fun beginAttempt(strongBoxDeclared: Boolean, again: Boolean = false): AttemptDecision {
        val record = storage.read()
        val due = again || record.result == null || record.resultOsBuild != osBuild
        if (!strongBoxDeclared || !due) return AttemptDecision.NOT_NEEDED
        val started = if (!again && record.attemptsOsBuild == osBuild) record.attemptsStarted else 0
        val decision = if (started < MAX_ATTEMPTS) AttemptDecision.START else AttemptDecision.GAVE_UP
        storage.write(
            if (decision == AttemptDecision.START) {
                record.copy(attemptsStarted = started + 1, attemptsOsBuild = osBuild)
            } else {
                record.withResult(resultAfter(record.result, StrongBoxCheckResult.INCONCLUSIVE))
            },
        )
        return decision
    }

    /** Stores a finished check's [result] for this OS build; returns the result that applies now ([resultAfter]). */
    fun finish(result: StrongBoxCheckResult): StrongBoxCheckResult {
        val record = storage.read()
        val applies = resultAfter(record.result, result)
        storage.write(record.withResult(applies))
        return applies
    }

    private fun StrongBoxCheckRecord.withResult(result: StrongBoxCheckResult) =
        copy(result = result, resultOsBuild = osBuild, attemptsStarted = 0, attemptsOsBuild = null)

    companion object {
        const val MAX_ATTEMPTS = 3

        /**
         * The result that applies after a check's [outcome]. An inconclusive one (the control
         * failed, our code failed, or the attempts gave up) says nothing about StrongBox, so it
         * keeps an earlier PASSED or FAILED, also one of an earlier OS build: a phone whose
         * StrongBox failed must not go back to it because a later check could not tell.
         */
        fun resultAfter(previous: StrongBoxCheckResult?, outcome: StrongBoxCheckResult): StrongBoxCheckResult =
            if (outcome == StrongBoxCheckResult.INCONCLUSIVE && previous != null) previous else outcome
    }
}
