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

package com.adobe.marketing.mobile.notificationbuilder.internal.ajo.builders

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.adobe.marketing.mobile.notificationbuilder.NotificationConstructionFailedException
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplatePropertyKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplateStateKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.LOG_TAG
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.PushInteractionType
import com.adobe.marketing.mobile.notificationbuilder.R
import com.adobe.marketing.mobile.notificationbuilder.internal.ajo.AJONotificationBuilderUtils
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setScaledRemoteViewImage
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setTimerTextColor
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOTimerPushTemplate
import com.adobe.marketing.mobile.plugin.IPushTemplateTrackingProvider
import com.adobe.marketing.mobile.plugin.PushInteraction
import com.adobe.marketing.mobile.services.Log

/**
 * Builds the AJO timer ("ajo_timer") push template notification.
 *
 * While running, a countdown `Chronometer` (API 24+) is shown next to the title, and an alarm is
 * set for the end time that asks the host to re-render the notification with
 * [AJOTemplateStateKeys.TIMER_EXPIRED]. Once expired, the expired title, body and image are shown
 * without the countdown. If the user dismissed the notification before the alarm fired, the expiry
 * re-render fails so nothing is re-posted.
 */
internal object AJOTimerNotificationBuilder {
    private const val SELF_TAG = "AJOTimerNotificationBuilder"
    private const val MILLIS_PER_SECOND = 1000L

    @Throws(NotificationConstructionFailedException::class)
    fun construct(
        context: Context,
        pushTemplate: AJOTimerPushTemplate,
        trackingProvider: IPushTemplateTrackingProvider,
        clock: () -> Long = System::currentTimeMillis
    ): NotificationCompat.Builder {
        Log.trace(LOG_TAG, SELF_TAG, "Building an AJO timer push notification (expired=${pushTemplate.isExpired}).")
        val endTimeMillis = pushTemplate.endTimeMillis
        if (endTimeMillis == null && !pushTemplate.isExpiryRerender) {
            throw NotificationConstructionFailedException("AJO timer has neither an end time nor a duration.")
        }
        if (pushTemplate.isExpiryRerender) {
            val id = pushTemplate.notificationId
            if (id != null && !AJONotificationBuilderUtils.isNotificationActive(context, id)) {
                throw NotificationConstructionFailedException("AJO timer notification was dismissed; not re-posting on expiry.")
            }
        }

        val packageName = context.packageName
        val smallLayout = RemoteViews(packageName, R.layout.ajo_timer_push_template_collapsed)
        val expandedLayout = RemoteViews(packageName, R.layout.ajo_timer_push_template_expanded)

        val expired = pushTemplate.isExpired
        val title = if (expired) pushTemplate.expiredTitle else pushTemplate.title
        val body = if (expired) pushTemplate.expiredBody else pushTemplate.body
        val imageUrl = if (expired) pushTemplate.expiredImageUrl else pushTemplate.imageUrl
        smallLayout.setTextViewText(R.id.notification_title, title)
        smallLayout.setTextViewText(R.id.notification_body, body)
        expandedLayout.setTextViewText(R.id.notification_title, title)
        expandedLayout.setTextViewText(R.id.notification_body_expanded, body)

        if (!imageUrl.isNullOrEmpty()) {
            val (widthPx, heightPx) = AJONotificationBuilderUtils.imageBoxSizePx(context)
            val coverCrop = pushTemplate.imgScaleType != AJOTemplatePropertyKeys.ScaleType.FIT_CENTER
            if (expandedLayout.setScaledRemoteViewImage(imageUrl, R.id.ajo_timer_image, widthPx, heightPx, coverCrop)) {
                expandedLayout.setViewVisibility(R.id.ajo_timer_image, View.VISIBLE)
            }
        }

        if (!expired && endTimeMillis != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val base = SystemClock.elapsedRealtime() + (endTimeMillis - clock())
            listOf(smallLayout, expandedLayout).forEach { layout ->
                layout.setChronometer(R.id.ajo_timer_text, base, null, true)
                layout.setChronometerCountDown(R.id.ajo_timer_text, true)
                pushTemplate.timerColor?.let { layout.setTimerTextColor(it, R.id.ajo_timer_text) }
            }
        } else {
            smallLayout.setViewVisibility(R.id.ajo_timer_text, View.GONE)
            expandedLayout.setViewVisibility(R.id.ajo_timer_text, View.GONE)
        }

        val builder = AJONotificationBuilderUtils
            .createBaseBuilder(context, pushTemplate, smallLayout, expandedLayout, trackingProvider)

        if (!expired && endTimeMillis != null) {
            scheduleExpiry(context, trackingProvider, endTimeMillis)
        }
        return builder
    }

    private fun scheduleExpiry(
        context: Context,
        trackingProvider: IPushTemplateTrackingProvider,
        endTimeMillis: Long
    ) {
        val pendingIntent = trackingProvider.getPendingIntent(
            PushInteraction(
                PushInteractionType.RERENDER,
                templateExtras = mapOf(
                    AJOTemplateStateKeys.TIMER_EXPIRED to true.toString(),
                    AJOTemplateStateKeys.TIMER_END to (endTimeMillis / MILLIS_PER_SECOND).toString()
                )
            )
        )
        if (pendingIntent == null) {
            Log.warning(LOG_TAG, SELF_TAG, "Host has no re-render intent; the timer will not switch to its expired content.")
            return
        }
        AJONotificationBuilderUtils.scheduleAlarm(context, endTimeMillis, pendingIntent)
    }
}
