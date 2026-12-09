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

/** A step of one key's test in one keystore, as wallet-core uses its keys. */
enum class KeyStep(val label: String) {
    CREATE("create"),
    SIGN("sign"),
    VERIFY("verify the signature"),
}

/** A step that threw, and what it threw. */
data class KeyStepFailure(val step: KeyStep, val error: Throwable)

/** How one StrongBox check went: the result it gives and the log line that says why. */
sealed interface StrongBoxCheckRun {
    val result: StrongBoxCheckResult

    fun logLine(): String

    /** Our code failed before the keystore was asked for a key. */
    data class NotStarted(val error: Throwable) : StrongBoxCheckRun {
        override val result get() = StrongBoxCheckResult.INCONCLUSIVE

        override fun logLine() =
            "$PREFIX INCONCLUSIVE (failed before the keystore; upstream's settings stay): ${describe(error)}"
    }

    /** The control key in the TEE failed, so StrongBox was not tried. */
    data class ControlFailed(val failure: KeyStepFailure) : StrongBoxCheckRun {
        override val result get() = StrongBoxCheckResult.INCONCLUSIVE

        override fun logLine() =
            "$PREFIX INCONCLUSIVE (the TEE control failed, StrongBox not tried; upstream's settings stay): " +
                "${failure.step.label}: ${describe(failure.error)}"
    }

    /** The control key in the TEE worked and the key in StrongBox did not. */
    data class StrongBoxFailed(val failure: KeyStepFailure) : StrongBoxCheckRun {
        override val result get() = StrongBoxCheckResult.FAILED

        override fun logLine() =
            "$PREFIX FAILED (TEE control passed; keys go to the TEE, the lower level of protection): " +
                "${failure.step.label}: ${describe(failure.error)}"
    }

    /** Both keys were made, signed with and verified. */
    data object BothWorked : StrongBoxCheckRun {
        override val result get() = StrongBoxCheckResult.PASSED

        override fun logLine() = "$PREFIX PASSED (TEE control and StrongBox key made, signed with and verified)"
    }

    companion object {
        const val PREFIX = "grnetlab: StrongBox check"

        /** The line when too many attempts never finished, with the result that [applies] now. */
        fun gaveUpLine(applies: StrongBoxCheckResult?): String {
            val why = "${StrongBoxCheckStore.MAX_ATTEMPTS} attempts never finished"
            return if (applies == null || applies == StrongBoxCheckResult.INCONCLUSIVE) {
                "$PREFIX INCONCLUSIVE ($why; upstream's settings stay)"
            } else {
                "$PREFIX gave up ($why); the earlier ${applies.name} still applies"
            }
        }

        /** The line when an inconclusive check keeps the earlier result that [applies]. */
        fun keptLine(applies: StrongBoxCheckResult): String =
            "$PREFIX kept the earlier ${applies.name}: an inconclusive check replaces no result"

        /** How many causes a line names at most. */
        const val MAX_CAUSES = 5

        /** An error with its causes: "Type: message; cause: Type: message". */
        fun describe(error: Throwable): String {
            val chain = generateSequence(error) { it.cause.takeUnless { cause -> cause === it } }
                .take(MAX_CAUSES + 1)
                .map { "${it::class.simpleName}: ${it.message}" }
            return chain.joinToString("; cause: ")
        }
    }
}
