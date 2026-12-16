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

package com.adobe.marketing.mobile.notificationbuilder.internal.templates

import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplatePropertyKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplateStateKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.HostDataKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.PushPayloadKeys
import com.adobe.marketing.mobile.notificationbuilder.internal.util.NotificationData

/**
 * Represents the AJO "ajo_timer" push template: a countdown that switches to alternate content when
 * it ends.
 *
 * The [adb_template_properties] blob sets the end time ([adb_timer_end], epoch seconds) or a duration
 * ([adb_timer_duration], seconds from the first display), the countdown color and the expired
 * title/body/image. Each expired field falls back to the live content.
 *
 * A duration-based end time is resolved once and round-tripped as template state
 * ([AJOTemplateStateKeys.TIMER_END]) so a re-render keeps the same end. The expiry re-render sets
 * [AJOTemplateStateKeys.TIMER_EXPIRED].
 *
 * @param clock returns the current time in epoch milliseconds
 */
internal class AJOTimerPushTemplate(
    data: NotificationData,
    clock: () -> Long = System::currentTimeMillis
) : AEPPushTemplate(data) {

    // Countdown end time in epoch milliseconds, or null when the payload sets neither end nor duration
    internal val endTimeMillis: Long?

    // Hex color of the countdown text without the leading "#", or null for the default color
    internal val timerColor: String?

    internal val expiredTitle: String
    internal val expiredBody: String
    internal val expiredImageUrl: String?

    // Scale type for the image. Defaults to CENTER_CROP.
    internal val imgScaleType: String

    // True when this build is the expiry re-render scheduled by a previous build
    internal val isExpiryRerender: Boolean

    // True when the countdown has ended (expiry re-render, or an end time already in the past)
    internal val isExpired: Boolean

    // The host's notification id, used to check that the notification is still shown on expiry
    internal val notificationId: Int?

    init {
        val props = parseAjoTemplateProperties(data.getString(PushPayloadKeys.AJO_TEMPLATE_PROPERTIES))
        val now = clock()
        val endSeconds = props?.optLongOrNull(AJOTemplatePropertyKeys.TIMER_END)
            ?: data.getString(AJOTemplateStateKeys.TIMER_END)?.toLongOrNull()
        endTimeMillis = endSeconds?.let { it * MILLIS_PER_SECOND }
            ?: props?.optLongOrNull(AJOTemplatePropertyKeys.TIMER_DURATION)
                ?.takeIf { it > 0 }
                ?.let { now + it * MILLIS_PER_SECOND }
        timerColor = props?.optString(AJOTemplatePropertyKeys.TIMER_COLOR)
            ?.removePrefix("#")
            ?.takeIf { it.isNotEmpty() }
        expiredTitle = props?.optString(AJOTemplatePropertyKeys.EXPIRED_TITLE)
            ?.takeIf { it.isNotEmpty() } ?: title
        expiredBody = props?.optString(AJOTemplatePropertyKeys.EXPIRED_BODY)
            ?.takeIf { it.isNotEmpty() } ?: body
        expiredImageUrl = props?.optString(AJOTemplatePropertyKeys.EXPIRED_IMAGE)
            ?.takeIf { it.isNotEmpty() } ?: imageUrl
        imgScaleType = props?.optString(AJOTemplatePropertyKeys.IMAGE_SCALE_TYPE)
            ?.takeIf { it.isNotEmpty() }
            ?: AJOTemplatePropertyKeys.ScaleType.CENTER_CROP
        isExpiryRerender = data.getString(AJOTemplateStateKeys.TIMER_EXPIRED) == true.toString()
        isExpired = isExpiryRerender || (endTimeMillis != null && endTimeMillis <= now)
        notificationId = data.getString(HostDataKeys.NOTIFICATION_ID)?.toIntOrNull()
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
    }
}
