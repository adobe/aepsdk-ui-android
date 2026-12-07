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
import com.adobe.marketing.mobile.notificationbuilder.NotificationConstructionFailedException
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.PushPayloadKeys
import com.adobe.marketing.mobile.notificationbuilder.R
import com.adobe.marketing.mobile.notificationbuilder.internal.PushTemplateImageUtils
import com.adobe.marketing.mobile.notificationbuilder.internal.PushTemplateType
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOBasicPushTemplate
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOBigTextPushTemplate
import com.adobe.marketing.mobile.notificationbuilder.internal.util.MapData
import com.adobe.marketing.mobile.plugin.IPushTemplateTrackingProvider
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AJOImageOnlyTest {

    private lateinit var context: Context
    private val trackingProvider: IPushTemplateTrackingProvider = mockk(relaxed = true)

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        mockkObject(PushTemplateImageUtils)
        mockkConstructor(RemoteViews::class)
        every { anyConstructed<RemoteViews>().setTextViewText(any(), any()) } just Runs
        every { anyConstructed<RemoteViews>().setImageViewBitmap(any(), any()) } just Runs
        every { anyConstructed<RemoteViews>().setViewVisibility(any(), any()) } just Runs
        every { anyConstructed<RemoteViews>().setOnClickPendingIntent(any(), any()) } just Runs
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun basicData(vararg extra: Pair<String, String>) = MapData(
        mapOf(
            PushPayloadKeys.TEMPLATE_TYPE to PushTemplateType.AJO_BASIC.value,
            PushPayloadKeys.VERSION to "1"
        ) + extra
    )

    @Test
    fun `basic template parses without title or body`() {
        val template = AJOBasicPushTemplate(basicData(PushPayloadKeys.IMAGE_URL to "https://x/y.png"))
        assertEquals("", template.title)
        assertEquals("", template.body)
        assertEquals("https://x/y.png", template.imageUrl)
    }

    @Test
    fun `big text template parses without title or body`() {
        val template = AJOBigTextPushTemplate(
            MapData(
                mapOf(
                    PushPayloadKeys.TEMPLATE_TYPE to PushTemplateType.AJO_BIG_TEXT.value,
                    PushPayloadKeys.VERSION to "1",
                    PushPayloadKeys.AJO_TEMPLATE_PROPERTIES to """{"adb_large_icon": "https://x/icon.png"}"""
                )
            )
        )
        assertEquals("", template.title)
        assertEquals("https://x/icon.png", template.largeIconUrl)
    }

    @Test
    fun `image only basic notification hides the text views and builds`() {
        val template = AJOBasicPushTemplate(basicData(PushPayloadKeys.IMAGE_URL to "https://x/y.png"))

        val result = AJOBasicNotificationBuilder.construct(context, template, trackingProvider)

        assertNotNull(result)
        verify { anyConstructed<RemoteViews>().setViewVisibility(R.id.notification_title, View.GONE) }
        verify { anyConstructed<RemoteViews>().setViewVisibility(R.id.notification_body, View.GONE) }
        verify { anyConstructed<RemoteViews>().setViewVisibility(R.id.notification_body_expanded, View.GONE) }
        // the collapsed state shows the image when there is no text
        verify { anyConstructed<RemoteViews>().setViewVisibility(R.id.collapsed_image_center_crop, View.VISIBLE) }
    }

    @Test
    fun `basic notification with text keeps the collapsed image hidden`() {
        val template = AJOBasicPushTemplate(
            basicData(
                PushPayloadKeys.TITLE to "Title",
                PushPayloadKeys.BODY to "Body",
                PushPayloadKeys.IMAGE_URL to "https://x/y.png"
            )
        )

        AJOBasicNotificationBuilder.construct(context, template, trackingProvider)

        verify(exactly = 0) { anyConstructed<RemoteViews>().setViewVisibility(R.id.collapsed_image_center_crop, View.VISIBLE) }
        verify(exactly = 0) { anyConstructed<RemoteViews>().setViewVisibility(R.id.notification_title, View.GONE) }
    }

    @Test(expected = NotificationConstructionFailedException::class)
    fun `basic notification with no text and no image fails`() {
        AJOBasicNotificationBuilder.construct(context, AJOBasicPushTemplate(basicData()), trackingProvider)
    }

    @Test(expected = NotificationConstructionFailedException::class)
    fun `big text notification with no text and no icon fails`() {
        val template = AJOBigTextPushTemplate(
            MapData(
                mapOf(
                    PushPayloadKeys.TEMPLATE_TYPE to PushTemplateType.AJO_BIG_TEXT.value,
                    PushPayloadKeys.VERSION to "1"
                )
            )
        )
        AJOBigTextNotificationBuilder.construct(context, template, trackingProvider)
    }
}
