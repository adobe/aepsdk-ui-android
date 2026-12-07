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

package com.adobe.marketing.mobile.notificationbuilder

import java.util.concurrent.TimeUnit

/**
 * This object holds all constant values for handling out-of-the-box push template notifications
 */
object PushTemplateConstants {
    internal const val LOG_TAG = "PushTemplates"
    internal const val CACHE_BASE_DIR = "pushtemplates"
    internal const val PUSH_IMAGE_CACHE = "pushimagecache"

    internal const val DEFAULT_DELETE_ICON_NAME = "cross"

    /** Enum to denote the type of action  */
    internal enum class ActionType {
        DEEPLINK, WEBURL, DISMISS, OPENAPP, NONE
    }

    internal object ActionButtons {
        internal const val LABEL = "label"
        internal const val URI = "uri"
        internal const val TYPE = "type"
    }

    internal object RatingAction {
        internal const val URI = "uri"
        internal const val TYPE = "type"
    }

    object NotificationAction {
        const val DISMISSED = "Notification Dismissed"
        const val CLICKED = "Notification Clicked"
        const val INPUT_RECEIVED = "Input Received"
    }
    object TrackingKeys {
        const val ACTION_ID = "actionId"
        const val ACTION_URI = "actionUri"
    }

    internal object DefaultValues {
        // When no channel name is received from the push notification, this default channel name is used.
        // This will appear in the notification settings for the app.
        internal const val DEFAULT_CHANNEL_NAME = "General Notifications"
        internal const val SILENT_CHANNEL_NAME = "Silent Notifications"
        internal const val DEFAULT_CHANNEL_ID = "AEPSDKPushChannel"
        internal const val SILENT_NOTIFICATION_CHANNEL_ID = "AEPSDKSilentPushChannel"
        // Bounding box the downloaded images are scaled into (aspect preserved). Raised from
        // 300x200 to 720x720 so notification images stay sharp at the size they are displayed
        // (expanded images render up to ~256dp ≈ 670px on high-density screens). 720 caps the
        // longest edge, keeping typical images ~1MB and well within the RemoteViews/texture
        // limits, so sharpness improves without meaningful OOM risk.
        internal const val CAROUSEL_MAX_BITMAP_WIDTH = 720
        internal const val CAROUSEL_MAX_BITMAP_HEIGHT = 720
        // Absolute pixel caps for AJO template images, which are otherwise sized dynamically from
        // the device (display width + layout dimens). A symmetric 720x720 bounding box keeps the
        // produced RemoteViews bitmap memory- and Binder-safe: at full device width (~1080px) the
        // bitmap (~2-2.6 MB) trips the system "RemoteViews too large" warning ("might be stripped in
        // a future release"); 720 keeps a typical center_crop bitmap ~1.4 MB and well clear of that
        // ~2 MB threshold while staying visually sharp. The height cap only engages on very high
        // density screens (480dpi+, where 256dp exceeds 720px); on normal densities the layout
        // dimens (190dp / 256dp) drive the height.
        internal const val AJO_MAX_IMAGE_WIDTH_PX = 720
        internal const val AJO_MAX_IMAGE_HEIGHT_PX = 720
        internal const val AUTO_CAROUSEL_MODE = "auto"
        internal const val DEFAULT_MANUAL_CAROUSEL_MODE = "default"
        internal const val FILMSTRIP_CAROUSEL_MODE = "filmstrip"
        internal const val CAROUSEL_MINIMUM_IMAGE_COUNT = 3
        internal const val MANUAL_CAROUSEL_START_INDEX = 0
        internal const val FILMSTRIP_CAROUSEL_CENTER_INDEX = 1
        internal const val NO_CENTER_INDEX_SET = -1
        internal const val INPUT_BOX_DEFAULT_REPLY_TEXT = "Reply"
        internal const val PRODUCT_CATALOG_START_INDEX = 0
        internal const val PRODUCT_CATALOG_VERTICAL_LAYOUT = "vertical"
        internal const val ICON_TEMPLATE_MIN_IMAGE_COUNT = 3
        internal const val ICON_TEMPLATE_MAX_IMAGE_COUNT = 5

        // TODO: revisit this value. should cache time be configurable rather than have a static
        // value?
        internal val PUSH_NOTIFICATION_IMAGE_CACHE_EXPIRY_IN_MILLISECONDS: Long =
            TimeUnit.DAYS.toMillis(3) // 3 days
    }

    internal object MethodNames {
        internal const val SET_BACKGROUND_COLOR = "setBackgroundColor"
        internal const val SET_TEXT_COLOR = "setTextColor"
    }

    internal object FriendlyViewNames {
        internal const val NOTIFICATION_BACKGROUND = "notification background"
        internal const val NOTIFICATION_TITLE = "notification title"
        internal const val NOTIFICATION_BODY_TEXT = "notification body text"
        internal const val CTA_BUTTON = "product catalog cta button"
        internal const val TIMER_TEXT = "Timer Text"
    }

    object PushPayloadKeys {
        const val TEMPLATE_TYPE = "adb_template_type"
        const val AJO_TEMPLATE_PROPERTIES = "adb_template_properties"
        const val TITLE = "adb_title"
        const val BODY = "adb_body"
        const val SOUND = "adb_sound"
        const val BADGE_COUNT = "adb_n_count"
        const val VISIBILITY = "adb_n_visibility"
        const val PRIORITY = "adb_n_priority"
        const val CHANNEL_ID = "adb_channel_id"
        const val LEGACY_SMALL_ICON = "adb_icon"
        const val SMALL_ICON = "adb_small_icon"
        const val LARGE_ICON = "adb_large_icon"
        const val IMAGE_URL = "adb_image"
        const val TAG = "adb_tag"
        const val TICKER = "adb_ticker"
        const val STICKY = "adb_sticky"
        const val ACTION_TYPE = "adb_a_type"
        const val ACTION_URI = "adb_uri"
        const val ACTION_BUTTONS = "adb_act"
        const val VERSION = "adb_version"
        const val CAROUSEL_LAYOUT = "adb_car_layout"
        const val CAROUSEL_ITEMS = "adb_items"
        const val EXPANDED_BODY_TEXT = "adb_body_ex"
        const val BODY_TEXT_COLOR = "adb_clr_body"
        const val TITLE_TEXT_COLOR = "adb_clr_title"
        const val SMALL_ICON_COLOR = "adb_clr_icon"
        const val BACKGROUND_COLOR = "adb_clr_bg"
        const val REMIND_LATER_TEXT = "adb_rem_txt"
        const val REMIND_LATER_TIMESTAMP = "adb_rem_ts"
        const val REMIND_LATER_DURATION = "adb_rem_sec"
        const val CAROUSEL_OPERATION_MODE = "adb_car_mode"
        const val INPUT_BOX_HINT = "adb_input_txt"
        const val INPUT_BOX_FEEDBACK_TEXT = "adb_feedback_txt"
        const val INPUT_BOX_FEEDBACK_IMAGE = "adb_feedback_img"
        const val INPUT_BOX_RECEIVER_NAME = "adb_input_receiver"
        const val ZERO_BEZEL_COLLAPSED_STYLE = "adb_col_style"
        const val CATALOG_CTA_BUTTON_TEXT = "adb_cta_txt"
        const val CATALOG_CTA_BUTTON_COLOR = "adb_cta_clr"
        const val CATALOG_CTA_BUTTON_TEXT_COLOR = "adb_cta_txt_clr"
        const val CATALOG_CTA_BUTTON_URI = "adb_cta_uri"
        const val CATALOG_LAYOUT = "adb_display"
        const val CATALOG_ITEMS = "adb_items"
        const val RATING_UNSELECTED_ICON = "adb_rate_unselected_icon"
        const val RATING_SELECTED_ICON = "adb_rate_selected_icon"
        const val RATING_ACTIONS = "adb_rate_act"

        const val MULTI_ICON_ITEMS = "adb_items"
        const val MULTI_ICON_CLOSE_BUTTON = "adb_cancel_image"

        internal object TimerKeys {
            const val ALTERNATE_TITLE = "adb_title_alt"
            const val ALTERNATE_BODY = "adb_body_alt"
            const val ALTERNATE_EXPANDED_BODY = "adb_body_ex_alt"
            const val TIMER_COLOR = "adb_clr_tmr"
            const val ALTERNATE_IMAGE = "adb_image_alt"
            const val TIMER_DURATION = "adb_tmr_dur"
            const val TIMER_END_TIME = "adb_tmr_end"
        }
    }

    internal object CarouselItemKeys {
        internal const val IMAGE = "img"
        internal const val TEXT = "txt"
        internal const val URI = "uri"
    }

    internal object CatalogItemKeys {
        internal const val TITLE = "title"
        internal const val BODY = "body"
        internal const val IMAGE = "img"
        internal const val PRICE = "price"
        internal const val URI = "uri"
    }

    internal object CatalogActionIds {
        internal const val CTA_BUTTON_CLICKED = "cta_button_clicked"
        internal const val PRODUCT_IMAGE_CLICKED = "product_image_clicked"
    }

    internal object ProductRatingKeys {
        internal const val RATING_UNSELECTED = -1
    }

    object IntentActions {
        const val FILMSTRIP_LEFT_CLICKED = "filmstrip_left"
        const val FILMSTRIP_RIGHT_CLICKED = "filmstrip_right"
        const val REMIND_LATER_CLICKED = "remind_clicked"
        const val MANUAL_CAROUSEL_LEFT_CLICKED = "manual_left"
        const val MANUAL_CAROUSEL_RIGHT_CLICKED = "manual_right"
        const val INPUT_RECEIVED = "input_received"
        const val CATALOG_THUMBNAIL_CLICKED = "thumbnail_clicked"
        const val RATING_ICON_CLICKED = "rating_icon_clicked"
        const val SCHEDULED_NOTIFICATION_BROADCAST = "scheduled_notification_broadcast"
        const val TIMER_EXPIRED = "timer_expired"
        const val AJO_TIMER_EXPIRED = "ajo_timer_expired"
    }

    object IntentKeys {
        const val CENTER_IMAGE_INDEX = "centerImageIndex"
        const val CATALOG_ITEM_INDEX = "catalogItemIndex"
        const val RATING_SELECTED = "ratingSelected"
    }

    internal object MultiIconTemplateKeys {
        const val IMG = "img"
        const val URI = "uri"
        const val TYPE = "type"
    }

    // Plugin contract with the host (see Core IUiTemplatePlugin / PushInteraction). These values must
    // match the host's constants exactly; PluginContractTest pins them.
    internal object PushInteractionType {
        const val CONTENT_CLICK = "content_click"
        const val BUTTON_CLICK = "button_click"
        const val DISMISS = "dismiss"
    }

    // Reserved message-data keys added by the host.
    internal object HostDataKeys {
        const val MESSAGE_ID = "messageId"
        const val NOTIFICATION_ID = "notificationId"
    }

    // Keys for parsing the adb_template_properties JSON blob for AJO templates.
    // These are NOT top-level FCM keys — they are flat keys inside the parsed JSON object.
    // Only template-specific fields live here; general fields (title, body, image, version)
    // are read from the top-level flat FCM keys in [PushPayloadKeys].
    internal object AJOTemplatePropertyKeys {
        // Basic template: scale type applied to the expanded hero image.
        internal const val IMAGE_SCALE_TYPE = "adb_image_scale_type"

        // BigText template: short text shown in the collapsed state.
        internal const val COLLAPSED_TEXT = "adb_collapsed_text"

        // BigText template: large side icon url.
        internal const val LARGE_ICON = "adb_large_icon"

        // Optional timer add-on, valid on every AJO template. JSON object, see [TimerConfigKeys].
        internal const val TIMER = "adb_timer"

        internal object TimerConfigKeys {
            // seconds from the moment the notification is built
            internal const val DURATION = "duration"

            // absolute unix time in seconds, takes precedence over duration
            internal const val END_TIME = "end_time"

            // hex colour of the count-down text, with or without the leading #
            internal const val COLOR = "color"

            // text size of the count-down in sp, 12 to 24. A bigger timer takes room from the title row
            internal const val SIZE = "size"

            // where the count-down sits: title (default) or body
            internal const val POSITION = "position"
            internal const val EXPIRED_TITLE = "expired_title"
            internal const val EXPIRED_BODY = "expired_body"
        }

        internal object TimerPosition {
            internal const val TITLE = "title"
            internal const val BODY = "body"
        }

        internal object ScaleType {
            internal const val CENTER_CROP = "center_crop"
            internal const val FIT_CENTER = "fit_center"
        }
    }
}
