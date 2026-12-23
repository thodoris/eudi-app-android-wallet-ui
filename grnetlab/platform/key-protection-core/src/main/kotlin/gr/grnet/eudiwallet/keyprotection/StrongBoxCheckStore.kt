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
     * ([StrongBoxCheckStore.resultAfter]). The record does not always tell the two apart.
     */
    val resultOsBuild: String? = null,
    /** Checks started on [attemptsOsBuild] since the last one that passed or "Check again". */
    val attemptsStarted: Int = 0,
    val attemptsOsBuild: String? = null,
    /** When the last of those checks started (milliseconds since 1970). */
    val lastStartedAt: Long? = null,
)

/** What [StrongBoxCheckStore.beginAttempt] decided. */
enum class AttemptDecision {
    /** Start the check: its attempt is saved. */
    START,

    /** No check: the phone does not declare StrongBox, or this OS build's result stands for now. */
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
 * The rules of the stored checks on the OS build [osBuild]. A check that passed is the last one on
 * its OS build. Any other outcome may be a temporary fault (a phone with no attestation keys left
 * until it is online again, a busy keystore), so its result applies and the check runs again at a
 * later start, once [waitAfter] has gone by: at most [MAX_ATTEMPTS] checks for each OS build, those
 * that never finished included; "Check again" counts from one again. An attempt is saved before
 * it starts. [now]: the clock.
 */
class StrongBoxCheckStore(
    private val storage: StrongBoxCheckStorage,
    private val osBuild: String,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** The last stored result, also of an earlier OS build; null if no check ever finished. */
    fun latestResult(): StrongBoxCheckResult? = storage.read().result

    /**
     * Called before a check would start. Not needed when the phone does not declare StrongBox, or
     * this OS build has a result that is final or not due for its retry. While no check has given
     * this OS build a result, every start tries, without a wait; when [MAX_ATTEMPTS] attempts never
     * finished, the next start gives up and stores
     * [StrongBoxCheckResult.INCONCLUSIVE], or keeps an earlier PASSED or FAILED ([resultAfter]): a
     * check that kills the app must not run at every start. [again] ("Check again") starts it
     * even so, counting from a first attempt. A started attempt is on disk before this returns.
     */
    fun beginAttempt(strongBoxDeclared: Boolean, again: Boolean = false): AttemptDecision {
        val record = storage.read()
        val started = if (!again && record.attemptsOsBuild == osBuild) record.attemptsStarted else 0
        val hasResult = record.result != null && record.resultOsBuild == osBuild
        val decision = when {
            !strongBoxDeclared -> AttemptDecision.NOT_NEEDED
            again -> AttemptDecision.START
            hasResult -> if (record.retryIsDue(started)) AttemptDecision.START else AttemptDecision.NOT_NEEDED
            else -> if (started < MAX_ATTEMPTS) AttemptDecision.START else AttemptDecision.GAVE_UP
        }
        when (decision) {
            AttemptDecision.START ->
                storage.write(
                    record.copy(attemptsStarted = started + 1, attemptsOsBuild = osBuild, lastStartedAt = now()),
                )
            AttemptDecision.GAVE_UP ->
                storage.write(record.withResult(resultAfter(record.result, StrongBoxCheckResult.INCONCLUSIVE)))
            AttemptDecision.NOT_NEEDED -> Unit
        }
        return decision
    }

    /**
     * Whether a result of this OS build is checked again now, after [started] checks. PASSED with
     * no attempt after it is final; PASSED kept by an inconclusive check, or whose "Check again"
     * never finished, is not. A clock set back does not hold the retry up.
     */
    private fun StrongBoxCheckRecord.retryIsDue(started: Int): Boolean {
        val isFinal = started >= MAX_ATTEMPTS || (started == 0 && result == StrongBoxCheckResult.PASSED)
        val isTooSoon = lastStartedAt != null && now() - lastStartedAt in 0 until waitAfter(started)
        return !isFinal && !isTooSoon
    }

    /** Stores a finished check's [result] for this OS build; returns the result that applies now ([resultAfter]). */
    fun finish(result: StrongBoxCheckResult): StrongBoxCheckResult {
        val record = storage.read()
        val applies = resultAfter(record.result, result)
        storage.write(
            if (result == StrongBoxCheckResult.PASSED) {
                StrongBoxCheckRecord(result = applies, resultOsBuild = osBuild)
            } else {
                record.withResult(applies)
            },
        )
        return applies
    }

    /** [applies] for this OS build; the attempts stay, since they bound the retries. */
    private fun StrongBoxCheckRecord.withResult(applies: StrongBoxCheckResult) =
        copy(result = applies, resultOsBuild = osBuild)

    companion object {
        const val MAX_ATTEMPTS = 3

        const val HOUR_MILLIS = 60 * 60 * 1000L
        const val DAY_MILLIS = 24 * HOUR_MILLIS

        /**
         * How long after the start of the last of [started] checks the next one may start. An hour,
         * because starts that follow each other, as a profile switch's, would meet the same fault;
         * then a day, so that a phone offline for hours does not use up its checks.
         */
        fun waitAfter(started: Int): Long = if (started <= 1) HOUR_MILLIS else DAY_MILLIS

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
