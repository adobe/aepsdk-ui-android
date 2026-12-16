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

package com.adobe.marketing.mobile.notificationbuilder.internal

/**
 * Enum class representing the different types of out-of-the-box push templates.
 */
internal enum class PushTemplateType(val value: String) {
    BASIC("basic"),
    CAROUSEL("car"),
    INPUT_BOX("input"),
    ZERO_BEZEL("zb"),
    PRODUCT_RATING("rate"),
    PRODUCT_CATALOG("cat"),
    MULTI_ICON("icon"),
    TIMER("timer"),
    AJO_BASIC("ajo_basic"),
    AJO_BIG_TEXT("ajo_bigtext"),
    AJO_CAROUSEL("ajo_carousel"),
    AJO_TIMER("ajo_timer"),
    AJO_INPUT_BOX("ajo_input"),
    UNKNOWN("unknown");

    companion object {
        /**
         * Returns the [PushTemplateType] for the given string value.
         * @param value the string value to convert to [PushTemplateType]
         * @return the [PushTemplateType] for the given string value
         */
        @JvmStatic
        fun fromString(value: String?): PushTemplateType {
            return when (value) {
                "basic" -> BASIC
                "car" -> CAROUSEL
                "input" -> INPUT_BOX
                "zb" -> ZERO_BEZEL
                "cat" -> PRODUCT_CATALOG
                "rate" -> PRODUCT_RATING
                "icon" -> MULTI_ICON
                "timer" -> TIMER
                "ajo_basic" -> AJO_BASIC
                "ajo_bigtext" -> AJO_BIG_TEXT
                "ajo_carousel" -> AJO_CAROUSEL
                "ajo_timer" -> AJO_TIMER
                "ajo_input" -> AJO_INPUT_BOX
                else -> UNKNOWN
            }
        }
    }
}
