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
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.service.notification.StatusBarNotification
import gr.grnet.eudiwallet.notices.StatusNews
import gr.grnet.eudiwallet.notices.StatusNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "en")
class AndroidStatusNoticesTest {
    private val application = RuntimeEnvironment.getApplication()
    private val manager = application.getSystemService(NotificationManager::class.java)
    private val launcher = ComponentName(application, "gr.grnet.test.LauncherActivity")
    private val notices = AndroidStatusNotices(application, profileName = "WE BUILD")

    private val shown: List<StatusBarNotification> get() = manager.activeNotifications.toList()

    @Before
    fun before() {
        shadowOf(application).grantPermissions("android.permission.POST_NOTIFICATIONS")
        val packageManager = shadowOf(application.packageManager)
        packageManager.addActivityIfNotPresent(launcher)
        packageManager.addIntentFilterForActivity(
            launcher,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
    }

    private fun tell(id: String = "one", name: String = "Driving licence", news: StatusNews = StatusNews.REVOKED) =
        notices.tell(StatusNotice(id, name, news))

    private fun Notification.text(key: String) = extras.getCharSequence(key)?.toString()

    @Test
    fun `a notice names the document, what happened and the profile`() {
        tell()

        val notification = shown.single().notification
        assertEquals("Driving licence", notification.text(Notification.EXTRA_TITLE))
        assertEquals(
            "Revoked by its issuer. You can no longer use it.",
            notification.text(Notification.EXTRA_TEXT),
        )
        assertEquals("WE BUILD", notification.text(Notification.EXTRA_SUB_TEXT))
    }

    @Test
    fun `each kind of news has its own text`() {
        val texts = StatusNews.entries.map { news ->
            tell(news = news)
            shown.single().notification.text(Notification.EXTRA_TEXT)
        }

        assertEquals(StatusNews.entries.size, texts.toSet().size)
    }

    @Test
    @Config(qualifiers = "el")
    fun `in Greek it speaks Greek`() {
        tell(news = StatusNews.WORKS_AGAIN)

        assertEquals(
            "Μπορείτε να χρησιμοποιήσετε ξανά το έγγραφο.",
            shown.single().notification.text(Notification.EXTRA_TEXT),
        )
    }

    @Test
    fun `a locked screen that hides private content shows no name of a document or profile`() {
        tell()

        val notification = shown.single().notification
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        val public = notification.publicVersion
        assertEquals("The status of a document in your wallet has changed", public.text(Notification.EXTRA_TITLE))
        assertNull(public.text(Notification.EXTRA_TEXT))
        assertNull(public.text(Notification.EXTRA_SUB_TEXT))
    }

    @Test
    fun `new news takes the place of the document's old ones, with a sound`() {
        tell(news = StatusNews.SUSPENDED)
        tell(news = StatusNews.REVOKED)

        assertFalse(shown.single().notification.isSilentRepeat)
    }

    @Test
    fun `the same news again makes no sound while it still shows`() {
        tell()
        assertFalse(shown.single().notification.isSilentRepeat)

        tell()

        assertTrue(shown.single().notification.isSilentRepeat)
    }

    @Test
    fun `another document's news is not a repeat`() {
        tell(id = "one")
        tell(id = "two")

        assertEquals(listOf(false, false), shown.map { it.notification.isSilentRepeat })
    }

    private val Notification.isSilentRepeat: Boolean get() = flags and Notification.FLAG_ONLY_ALERT_ONCE != 0

    /** Upstream shows an open signing again only for the launcher's action, and the tap must not add a screen. */
    @Test
    fun `a tap opens the app as its icon does`() {
        tell()

        val tap = shadowOf(shown.single().notification.contentIntent)
        assertTrue(tap.isActivity)
        assertTrue(tap.isImmutable)
        assertEquals(Intent.ACTION_MAIN, tap.savedIntent.action)
        assertEquals(launcher, tap.savedIntent.component)
        assertNull(tap.savedIntent.data)
        assertTrue(shown.single().notification.flags and Notification.FLAG_AUTO_CANCEL != 0)
    }

    @Test
    fun `a removed notice leaves the others`() {
        tell(id = "one")
        tell(id = "two")

        notices.remove("one")

        assertEquals(listOf("two"), shown.map { it.tag })
    }

    @Test
    fun `all notices go, and no other notification of the app`() {
        manager.createNotificationChannel(
            NotificationChannel("other", "Other", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val other = Notification.Builder(application, "other").setSmallIcon(R.drawable.grnetlab_ic_notice).build()
        manager.notify("other", 1, other)
        tell(id = "one")
        tell(id = "two")

        notices.removeAll()

        assertEquals(listOf("other"), shown.map { it.tag })
    }
}
