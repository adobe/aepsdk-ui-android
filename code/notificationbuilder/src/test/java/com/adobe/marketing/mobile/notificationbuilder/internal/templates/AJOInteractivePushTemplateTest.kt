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

import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplateStateKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.HostDataKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.PushPayloadKeys
import com.adobe.marketing.mobile.notificationbuilder.internal.PushTemplateType
import com.adobe.marketing.mobile.notificationbuilder.internal.util.MapData
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AJOInteractivePushTemplateTest {

    private val now = 1_800_000_000_000L

    private fun data(
        type: PushTemplateType,
        props: JSONObject,
        vararg extra: Pair<String, String>
    ) = MapData(
        mutableMapOf(
            PushPayloadKeys.TEMPLATE_TYPE to type.value,
            PushPayloadKeys.VERSION to "1",
            PushPayloadKeys.TITLE to AJO_MOCKED_FLAT_TITLE,
            PushPayloadKeys.BODY to AJO_MOCKED_FLAT_BODY,
            PushPayloadKeys.IMAGE_URL to AJO_MOCKED_IMAGE_URL,
            PushPayloadKeys.AJO_TEMPLATE_PROPERTIES to props.toString()
        ).apply { putAll(extra) }
    )

    // --- remind later on ajo_basic ---

    @Test
    fun `basic template parses remind later fields from numbers and numeric strings`() {
        val template = AJOBasicPushTemplate(
            data(
                PushTemplateType.AJO_BASIC,
                JSONObject()
                    .put("adb_remind_later_text", "Later")
                    .put("adb_remind_later_time", "1900000000")
                    .put("adb_remind_later_duration", 600)
            )
        )

        assertEquals("Later", template.remindLaterText)
        assertEquals(1_900_000_000L, template.remindLaterTimeSeconds)
        assertEquals(600L, template.remindLaterDurationSeconds)
    }

    @Test
    fun `basic template without remind later fields leaves them null`() {
        val template = AJOBasicPushTemplate(
            data(PushTemplateType.AJO_BASIC, JSONObject().put("adb_remind_later_time", "soon"))
        )

        assertNull(template.remindLaterText)
        assertNull(template.remindLaterTimeSeconds)
        assertNull(template.remindLaterDurationSeconds)
    }

    // --- carousel ---

    private fun items() = JSONArray()
        .put(JSONObject().put("img", "https://example.com/1.jpg").put("txt", "One").put("uri", "app://one"))
        .put(JSONObject().put("txt", "no image"))
        .put(JSONObject().put("img", "https://example.com/2.jpg"))

    @Test
    fun `carousel parses mode, items with images and the state index`() {
        val template = AJOCarouselPushTemplate(
            data(
                PushTemplateType.AJO_CAROUSEL,
                JSONObject().put("adb_carousel_mode", "manual").put("adb_carousel_items", items()),
                AJOTemplateStateKeys.CAROUSEL_INDEX to "1"
            )
        )

        assertTrue(template.isManual)
        assertEquals(
            listOf(
                AJOCarouselPushTemplate.CarouselItem("https://example.com/1.jpg", "One", "app://one"),
                AJOCarouselPushTemplate.CarouselItem("https://example.com/2.jpg", null, null)
            ),
            template.carouselItems
        )
        assertEquals(1, template.currentIndex)
        assertEquals("center_crop", template.imgScaleType)
    }

    @Test
    fun `carousel defaults to auto mode, index 0 and no items for malformed json`() {
        val template = AJOCarouselPushTemplate(
            data(PushTemplateType.AJO_CAROUSEL, JSONObject().put("adb_carousel_items", "[not json"))
        )

        assertFalse(template.isManual)
        assertEquals("auto", template.carouselMode)
        assertEquals(0, template.currentIndex)
        assertTrue(template.carouselItems.isEmpty())
    }

    // --- timer ---

    @Test
    fun `timer uses the absolute end time and strips the color hash`() {
        val template = AJOTimerPushTemplate(
            data(
                PushTemplateType.AJO_TIMER,
                JSONObject().put("adb_timer_end", now / 1000 + 60).put("adb_timer_duration", 5).put("adb_timer_color", "#FF0000")
            ),
            clock = { now }
        )

        assertEquals(now + 60_000, template.endTimeMillis)
        assertEquals("FF0000", template.timerColor)
        assertFalse(template.isExpired)
        assertFalse(template.isExpiryRerender)
    }

    @Test
    fun `timer resolves a duration from now and prefers the round-tripped end over it`() {
        val props = JSONObject().put("adb_timer_duration", 120)
        assertEquals(
            now + 120_000,
            AJOTimerPushTemplate(data(PushTemplateType.AJO_TIMER, props), clock = { now }).endTimeMillis
        )

        val rerendered = AJOTimerPushTemplate(
            data(PushTemplateType.AJO_TIMER, props, AJOTemplateStateKeys.TIMER_END to "${now / 1000 + 30}"),
            clock = { now }
        )
        assertEquals(now + 30_000, rerendered.endTimeMillis)
    }

    @Test
    fun `timer expired content falls back to the live content`() {
        val template = AJOTimerPushTemplate(
            data(PushTemplateType.AJO_TIMER, JSONObject().put("adb_timer_end", now / 1000 - 1)),
            clock = { now }
        )

        assertTrue(template.isExpired)
        assertEquals(AJO_MOCKED_FLAT_TITLE, template.expiredTitle)
        assertEquals(AJO_MOCKED_FLAT_BODY, template.expiredBody)
        assertEquals(AJO_MOCKED_IMAGE_URL, template.expiredImageUrl)
    }

    @Test
    fun `timer expiry re-render is expired and carries the host notification id`() {
        val template = AJOTimerPushTemplate(
            data(
                PushTemplateType.AJO_TIMER,
                JSONObject().put("adb_timer_duration", 60).put("adb_expired_title", "Ended").put("adb_expired_body", "Too late"),
                AJOTemplateStateKeys.TIMER_EXPIRED to "true",
                HostDataKeys.NOTIFICATION_ID to "42"
            ),
            clock = { now }
        )

        assertTrue(template.isExpiryRerender)
        assertTrue(template.isExpired)
        assertEquals("Ended", template.expiredTitle)
        assertEquals("Too late", template.expiredBody)
        assertEquals(42, template.notificationId)
    }

    // --- input box ---

    @Test
    fun `input box uses defaults and keeps the body before submit`() {
        val template = AJOInputBoxPushTemplate(data(PushTemplateType.AJO_INPUT_BOX, JSONObject()))

        assertEquals("Reply", template.inputLabel)
        assertNull(template.inputPlaceholder)
        assertFalse(template.isSubmitted)
        assertEquals(AJO_MOCKED_FLAT_BODY, template.body)
    }

    @Test
    fun `input box shows the feedback text after submit`() {
        val template = AJOInputBoxPushTemplate(
            data(
                PushTemplateType.AJO_INPUT_BOX,
                JSONObject().put("adb_input_label", "Answer").put("adb_input_placeholder", "Type here").put("adb_input_feedback", "Got it"),
                AJOTemplateStateKeys.INPUT_TEXT to "hello"
            )
        )

        assertEquals("Answer", template.inputLabel)
        assertEquals("Type here", template.inputPlaceholder)
        assertTrue(template.isSubmitted)
        assertEquals("hello", template.submittedText)
        assertEquals("Got it", template.body)
    }
}
