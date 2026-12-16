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

package com.adobe.marketing.mobile.notificationbuilder

import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.HostDataKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.PushInteractionType
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.RemindLaterKeys
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the string contract shared with the host SDK (Messaging) through Core's IUiTemplatePlugin.
 * Neither SDK depends on the other, so the values are duplicated. Messaging has an identical
 * fixture in its own PluginContractTest; changing a value here requires the same change there.
 */
class PluginContractTest {

    // Keep identical to the fixture in aepsdk-messaging-android PluginContractTest.
    private val expectedInteractionTypes = mapOf(
        "CONTENT_CLICK" to "content_click",
        "BUTTON_CLICK" to "button_click",
        "DISMISS" to "dismiss",
        "INPUT_SUBMIT" to "input_submit",
        "RERENDER" to "rerender",
        "REMIND_LATER" to "remind_later"
    )

    // Keep identical to the fixture in aepsdk-messaging-android PluginContractTest.
    private val expectedReservedKeys = mapOf(
        "MESSAGE_ID" to "messageId",
        "NOTIFICATION_ID" to "notificationId"
    )

    // Keep identical to the fixture in aepsdk-messaging-android PluginContractTest.
    private val expectedRemindLaterKeys = mapOf(
        "REMIND_AT" to "adb_remind_at",
        "REMIND_AFTER" to "adb_remind_after"
    )

    @Test
    fun `interaction type strings match the shared contract`() {
        assertEquals(
            expectedInteractionTypes,
            mapOf(
                "CONTENT_CLICK" to PushInteractionType.CONTENT_CLICK,
                "BUTTON_CLICK" to PushInteractionType.BUTTON_CLICK,
                "DISMISS" to PushInteractionType.DISMISS,
                "INPUT_SUBMIT" to PushInteractionType.INPUT_SUBMIT,
                "RERENDER" to PushInteractionType.RERENDER,
                "REMIND_LATER" to PushInteractionType.REMIND_LATER
            )
        )
    }

    @Test
    fun `reserved message-data keys match the shared contract`() {
        assertEquals(
            expectedReservedKeys,
            mapOf(
                "MESSAGE_ID" to HostDataKeys.MESSAGE_ID,
                "NOTIFICATION_ID" to HostDataKeys.NOTIFICATION_ID
            )
        )
    }

    @Test
    fun `remind later state keys match the shared contract`() {
        assertEquals(
            expectedRemindLaterKeys,
            mapOf(
                "REMIND_AT" to RemindLaterKeys.REMIND_AT,
                "REMIND_AFTER" to RemindLaterKeys.REMIND_AFTER
            )
        )
    }
}
