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

package gr.grnet.eudiwallet.upstream.restart

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import eu.europa.ec.businesslogic.controller.log.LogController
import kotlin.system.exitProcess

/** Ends this process; [restart] first starts the app again. */
interface AppRestarter {
    fun restart()

    /** Ends the process without starting the app again: the next start reads the disk. */
    fun end()
}

/**
 * In the foreground, [restart] starts the app's task again from its launcher activity, then this
 * process ends; in the background the process only ends (Android does not let a background app
 * start an activity) and the app starts afresh the next time it is shown. The process ends even
 * if the start fails. A new process reads the profile and the language afresh, so nothing of
 * the old ones stays in memory. Each way out is logged before the process ends, a failed start
 * too, so the app's log tells which one ran: on the phone they look alike, as the app is not on
 * screen in the background. Logging is best effort: it never decides whether the app starts.
 */
class AndroidAppRestarter(
    private val context: Context,
    private val logController: LogController,
    private val isForeground: () -> Boolean = ::processIsForeground,
    private val exit: () -> Unit = { exitProcess(0) },
) : AppRestarter {
    override fun restart() {
        try {
            if (isForeground()) {
                startAgain()
            } else {
                log { i { "grnetlab: restart in the background: this process ends; the app starts when next shown" } }
            }
        } finally {
            exit()
        }
    }

    override fun end() {
        try {
            log { i { "grnetlab: this process ends without a restart; the next start reads the disk" } }
        } finally {
            exit()
        }
    }

    private fun startAgain() {
        val launcher = context.packageManager.getLaunchIntentForPackage(context.packageName)?.component
        if (launcher == null) {
            log { i { "grnetlab: restart in the foreground, but the app has no launcher activity to start" } }
            return
        }
        log { i { "grnetlab: restart in the foreground: starting the app again from its launcher" } }
        runCatching { context.startActivity(Intent.makeRestartActivityTask(launcher)) }
            .onFailure { error ->
                log { e { "grnetlab: the app could not be started again: ${error.stackTraceToString()}" } }
            }
            .getOrThrow()
    }

    /** A log that fails stops nothing. */
    private fun log(write: LogController.() -> Unit) = runCatching { logController.write() }.getOrDefault(Unit)
}

/** A visible activity of this process is in the foreground. */
private fun processIsForeground(): Boolean {
    val state = ActivityManager.RunningAppProcessInfo()
    ActivityManager.getMyMemoryState(state)
    return state.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
}
