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

/**
 * Wallet Core's log with the causes of its errors. Upstream's LogControllerImpl writes only the
 * message of an exception, so the reason of a failure, usually in a cause (for example the
 * keystore's, under multipaz's "Error creating key"), reaches neither the log file nor logcat.
 * An error record that carries an exception goes to upstream's logger with its stack trace,
 * every "Caused by" included, in the message; every other record goes unchanged. Upstream's
 * logger keeps its level filter and its outputs.
 *
 * Upstream's logger is made at the first record, not when Koin resolves this one: making it
 * reads the whole wallet configuration, and resolving our bindings must not (the composition
 * test resolves every one of them with inert preferences). In the app the wallet reads it when it
 * is made, right after resolving this logger, so deferring costs nothing there.
 *
 * Drop it when upstream's LogControllerImpl writes the stack trace of an exception
 * (ADR-0005; watched in grnetlab/upstream-paths.toml).
 */
class CauseLoggingWalletCoreLogController(
    makeUpstream: () -> WalletCoreLogController,
) : WalletCoreLogController {
    private val upstream by lazy(makeUpstream)

    override fun log(record: Logger.Record) {
        upstream.log(withCauses(record))
    }

    private fun withCauses(record: Logger.Record): Logger.Record {
        val thrown = record.thrown
        return if (record.level == Logger.LEVEL_ERROR && thrown != null) {
            record.copy(message = "${record.message}\n${thrown.stackTraceToString()}", thrown = null)
        } else {
            record
        }
    }
}
