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
import androidx.core.app.NotificationCompat
import com.adobe.marketing.mobile.notificationbuilder.NotificationConstructionFailedException
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplateStateKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.LOG_TAG
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.addAJOInputAction
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOInputBoxPushTemplate
import com.adobe.marketing.mobile.plugin.IPushTemplateTrackingProvider
import com.adobe.marketing.mobile.services.Log

/**
 * Builds the AJO input box ("ajo_input") push template notification: an AJO basic notification
 * with an inline reply action.
 *
 * After a reply the host re-renders the notification with the text under
 * [AJOTemplateStateKeys.INPUT_TEXT]; that build shows the feedback text and no reply action.
 */
internal object AJOInputBoxNotificationBuilder {
    private const val SELF_TAG = "AJOInputBoxNotificationBuilder"

    @Throws(NotificationConstructionFailedException::class)
    fun construct(
        context: Context,
        pushTemplate: AJOInputBoxPushTemplate,
        trackingProvider: IPushTemplateTrackingProvider
    ): NotificationCompat.Builder {
        Log.trace(LOG_TAG, SELF_TAG, "Building an AJO input box push notification (submitted=${pushTemplate.isSubmitted}).")
        val builder = AJOBasicNotificationBuilder.construct(context, pushTemplate, trackingProvider)
            .setOnlyAlertOnce(true)
        if (!pushTemplate.isSubmitted) {
            builder.addAJOInputAction(trackingProvider, pushTemplate.inputLabel, pushTemplate.inputPlaceholder)
        }
        return builder
    }
}
