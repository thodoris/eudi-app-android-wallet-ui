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

package gr.grnet.eudiwallet.upstream.profileswitch

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import kotlin.system.exitProcess

/** Ends this process so the app starts again with the profile just saved (D9). */
fun interface AppRestarter {
    fun restart()
}

/**
 * In the foreground, the app's task is started again from its launcher activity, then this
 * process ends; in the background, the process only ends (Android does not let a background app
 * start an activity) and the app starts afresh when it is next opened. Every new process reads
 * the stored profile before Koin starts, so nothing of the old profile stays in memory.
 */
class AndroidAppRestarter(
    private val context: Context,
    private val isForeground: () -> Boolean = ::processIsForeground,
    private val exit: () -> Unit = { exitProcess(0) },
) : AppRestarter {
    override fun restart() {
        if (isForeground()) {
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.component?.let { launcher ->
                context.startActivity(Intent.makeRestartActivityTask(launcher))
            }
        }
        exit()
    }
}

/** A visible activity of this process is in the foreground. */
private fun processIsForeground(): Boolean {
    val state = ActivityManager.RunningAppProcessInfo()
    ActivityManager.getMyMemoryState(state)
    return state.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
}
