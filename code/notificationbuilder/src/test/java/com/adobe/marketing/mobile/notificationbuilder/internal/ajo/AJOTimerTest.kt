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

package com.adobe.marketing.mobile.notificationbuilder.internal.ajo

import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplatePropertyKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.PushPayloadKeys
import com.adobe.marketing.mobile.notificationbuilder.internal.PushTemplateType
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOBasicPushTemplate
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOBigTextPushTemplate
import com.adobe.marketing.mobile.notificationbuilder.internal.util.MapData
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AJOTimerTest {

    private fun props(timerJson: String) = JSONObject("""{"adb_timer": $timerJson}""")

    @Test
    fun `no timer key returns null`() {
        assertNull(AJOTimerConfig.from(JSONObject("{}")))
        assertNull(AJOTimerConfig.from(null))
    }

    @Test
    fun `duration is relative to now`() {
        val config = AJOTimerConfig.from(props("""{"duration": 60}"""), nowSeconds = 1000)
        assertEquals(1060L, config!!.expiryTimeSeconds)
    }

    @Test
    fun `end_time wins over duration`() {
        val config = AJOTimerConfig.from(props("""{"duration": 60, "end_time": 5000}"""), nowSeconds = 1000)
        assertEquals(5000L, config!!.expiryTimeSeconds)
    }

    @Test
    fun `timer without duration or end_time is ignored`() {
        assertNull(AJOTimerConfig.from(props("""{"color": "FF0000"}""")))
        assertNull(AJOTimerConfig.from(props("""{"duration": 0}""")))
    }

    @Test
    fun `color has the leading hash stripped and expired text is read`() {
        val config = AJOTimerConfig.from(
            props("""{"duration": 10, "color": "#D32F2F", "expired_title": "Over", "expired_body": "Gone"}""")
        )!!
        assertEquals("D32F2F", config.color)
        assertEquals("Over", config.expiredTitle)
        assertEquals("Gone", config.expiredBody)
    }

    @Test
    fun `size is read and kept within the allowed range`() {
        assertEquals(20f, AJOTimerConfig.from(props("""{"duration": 10, "size": 20}"""))!!.sizeSp)
        assertEquals(24f, AJOTimerConfig.from(props("""{"duration": 10, "size": 99}"""))!!.sizeSp)
        assertEquals(12f, AJOTimerConfig.from(props("""{"duration": 10, "size": 2}"""))!!.sizeSp)
        assertNull(AJOTimerConfig.from(props("""{"duration": 10}"""))!!.sizeSp)
    }

    @Test
    fun `position defaults to title and accepts body`() {
        assertEquals("title", AJOTimerConfig.from(props("""{"duration": 10}"""))!!.position)
        assertEquals("body", AJOTimerConfig.from(props("""{"duration": 10, "position": "body"}"""))!!.position)
        assertEquals("body", AJOTimerConfig.from(props("""{"duration": 10, "position": "BODY"}"""))!!.position)
        assertEquals("title", AJOTimerConfig.from(props("""{"duration": 10, "position": "left"}"""))!!.position)
    }

    @Test
    fun `isExpired compares against the end time`() {
        val config = AJOTimerConfig.from(props("""{"end_time": 2000}"""))!!
        assertFalse(config.isExpired(nowSeconds = 1999))
        assertTrue(config.isExpired(nowSeconds = 2000))
    }

    private fun basicData(timerJson: String? = null): MapData {
        val propsJson = JSONObject().put(AJOTemplatePropertyKeys.IMAGE_SCALE_TYPE, "center_crop")
        timerJson?.let { propsJson.put(AJOTemplatePropertyKeys.TIMER, JSONObject(it)) }
        return MapData(
            mapOf(
                PushPayloadKeys.TEMPLATE_TYPE to PushTemplateType.AJO_BASIC.value,
                PushPayloadKeys.VERSION to "1",
                PushPayloadKeys.TITLE to "Flash sale",
                PushPayloadKeys.BODY to "Ends soon",
                PushPayloadKeys.AJO_TEMPLATE_PROPERTIES to propsJson.toString()
            )
        )
    }

    @Test
    fun `basic template exposes the timer`() {
        assertNull(AJOBasicPushTemplate(basicData()).timer)
        assertNotNull(AJOBasicPushTemplate(basicData("""{"duration": 30}""")).timer)
    }

    @Test
    fun `big text template exposes the timer`() {
        val data = MapData(
            mapOf(
                PushPayloadKeys.TEMPLATE_TYPE to PushTemplateType.AJO_BIG_TEXT.value,
                PushPayloadKeys.VERSION to "1",
                PushPayloadKeys.TITLE to "Flash sale",
                PushPayloadKeys.BODY to "Ends soon",
                PushPayloadKeys.AJO_TEMPLATE_PROPERTIES to """{"adb_timer": {"duration": 30}}"""
            )
        )
        assertNotNull(AJOBigTextPushTemplate(data).timer)
    }

    @Test
    fun `expired data swaps content and drops the timer`() {
        val data = basicData("""{"duration": 30, "expired_title": "Over", "expired_body": "Gone"}""")
        val timer = AJOBasicPushTemplate(data).timer!!

        val expired = AJOTimer.expiredData(data, timer)
        val template = AJOBasicPushTemplate(expired)

        assertEquals("Over", template.title)
        assertEquals("Gone", template.body)
        assertNull(template.timer)
        // other properties survive
        assertEquals("center_crop", template.imgScaleType)
    }

    @Test
    fun `expired data keeps the original content when no expired text is configured`() {
        val data = basicData("""{"duration": 30}""")
        val expired = AJOTimer.expiredData(data, AJOBasicPushTemplate(data).timer!!)
        val template = AJOBasicPushTemplate(expired)
        assertEquals("Flash sale", template.title)
        assertEquals("Ends soon", template.body)
        assertNull(template.timer)
    }
}
