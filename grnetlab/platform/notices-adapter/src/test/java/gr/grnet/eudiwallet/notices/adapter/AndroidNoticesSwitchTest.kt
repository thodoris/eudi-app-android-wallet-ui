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

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "en")
class AndroidNoticesSwitchTest {
    private val application = RuntimeEnvironment.getApplication()
    private val manager = application.getSystemService(NotificationManager::class.java)

    private fun allow() = shadowOf(application).grantPermissions("android.permission.POST_NOTIFICATIONS")

    private fun switchOffOurKind() = manager.createNotificationChannel(
        NotificationChannel(STATUS_CHANNEL, "ours", NotificationManager.IMPORTANCE_NONE),
    )

    @Test
    fun `without Android's permission they are not allowed, and with it they are on`() {
        val switch = AndroidNoticesSwitch(application, asksForPermission = true)
        assertEquals(NoticesState.NOT_ALLOWED, switch.read())

        allow()

        assertEquals(NoticesState.ON, switch.read())
    }

    @Test
    fun `an Android without that permission has them on until they are switched off`() {
        val switch = AndroidNoticesSwitch(application, asksForPermission = false)
        assertEquals(NoticesState.ON, switch.read())

        shadowOf(manager).setNotificationsEnabled(false)

        assertEquals(NoticesState.OFF_IN_SETTINGS, switch.read())
    }

    /** All of the app's notifications are allowed, and still none of ours would show. */
    @Test
    fun `our kind alone switched off counts as off`() {
        allow()
        switchOffOurKind()

        assertEquals(NoticesState.OFF_IN_SETTINGS, AndroidNoticesSwitch(application, asksForPermission = true).read())
    }

    @Test
    fun `reading lists our kind in the phone's settings`() {
        assertEquals(NoticesState.ON, AndroidNoticesSwitch(application, asksForPermission = false).read())

        assertEquals("Status of your documents", manager.getNotificationChannel(STATUS_CHANNEL)?.name)
    }
}
