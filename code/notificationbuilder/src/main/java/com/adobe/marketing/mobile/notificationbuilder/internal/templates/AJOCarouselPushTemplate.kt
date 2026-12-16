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
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.CarouselItemKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.LOG_TAG
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.PushPayloadKeys
import com.adobe.marketing.mobile.notificationbuilder.internal.util.NotificationData
import com.adobe.marketing.mobile.services.Log
import org.json.JSONArray
import org.json.JSONException

/**
 * Represents the AJO "ajo_carousel" push template.
 *
 * General fields are parsed by [AEPPushTemplate] from the flat FCM keys. The
 * [adb_template_properties] blob carries the carousel mode ([adb_carousel_mode], "auto" by default),
 * the items ([adb_carousel_items], a JSON array of {"img", "txt", "uri"}) and the optional
 * [adb_image_scale_type]. A manual carousel round-trips the index of the shown image as template
 * state ([AJOTemplateStateKeys.CAROUSEL_INDEX]).
 */
internal class AJOCarouselPushTemplate(data: NotificationData) : AEPPushTemplate(data) {

    /**
     * A single carousel item.
     *
     * @property imageUrl the image url (required)
     * @property captionText optional caption shown under the image
     * @property interactionUri optional uri opened when the image is tapped
     */
    internal data class CarouselItem(
        val imageUrl: String,
        val captionText: String?,
        val interactionUri: String?
    )

    private val SELF_TAG = "AJOCarouselPushTemplate"

    // "auto" or "manual"; anything else is treated as auto
    internal val carouselMode: String

    // Scale type for the carousel images. Defaults to CENTER_CROP.
    internal val imgScaleType: String

    // Items with an image url, in payload order
    internal val carouselItems: List<CarouselItem>

    // Manual carousel: index of the image to show, from the re-render state (0 by default)
    internal val currentIndex: Int

    internal val isManual: Boolean
        get() = carouselMode == AJOTemplatePropertyKeys.CarouselMode.MANUAL

    init {
        val props = parseAjoTemplateProperties(data.getString(PushPayloadKeys.AJO_TEMPLATE_PROPERTIES))
        carouselMode = props?.optString(AJOTemplatePropertyKeys.CAROUSEL_MODE)
            ?.takeIf { it.isNotEmpty() }
            ?: AJOTemplatePropertyKeys.CarouselMode.AUTO
        imgScaleType = props?.optString(AJOTemplatePropertyKeys.IMAGE_SCALE_TYPE)
            ?.takeIf { it.isNotEmpty() }
            ?: AJOTemplatePropertyKeys.ScaleType.CENTER_CROP
        carouselItems = parseItems(props?.optString(AJOTemplatePropertyKeys.CAROUSEL_ITEMS))
        currentIndex = data.getString(AJOTemplateStateKeys.CAROUSEL_INDEX)?.toIntOrNull() ?: 0
    }

    private fun parseItems(raw: String?): List<CarouselItem> {
        if (raw.isNullOrEmpty()) return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                val image = item.optString(CarouselItemKeys.IMAGE).takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                CarouselItem(
                    image,
                    item.optString(CarouselItemKeys.TEXT).takeIf { it.isNotEmpty() },
                    item.optString(CarouselItemKeys.URI).takeIf { it.isNotEmpty() }
                )
            }
        } catch (e: JSONException) {
            Log.warning(LOG_TAG, SELF_TAG, "Failed to parse carousel items: ${e.localizedMessage}")
            emptyList()
        }
    }
}
