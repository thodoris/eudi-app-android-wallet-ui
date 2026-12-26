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

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Bundle
import gr.grnet.eudiwallet.notices.StatusNews
import gr.grnet.eudiwallet.notices.StatusNotice

/** The notices on the phone: at most one for each document. */
interface StatusNotices {
    /** In place of the document's earlier one; without a sound while the same one still shows. */
    fun tell(notice: StatusNotice)

    fun remove(documentId: String)

    fun removeAll()
}

/**
 * As Android's notifications; where the user has not allowed them, Android drops them. [profileName]
 * stands beside each one, as it can still show after a switch to another profile.
 */
class AndroidStatusNotices(
    private val context: Context,
    private val profileName: String?,
) : StatusNotices {
    private val manager = context.getSystemService(NotificationManager::class.java)

    override fun tell(notice: StatusNotice) {
        manager.createStatusChannel(context)
        manager.notify(notice.documentId, NOTICE_ID, notice.toNotification(isRepeat = notice.stillShows()))
    }

    override fun remove(documentId: String) = manager.cancel(documentId, NOTICE_ID)

    override fun removeAll() = manager.activeNotifications
        .filter { it.notification.channelId == STATUS_CHANNEL }
        .forEach { manager.cancel(it.tag, it.id) }

    /** A check that could not write its record finds the same change again at every run. */
    private fun StatusNotice.stillShows(): Boolean = manager.activeNotifications.any {
        it.tag == documentId && it.notification.extras.getString(NEWS) == news.name
    }

    private fun StatusNotice.toNotification(isRepeat: Boolean): Notification {
        val text = context.getString(news.text)
        return notification()
            .setContentTitle(documentName)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setSubText(profileName)
            .setContentIntent(openAsTheIconDoes())
            .setAutoCancel(true)
            .setOnlyAlertOnce(isRepeat)
            .addExtras(Bundle().apply { putString(NEWS, news.name) })
            // Where the phone hides private content on its locked screen, this shows instead.
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(
                notification().setContentTitle(context.getString(R.string.grnetlab_notices_locked)).build(),
            )
            .build()
    }

    private fun notification() = Notification.Builder(context, STATUS_CHANNEL)
        .setSmallIcon(R.drawable.grnetlab_ic_notice)
        .setCategory(Notification.CATEGORY_STATUS)

    /** The launcher's own intent: upstream shows an open signing again only for that one (`showOpenSigning`). */
    private fun openAsTheIconDoes(): PendingIntent? =
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { launcher ->
            PendingIntent.getActivity(
                context,
                0,
                launcher,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

    private val StatusNews.text: Int
        get() = when (this) {
            StatusNews.REVOKED -> R.string.grnetlab_notices_revoked
            StatusNews.SUSPENDED -> R.string.grnetlab_notices_suspended
            StatusNews.UNRECOGNISED -> R.string.grnetlab_notices_unrecognised
            StatusNews.WORKS_AGAIN -> R.string.grnetlab_notices_works_again
        }

    private companion object {
        /** One for each document, which is the notification's tag. */
        const val NOTICE_ID = 1
        const val NEWS = "grnetlab.news"
    }
}

/** Under this name the phone's settings list our notices, and the user can switch off these alone. */
internal const val STATUS_CHANNEL = "grnetlab_document_status"

/** Made again each time: Android keeps the user's choices, and the name follows the app's language. */
internal fun NotificationManager.createStatusChannel(context: Context) = createNotificationChannel(
    NotificationChannel(
        STATUS_CHANNEL,
        context.getString(R.string.grnetlab_notices_channel),
        NotificationManager.IMPORTANCE_DEFAULT,
    ),
)
