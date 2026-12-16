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
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.adobe.marketing.mobile.notificationbuilder.NotificationConstructionFailedException
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplatePropertyKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplateStateKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.DefaultValues
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.LOG_TAG
import com.adobe.marketing.mobile.notificationbuilder.R
import com.adobe.marketing.mobile.notificationbuilder.internal.PushTemplateImageUtils
import com.adobe.marketing.mobile.notificationbuilder.internal.ajo.AJONotificationBuilderUtils
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.ajoActionUri
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setAJOViewClickAction
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setAJOViewRerenderAction
import com.adobe.marketing.mobile.notificationbuilder.internal.extensions.setScaledRemoteViewImage
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOCarouselPushTemplate
import com.adobe.marketing.mobile.plugin.IPushTemplateTrackingProvider
import com.adobe.marketing.mobile.services.Log

/**
 * Builds the AJO carousel ("ajo_carousel") push template notification.
 *
 * - **auto**: every image that loads is added to a `ViewFlipper` the system flips on its own.
 * - **manual**: one image is shown with left/right arrows. An arrow tap asks the host to re-render
 *   the notification with the next index as template state ([AJOTemplateStateKeys.CAROUSEL_INDEX]).
 *
 * Tapping an image opens that item's uri, or the notification's action when the item has none.
 * Fewer than [DefaultValues.AJO_CAROUSEL_MIN_IMAGES] loadable images fails the build so the host
 * falls back to a basic notification.
 */
internal object AJOCarouselNotificationBuilder {
    private const val SELF_TAG = "AJOCarouselNotificationBuilder"

    @Throws(NotificationConstructionFailedException::class)
    fun construct(
        context: Context,
        pushTemplate: AJOCarouselPushTemplate,
        trackingProvider: IPushTemplateTrackingProvider
    ): NotificationCompat.Builder {
        Log.trace(LOG_TAG, SELF_TAG, "Building an AJO ${pushTemplate.carouselMode} carousel push notification.")
        val items = pushTemplate.carouselItems
        if (items.size < DefaultValues.AJO_CAROUSEL_MIN_IMAGES) {
            throw NotificationConstructionFailedException(
                "AJO carousel needs at least ${DefaultValues.AJO_CAROUSEL_MIN_IMAGES} items, found ${items.size}."
            )
        }

        val packageName = context.packageName
        val smallLayout = RemoteViews(packageName, R.layout.ajo_push_template_collapsed)
        val expandedLayout = RemoteViews(packageName, R.layout.ajo_carousel_push_template_expanded)

        smallLayout.setTextViewText(R.id.notification_title, pushTemplate.title)
        smallLayout.setTextViewText(R.id.notification_body, pushTemplate.body)
        smallLayout.setViewVisibility(R.id.large_icon_container, View.GONE)
        expandedLayout.setTextViewText(R.id.notification_title, pushTemplate.title)
        expandedLayout.setTextViewText(R.id.notification_body_expanded, pushTemplate.body)

        val (widthPx, heightPx) = AJONotificationBuilderUtils.imageBoxSizePx(context)
        val coverCrop = pushTemplate.imgScaleType != AJOTemplatePropertyKeys.ScaleType.FIT_CENTER
        val defaultUri = ajoActionUri(pushTemplate.actionUri, pushTemplate.actionType)

        if (pushTemplate.isManual) {
            buildManual(context, pushTemplate, expandedLayout, trackingProvider, widthPx, heightPx, coverCrop, defaultUri)
        } else {
            buildAuto(packageName, pushTemplate, expandedLayout, trackingProvider, widthPx, heightPx, coverCrop, defaultUri)
        }

        return AJONotificationBuilderUtils
            .createBaseBuilder(context, pushTemplate, smallLayout, expandedLayout, trackingProvider)
    }

    private fun buildAuto(
        packageName: String,
        pushTemplate: AJOCarouselPushTemplate,
        expandedLayout: RemoteViews,
        trackingProvider: IPushTemplateTrackingProvider,
        widthPx: Int,
        heightPx: Int,
        coverCrop: Boolean,
        defaultUri: String?
    ) {
        var loaded = 0
        pushTemplate.carouselItems.forEach { item ->
            val itemLayout = RemoteViews(packageName, R.layout.ajo_carousel_item)
            if (!itemLayout.setScaledRemoteViewImage(item.imageUrl, R.id.ajo_carousel_item_image, widthPx, heightPx, coverCrop)) {
                Log.warning(LOG_TAG, SELF_TAG, "Skipping carousel image that failed to load: ${item.imageUrl}")
                return@forEach
            }
            item.captionText?.let {
                itemLayout.setTextViewText(R.id.ajo_carousel_item_caption, it)
                itemLayout.setViewVisibility(R.id.ajo_carousel_item_caption, View.VISIBLE)
            }
            itemLayout.setAJOViewClickAction(trackingProvider, R.id.ajo_carousel_item_image, item.interactionUri ?: defaultUri)
            expandedLayout.addView(R.id.ajo_carousel_view_flipper, itemLayout)
            loaded++
        }
        if (loaded < DefaultValues.AJO_CAROUSEL_MIN_IMAGES) {
            throw NotificationConstructionFailedException(
                "Only $loaded AJO carousel images loaded, at least ${DefaultValues.AJO_CAROUSEL_MIN_IMAGES} are needed."
            )
        }
        expandedLayout.setViewVisibility(R.id.ajo_carousel_view_flipper, View.VISIBLE)
    }

    private fun buildManual(
        context: Context,
        pushTemplate: AJOCarouselPushTemplate,
        expandedLayout: RemoteViews,
        trackingProvider: IPushTemplateTrackingProvider,
        widthPx: Int,
        heightPx: Int,
        coverCrop: Boolean,
        defaultUri: String?
    ) {
        val items = pushTemplate.carouselItems
        // only the shown image is decoded; the download warms the cache for the arrow re-renders
        val downloaded = PushTemplateImageUtils.cacheImages(items.map { it.imageUrl })
        if (downloaded < DefaultValues.AJO_CAROUSEL_MIN_IMAGES) {
            throw NotificationConstructionFailedException(
                "Only $downloaded AJO carousel images downloaded, at least ${DefaultValues.AJO_CAROUSEL_MIN_IMAGES} are needed."
            )
        }
        val count = items.size
        val index = Math.floorMod(pushTemplate.currentIndex, count)
        val item = items[index]
        if (!expandedLayout.setScaledRemoteViewImage(item.imageUrl, R.id.ajo_carousel_image, widthPx, heightPx, coverCrop)) {
            throw NotificationConstructionFailedException("AJO carousel image at index $index failed to load.")
        }
        expandedLayout.setViewVisibility(R.id.ajo_carousel_image, View.VISIBLE)
        expandedLayout.setAJOViewClickAction(trackingProvider, R.id.ajo_carousel_image, item.interactionUri ?: defaultUri)
        item.captionText?.let {
            expandedLayout.setTextViewText(R.id.ajo_carousel_caption, it)
            expandedLayout.setViewVisibility(R.id.ajo_carousel_caption, View.VISIBLE)
        }

        val previous = Math.floorMod(index - 1, count)
        val next = Math.floorMod(index + 1, count)
        if (expandedLayout.setAJOViewRerenderAction(
                trackingProvider,
                R.id.ajo_carousel_left,
                mapOf(AJOTemplateStateKeys.CAROUSEL_INDEX to previous.toString())
            )
        ) {
            expandedLayout.setViewVisibility(R.id.ajo_carousel_left, View.VISIBLE)
        }
        if (expandedLayout.setAJOViewRerenderAction(
                trackingProvider,
                R.id.ajo_carousel_right,
                mapOf(AJOTemplateStateKeys.CAROUSEL_INDEX to next.toString())
            )
        ) {
            expandedLayout.setViewVisibility(R.id.ajo_carousel_right, View.VISIBLE)
        }
    }
}
