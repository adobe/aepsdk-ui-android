/*
  Copyright 2024 Adobe. All rights reserved.
  This file is licensed to you under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License. You may obtain a copy
  of the License at http://www.apache.org/licenses/LICENSE-2.0
  Unless required by applicable law or agreed to in writing, software distributed under
  the License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR REPRESENTATIONS
  OF ANY KIND, either express or implied. See the License for the specific language
  governing permissions and limitations under the License.
*/

package com.adobe.marketing.mobile.notificationbuilder.internal.ajo.builders

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.adobe.marketing.mobile.notificationbuilder.NotificationConstructionFailedException
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.LOG_TAG
import com.adobe.marketing.mobile.notificationbuilder.R
import com.adobe.marketing.mobile.notificationbuilder.internal.ajo.AJOTimer
import com.adobe.marketing.mobile.notificationbuilder.internal.ajo.NotificationChannelUtils
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.addAJOActionButtons
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setAJONotificationClickAction
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setAJONotificationDeleteAction
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setScaledRemoteViewImage
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setSmallIcon
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setSound
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOBigTextPushTemplate
import com.adobe.marketing.mobile.plugin.IPushTemplateTrackingProvider
import com.adobe.marketing.mobile.services.Log

/**
 * Object responsible for constructing a [NotificationCompat.Builder] object containing an
 * AJO big text ("ajo_bigtext") push template notification.
 *
 * Renders a BigText-style layout: collapsed shows title + short body + large icon; expanded shows
 * title + full long body ([AJOBigTextPushTemplate.expandedBodyText]) + large icon. There is no
 * hero image. The large icon scale type is applied by choosing between two pre-defined expanded
 * layouts, mirroring the pattern used by [AJOBasicNotificationBuilder] for the hero image.
 */
internal object AJOBigTextNotificationBuilder {
    private const val SELF_TAG = "AJOBigTextNotificationBuilder"

    @Throws(NotificationConstructionFailedException::class)
    fun construct(
        context: Context,
        pushTemplate: AJOBigTextPushTemplate,
        trackingProvider: IPushTemplateTrackingProvider
    ): NotificationCompat.Builder {
        Log.trace(LOG_TAG, SELF_TAG, "Building an AJO big text template push notification.")
        val hasTitle = pushTemplate.title.isNotEmpty()
        val hasBody = pushTemplate.body.isNotEmpty()
        if (!hasTitle && !hasBody && pushTemplate.largeIconUrl.isNullOrEmpty()) {
            throw NotificationConstructionFailedException(
                "An AJO big text notification needs at least a title, a body or a large icon."
            )
        }

        val timer = pushTemplate.timer
        if (timer != null && timer.isExpired()) {
            // already past the end time when received: show the expired state straight away
            return construct(context, AJOBigTextPushTemplate(AJOTimer.expiredData(pushTemplate.data, timer)), trackingProvider)
        }
        val packageName = context.packageName
        val smallLayout = RemoteViews(packageName, R.layout.ajo_push_template_collapsed)
        val expandedLayout = RemoteViews(packageName, R.layout.ajo_bigtext_push_template_expanded)

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelIdToUse = NotificationChannelUtils.createChannelIfRequired(context, notificationManager, pushTemplate)

        // set the title and body text. The collapsed state shows the short collapsed text while
        // the expanded state shows the full long body text (the flat adb_body key).
        smallLayout.setTextViewText(R.id.notification_title, pushTemplate.title)
        smallLayout.setTextViewText(R.id.notification_body, pushTemplate.collapsedText)
        expandedLayout.setTextViewText(R.id.notification_title, pushTemplate.title)
        expandedLayout.setTextViewText(R.id.notification_body_expanded, pushTemplate.body)

        // text is optional: remove the views that have nothing to show
        if (!hasTitle) {
            smallLayout.setViewVisibility(R.id.notification_title, View.GONE)
            expandedLayout.setViewVisibility(R.id.notification_title, View.GONE)
        }
        if (!hasBody) {
            smallLayout.setViewVisibility(R.id.notification_body, View.GONE)
            expandedLayout.setViewVisibility(R.id.notification_body_expanded, View.GONE)
        }

        // Render the large side icon inside the custom layout (next to the text). Always center
        // crop; hide the fit-center view. If there is no large icon (missing url or failed
        // download), hide the whole container so the text uses the full width instead of leaving
        // an empty gap.
        // size the large icon bitmap to the icon view (density-correct); always center-crop cover
        val largeIconSizePx = context.resources.getDimensionPixelSize(R.dimen.ajo_large_icon_size)
        smallLayout.setViewVisibility(R.id.large_icon_fit_center, View.GONE)
        smallLayout.setViewVisibility(R.id.large_icon_center_crop, View.VISIBLE)
        val smallIconShown = smallLayout.setScaledRemoteViewImage(
            pushTemplate.largeIconUrl,
            R.id.large_icon_center_crop,
            largeIconSizePx,
            largeIconSizePx,
            true
        )
        if (!smallIconShown) {
            smallLayout.setViewVisibility(R.id.large_icon_container, View.GONE)
        }
        expandedLayout.setViewVisibility(R.id.large_icon_center_crop, View.VISIBLE)
        val expandedIconShown = expandedLayout.setScaledRemoteViewImage(
            pushTemplate.largeIconUrl,
            R.id.large_icon_center_crop,
            largeIconSizePx,
            largeIconSizePx,
            true
        )
        if (!expandedIconShown) {
            expandedLayout.setViewVisibility(R.id.large_icon_container, View.GONE)
        }

        val timerActive = timer != null && AJOTimer.isSupported()
        if (timerActive) {
            AJOTimer.applyToLayouts(context, smallLayout, expandedLayout, timer!!, smallIconShown, expandedIconShown, pushTemplate.body.isNotEmpty())
        }

        val builder = NotificationCompat.Builder(context, channelIdToUse)
            .setTicker(pushTemplate.ticker)
            .setNumber(pushTemplate.badgeCount)
            .setAutoCancel(!pushTemplate.isNotificationSticky)
            .setOngoing(pushTemplate.isNotificationSticky)
            // show the timestamp ("now") in the header, like native
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(smallLayout)
            .setCustomBigContentView(expandedLayout)
            // small icon must be present, otherwise the notification will not be displayed.
            .setSmallIcon(context, pushTemplate.smallIcon, null)
            .setVisibility(pushTemplate.visibility.value)
            .setAJONotificationClickAction(
                trackingProvider,
                pushTemplate.actionUri,
                pushTemplate.actionType
            )
            .setAJONotificationDeleteAction(trackingProvider)

        // if not from intent, set custom sound. applies to API 25 and lower only as
        // API 26 and up set the sound on the notification channel.
        if (!pushTemplate.isFromIntent) {
            builder.setSound(context, pushTemplate.sound)
        }

        // below API 26 (no notification channels) priority is set on the builder
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVibrate(LongArray(0))
        }

        // add any action buttons defined for the notification
        builder.addAJOActionButtons(
            trackingProvider,
            pushTemplate.actionButtonsList
        )

        if (timerActive) {
            val expired = construct(
                context,
                AJOBigTextPushTemplate(AJOTimer.expiredData(pushTemplate.data, timer!!)),
                trackingProvider
            ).setOnlyAlertOnce(true).build()
            AJOTimer.scheduleExpiry(context, pushTemplate.data, timer, expired)
        }

        return builder
    }
}
