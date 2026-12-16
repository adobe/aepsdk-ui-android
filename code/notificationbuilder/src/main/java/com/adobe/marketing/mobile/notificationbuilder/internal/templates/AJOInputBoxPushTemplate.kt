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
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.DefaultValues
import com.adobe.marketing.mobile.notificationbuilder.internal.util.NotificationData

/**
 * Represents the AJO "ajo_input" push template: the basic layout plus an inline reply action.
 *
 * The [adb_template_properties] blob sets the reply action label ([adb_input_label]), the input
 * placeholder ([adb_input_placeholder]) and the text shown after the user replies
 * ([adb_input_feedback]). On the re-render that follows a reply, the entered text arrives under
 * [AJOTemplateStateKeys.INPUT_TEXT]; the body then shows the feedback text.
 */
internal class AJOInputBoxPushTemplate(data: NotificationData) : AJOBasicPushTemplate(data) {

    internal val inputLabel: String
    internal val inputPlaceholder: String?
    internal val feedbackText: String

    // The text the user submitted, present only on the re-render after a reply
    internal val submittedText: String?

    internal val isSubmitted: Boolean
        get() = submittedText != null

    init {
        inputLabel = props?.optString(AJOTemplatePropertyKeys.INPUT_LABEL)
            ?.takeIf { it.isNotEmpty() } ?: DefaultValues.AJO_INPUT_LABEL
        inputPlaceholder = props?.optString(AJOTemplatePropertyKeys.INPUT_PLACEHOLDER)
            ?.takeIf { it.isNotEmpty() }
        feedbackText = props?.optString(AJOTemplatePropertyKeys.INPUT_FEEDBACK)
            ?.takeIf { it.isNotEmpty() } ?: DefaultValues.AJO_INPUT_FEEDBACK
        submittedText = data.getString(AJOTemplateStateKeys.INPUT_TEXT)?.takeIf { it.isNotBlank() }
        if (isSubmitted) {
            body = feedbackText
        }
    }
}
