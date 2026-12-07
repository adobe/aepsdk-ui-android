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

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplatePropertyKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.HostDataKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.IntentActions
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.LOG_TAG
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.PushPayloadKeys
import com.adobe.marketing.mobile.notificationbuilder.R
import com.adobe.marketing.mobile.notificationbuilder.internal.PendingIntentUtils
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setTimerTextColor
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.parseAjoTemplateProperties
import com.adobe.marketing.mobile.notificationbuilder.internal.util.MapData
import com.adobe.marketing.mobile.notificationbuilder.internal.util.NotificationData
import com.adobe.marketing.mobile.services.Log
import com.adobe.marketing.mobile.util.TimeUtils
import org.json.JSONObject

/**
 * Optional timer add-on for the AJO templates, configured by the `adb_timer` object inside the
 * `adb_template_properties` blob. A timer is not a template of its own: it adds a count-down
 * container to the existing AJO Basic / Big Text layouts.
 *
 * @property expiryTimeSeconds unix time, in seconds, when the count-down reaches zero
 * @property color hex colour (no leading `#`) of the count-down text, or null for the default
 * @property sizeSp text size of the count-down in sp, or null for the default
 * @property position [AJOTemplatePropertyKeys.TimerPosition] of the count-down, title by default
 * @property expiredTitle title shown once the timer has expired, null keeps the original title
 * @property expiredBody body shown once the timer has expired, null keeps the original body
 */
internal class AJOTimerConfig(
    val expiryTimeSeconds: Long,
    val color: String?,
    val sizeSp: Float?,
    val position: String,
    val expiredTitle: String?,
    val expiredBody: String?
) {
    fun isExpired(nowSeconds: Long = TimeUtils.getUnixTimeInSeconds()): Boolean = nowSeconds >= expiryTimeSeconds

    companion object {
        const val DEFAULT_SIZE_SP = 14f
        const val MIN_SIZE_SP = 12f
        const val MAX_SIZE_SP = 24f

        /**
         * Parses the timer config from the AJO template properties, or returns null when no
         * (valid) timer is configured. `end_time` wins over `duration` when both are present.
         */
        fun from(
            props: JSONObject?,
            nowSeconds: Long = TimeUtils.getUnixTimeInSeconds()
        ): AJOTimerConfig? {
            val timer = props?.optJSONObject(AJOTemplatePropertyKeys.TIMER) ?: return null
            val keys = AJOTemplatePropertyKeys.TimerConfigKeys
            val endTime = timer.optLong(keys.END_TIME, 0L)
            val duration = timer.optLong(keys.DURATION, 0L)
            val expiry = when {
                endTime > 0 -> endTime
                duration > 0 -> nowSeconds + duration
                else -> return null
            }
            fun text(key: String) = timer.optString(key).takeIf { it.isNotEmpty() }
            return AJOTimerConfig(
                expiryTimeSeconds = expiry,
                color = text(keys.COLOR)?.removePrefix("#"),
                sizeSp = text(keys.SIZE)?.toFloatOrNull()?.coerceIn(MIN_SIZE_SP, MAX_SIZE_SP),
                position = if (text(keys.POSITION)?.lowercase() == AJOTemplatePropertyKeys.TimerPosition.BODY) {
                    AJOTemplatePropertyKeys.TimerPosition.BODY
                } else {
                    AJOTemplatePropertyKeys.TimerPosition.TITLE
                },
                expiredTitle = text(keys.EXPIRED_TITLE),
                expiredBody = text(keys.EXPIRED_BODY)
            )
        }
    }
}

internal object AJOTimer {
    private const val SELF_TAG = "AJOTimer"

    // Fire just before zero so the count-down never renders a negative value while the
    // expired view is being swapped in.
    private const val EXPIRY_LEAD_MS = 500L

    const val EXTRA_NOTIFICATION = "ajo_timer_notification"
    const val EXTRA_NOTIFICATION_ID = "ajo_timer_notification_id"

    // setChronometerCountDown needs API 24
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N

    /** Shows the count-down container in both layouts and starts it. */
    fun applyToLayouts(
        context: Context,
        smallLayout: RemoteViews,
        expandedLayout: RemoteViews,
        timer: AJOTimerConfig,
        largeIconInSmall: Boolean = false,
        largeIconInExpanded: Boolean = false,
        hasBody: Boolean = true
    ) {
        // the body position needs a body line to sit beside, otherwise fall back to the title row
        val inBody = timer.position == AJOTemplatePropertyKeys.TimerPosition.BODY && hasBody
        val timerId = if (inBody) R.id.timer_text_body else R.id.timer_text
        val remainingMillis = (timer.expiryTimeSeconds - TimeUtils.getUnixTimeInSeconds()) * 1000
        val base = SystemClock.elapsedRealtime() + remainingMillis
        val sizeScale = (timer.sizeSp ?: AJOTimerConfig.DEFAULT_SIZE_SP) / AJOTimerConfig.DEFAULT_SIZE_SP
        // the reserved width is sized for the default text, grow it with the timer
        val reservedWidthPx = (context.resources.getDimensionPixelSize(R.dimen.ajo_timer_reserved_width) * sizeScale).toInt()
        val iconWidthPx = context.resources.getDimensionPixelSize(R.dimen.ajo_large_icon_size)
        val iconGapPx = context.resources.getDimensionPixelSize(R.dimen.ajo_timer_icon_gap)
        for ((layout, hasLargeIcon) in listOf(smallLayout to largeIconInSmall, expandedLayout to largeIconInExpanded)) {
            layout.setViewVisibility(timerId, View.VISIBLE)
            layout.setChronometerCountDown(timerId, true)
            layout.setChronometer(timerId, base, null, true)
            timer.color?.let { layout.setTimerTextColor(it, timerId) }
            timer.sizeSp?.let { layout.setTextViewTextSize(timerId, TypedValue.COMPLEX_UNIT_SP, it) }
            // the timer sits at the end of the row; step it clear of the large icon when one is shown
            if (hasLargeIcon) {
                layout.setViewPadding(timerId, 0, 0, iconWidthPx + iconGapPx, 0)
            }
            // keep the row the timer sits in clear of it
            if (inBody) {
                layout.setViewPadding(R.id.notification_body, 0, 0, reservedWidthPx, 0)
                layout.setViewPadding(R.id.notification_body_expanded, 0, 0, reservedWidthPx, 0)
            } else {
                layout.setViewPadding(R.id.notification_title, 0, 0, reservedWidthPx, 0)
            }
        }
    }

    /**
     * Returns the payload for the expired state: the expired title / body replace the originals,
     * the hero image is dropped and the timer is removed. The expired notification is parceled into
     * the alarm intent, which cannot carry a large bitmap, so it is text only.
     */
    fun expiredData(data: NotificationData, timer: AJOTimerConfig): MapData {
        val bundle = data.getBundle()
        val map = HashMap<String, String>()
        for (key in bundle.keySet()) {
            bundle.getString(key)?.let { map[key] = it }
        }
        timer.expiredTitle?.let { map[PushPayloadKeys.TITLE] = it }
        timer.expiredBody?.let { map[PushPayloadKeys.BODY] = it }
        map.remove(PushPayloadKeys.IMAGE_URL)

        val props = parseAjoTemplateProperties(map[PushPayloadKeys.AJO_TEMPLATE_PROPERTIES]) ?: JSONObject()
        props.remove(AJOTemplatePropertyKeys.TIMER)
        // Big Text shows a separate short text when collapsed, keep it in step with the body
        timer.expiredBody?.let { props.put(AJOTemplatePropertyKeys.COLLAPSED_TEXT, it) }
        map[PushPayloadKeys.AJO_TEMPLATE_PROPERTIES] = props.toString()
        return MapData(map)
    }

    /**
     * Schedules the already-built [expiredNotification] to replace the running one when the timer
     * ends. The host posts the running notification under the id it put in the payload, so the
     * receiver posts the expired one under the same id.
     */
    fun scheduleExpiry(
        context: Context,
        data: NotificationData,
        timer: AJOTimerConfig,
        expiredNotification: Notification
    ) {
        val notificationId = data.getString(HostDataKeys.NOTIFICATION_ID)?.toIntOrNull()
        if (notificationId == null) {
            Log.warning(
                LOG_TAG, SELF_TAG,
                "No notification id in the payload, the expired view cannot replace the notification."
            )
            return
        }
        try {
            val intent = Intent(IntentActions.AJO_TIMER_EXPIRED)
                .putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                .putExtra(EXTRA_NOTIFICATION, expiredNotification)
            PendingIntentUtils.scheduleNotificationAtMillis(
                context,
                intent,
                AJOTimerExpiryReceiver::class.java,
                timer.expiryTimeSeconds * 1000 - EXPIRY_LEAD_MS
            )
        } catch (e: Exception) {
            // the running notification must still be shown, only the expired swap is lost
            Log.warning(LOG_TAG, SELF_TAG, "Could not schedule the timer expiry: ${e.message}")
        }
    }
}
