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

import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckRun.BothWorked
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckRun.ControlFailed
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckRun.NotStarted
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckRun.StrongBoxFailed
import kotlin.test.Test
import kotlin.test.assertEquals

class StrongBoxCheckRunTest {
    private val keystoreError = IllegalStateException(
        "Error creating key",
        RuntimeException("Failed to generate key pair", IllegalArgumentException("Keystore error (-49)")),
    )

    @Test
    fun `both keys working passes`() {
        assertEquals(StrongBoxCheckResult.PASSED, BothWorked.result)
        assertEquals(
            "grnetlab: StrongBox check PASSED (TEE control and StrongBox key made, signed with and verified)",
            BothWorked.logLine(),
        )
    }

    @Test
    fun `a StrongBox step that throws after a working control fails, and the line names the step and every cause`() {
        val run = StrongBoxFailed(KeyStepFailure(KeyStep.CREATE, keystoreError))

        assertEquals(StrongBoxCheckResult.FAILED, run.result)
        assertEquals(
            "grnetlab: StrongBox check FAILED (TEE control passed; keys go to the TEE, the lower level of " +
                "protection): create: IllegalStateException: Error creating key; cause: RuntimeException: " +
                "Failed to generate key pair; cause: IllegalArgumentException: Keystore error (-49)",
            run.logLine(),
        )
    }

    @Test
    fun `a failing TEE control is inconclusive`() {
        val run = ControlFailed(KeyStepFailure(KeyStep.VERIFY, IllegalArgumentException("bad signature")))

        assertEquals(StrongBoxCheckResult.INCONCLUSIVE, run.result)
        assertEquals(
            "grnetlab: StrongBox check INCONCLUSIVE (the TEE control failed, StrongBox not tried; upstream's " +
                "settings stay): verify the signature: IllegalArgumentException: bad signature",
            run.logLine(),
        )
    }

    @Test
    fun `a failure before the keystore is inconclusive`() {
        val run = NotStarted(IllegalStateException("Not an application context"))

        assertEquals(StrongBoxCheckResult.INCONCLUSIVE, run.result)
        assertEquals(
            "grnetlab: StrongBox check INCONCLUSIVE (failed before the keystore; upstream's settings stay): " +
                "IllegalStateException: Not an application context",
            run.logLine(),
        )
    }

    @Test
    fun `the line names at most five causes and stops at an error that is its own cause`() {
        var error = IllegalStateException("e0")
        (1..7).forEach { error = IllegalStateException("e$it", error) }

        assertEquals(
            (7 downTo 2).joinToString("; cause: ") { "IllegalStateException: e$it" },
            StrongBoxCheckRun.describe(error),
        )
        val selfCaused = object : RuntimeException("loop") {
            override val cause: Throwable get() = this
        }
        assertEquals("${selfCaused::class.simpleName}: loop", StrongBoxCheckRun.describe(selfCaused))
    }

    @Test
    fun `giving up names the attempts and the result that applies`() {
        val inconclusive =
            "grnetlab: StrongBox check INCONCLUSIVE (3 attempts never finished; upstream's settings stay)"
        assertEquals(inconclusive, StrongBoxCheckRun.gaveUpLine(null))
        assertEquals(inconclusive, StrongBoxCheckRun.gaveUpLine(StrongBoxCheckResult.INCONCLUSIVE))
        assertEquals(
            "grnetlab: StrongBox check gave up (3 attempts never finished); the earlier FAILED still applies",
            StrongBoxCheckRun.gaveUpLine(StrongBoxCheckResult.FAILED),
        )
    }

    @Test
    fun `an inconclusive check that keeps a result says which`() {
        assertEquals(
            "grnetlab: StrongBox check kept the earlier FAILED: an inconclusive check replaces no result",
            StrongBoxCheckRun.keptLine(StrongBoxCheckResult.FAILED),
        )
    }
}
