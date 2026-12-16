/*
  Copyright 2026 Adobe. All rights reserved.
  This file is licensed to you under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License. You may obtain a copy
  of the License at http://www.apache.org/licenses/LICENSE-2.0
  Unless required by applicable law or agreed to in writing, software distributed under
  the License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR REPRESENTATIONS
  OF ANY KIND, either express or implied. See the License for the specific language
  governing permissions and limitations under the License.
*/

package com.adobe.marketing.mobile.notificationbuilder.internal.ajo

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.DefaultValues
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.LOG_TAG
import com.adobe.marketing.mobile.notificationbuilder.R
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setAJONotificationClickAction
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setAJONotificationDeleteAction
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setSmallIcon
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setSound
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AEPPushTemplate
import com.adobe.marketing.mobile.plugin.IPushTemplateTrackingProvider
import com.adobe.marketing.mobile.services.Log

/**
 * Helpers shared by the interactive AJO template builders (carousel, timer).
 *
 * They hold the notification setup every AJO template applies (channel, header, custom views,
 * content tap and dismiss actions, sound and pre-O priority) and the expiry alarm used by the timer.
 */
internal object AJONotificationBuilderUtils {
    private const val SELF_TAG = "AJONotificationBuilderUtils"

    /**
     * Creates a [NotificationCompat.Builder] with the common AJO setup for [pushTemplate], using
     * [smallLayout] and [expandedLayout] as the collapsed and expanded custom views.
     *
     * Interactive templates are re-posted when the user interacts with them, so the notification
     * only alerts on its first post.
     */
    fun createBaseBuilder(
        context: Context,
        pushTemplate: AEPPushTemplate,
        smallLayout: RemoteViews,
        expandedLayout: RemoteViews,
        trackingProvider: IPushTemplateTrackingProvider
    ): NotificationCompat.Builder {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = NotificationChannelUtils.createChannelIfRequired(context, notificationManager, pushTemplate)

        val builder = NotificationCompat.Builder(context, channelId)
            .setTicker(pushTemplate.ticker)
            .setNumber(pushTemplate.badgeCount)
            .setAutoCancel(!pushTemplate.isNotificationSticky)
            .setOngoing(pushTemplate.isNotificationSticky)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(smallLayout)
            .setCustomBigContentView(expandedLayout)
            // small icon must be present, otherwise the notification will not be displayed.
            .setSmallIcon(context, pushTemplate.smallIcon, null)
            .setVisibility(pushTemplate.visibility.value)
            .setAJONotificationClickAction(trackingProvider, pushTemplate.actionUri, pushTemplate.actionType)
            .setAJONotificationDeleteAction(trackingProvider)

        // API 26 and up set the sound on the notification channel.
        if (!pushTemplate.isFromIntent) {
            builder.setSound(context, pushTemplate.sound)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVibrate(LongArray(0))
        }
        return builder
    }

    /**
     * Returns the pixel size of the fixed-height AJO image box (carousel, timer): the notification
     * width by the center-crop image height, each capped at the AJO image limits.
     */
    fun imageBoxSizePx(context: Context): Pair<Int, Int> {
        val width = minOf(
            context.resources.displayMetrics.widthPixels,
            DefaultValues.AJO_MAX_IMAGE_WIDTH_PX
        )
        val height = minOf(
            context.resources.getDimensionPixelSize(R.dimen.ajo_center_crop_image_height),
            DefaultValues.AJO_MAX_IMAGE_HEIGHT_PX
        )
        return width to height
    }

    /**
     * Returns whether the notification with [notificationId] is still shown. Below API 23 the
     * active notifications cannot be read, so it is assumed to be shown.
     */
    fun isNotificationActive(context: Context, notificationId: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return notificationManager.activeNotifications.any { it.id == notificationId }
    }

    /**
     * Schedules [operation] to fire at [triggerAtMillis] (epoch milliseconds): an exact alarm when
     * the app may use one, otherwise an inexact alarm that can fire a few minutes late.
     */
    fun scheduleAlarm(context: Context, triggerAtMillis: Long, operation: PendingIntent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager == null) {
            Log.warning(LOG_TAG, SELF_TAG, "AlarmManager unavailable; the alarm is not scheduled.")
            return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            }
        } catch (e: SecurityException) {
            Log.warning(LOG_TAG, SELF_TAG, "Unable to schedule the alarm: ${e.message}")
        }
    }
}
