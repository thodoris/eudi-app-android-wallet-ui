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

package gr.grnet.eudiwallet.upstream.logging

import eu.europa.ec.corelogic.controller.WalletCoreLogController
import eu.europa.ec.eudi.wallet.logging.Logger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CauseLoggingWalletCoreLogControllerTest {
    private val received = mutableListOf<Logger.Record>()
    private var made = 0
    private val logger = CauseLoggingWalletCoreLogController {
        made++
        object : WalletCoreLogController {
            override fun log(record: Logger.Record) {
                received += record
            }
        }
    }

    @Test
    fun `an error with an exception reaches upstream's logger with every cause in its message`() {
        val reason = IllegalStateException("StrongBox refused the key")
        logger.log(
            Logger.Record(
                level = Logger.LEVEL_ERROR,
                message = "issuance failed",
                thrown = IllegalStateException("Error creating key", reason),
            ),
        )

        val record = received.single()
        assertEquals(Logger.LEVEL_ERROR, record.level)
        assertTrue(record.message.startsWith("issuance failed\njava.lang.IllegalStateException: Error creating key"))
        assertTrue(record.message.contains("Caused by: java.lang.IllegalStateException: StrongBox refused the key"))
        assertNull(record.thrown)
    }

    @Test
    fun `an error without an exception and the other levels reach upstream's logger unchanged`() {
        val records = listOf(
            Logger.Record(level = Logger.LEVEL_ERROR, message = "no exception"),
            Logger.Record(level = Logger.LEVEL_INFO, message = "info", thrown = IllegalStateException("kept")),
            Logger.Record(level = Logger.LEVEL_DEBUG, message = "debug"),
        )
        records.forEach(logger::log)

        assertEquals(records.size, received.size)
        records.zip(received).forEach { (sent, got) -> assertSame(sent, got) }
    }

    @Test
    fun `upstream's logger is made once, at the first record`() {
        assertEquals(0, made)
        logger.log(Logger.Record(level = Logger.LEVEL_DEBUG, message = "first"))
        logger.log(Logger.Record(level = Logger.LEVEL_DEBUG, message = "second"))
        assertEquals(1, made)
        assertFalse(received.isEmpty())
    }
}
