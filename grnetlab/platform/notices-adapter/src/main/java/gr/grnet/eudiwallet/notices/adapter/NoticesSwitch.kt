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

package gr.grnet.eudiwallet.notices.adapter

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Whether this phone shows our notices. Android has the only switch; the app keeps none beside it. */
interface NoticesSwitch {
    /** Read anew at each call. It also lists our kind of notifications in the phone's settings. */
    fun read(): NoticesState
}

enum class NoticesState {
    ON,

    /**
     * Android 13 and later: never asked, refused or switched off in the phone's settings, which an app
     * cannot tell apart. The app may ask; Android decides whether the question shows.
     */
    NOT_ALLOWED,

    /** Only the phone's settings can turn it on: this kind is off, or all of them before Android 13. */
    OFF_IN_SETTINGS,
}

/** [asksForPermission]: whether this Android has a permission for notifications. */
class AndroidNoticesSwitch(
    private val context: Context,
    private val asksForPermission: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
) : NoticesSwitch {
    private val manager = context.getSystemService(NotificationManager::class.java)

    override fun read(): NoticesState {
        manager.createStatusChannel(context)
        return when {
            asksForPermission && !isPermitted() -> NoticesState.NOT_ALLOWED
            !manager.areNotificationsEnabled() || isOurKindOff() -> NoticesState.OFF_IN_SETTINGS
            else -> NoticesState.ON
        }
    }

    private fun isPermitted() =
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun isOurKindOff() =
        manager.getNotificationChannel(STATUS_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
}
