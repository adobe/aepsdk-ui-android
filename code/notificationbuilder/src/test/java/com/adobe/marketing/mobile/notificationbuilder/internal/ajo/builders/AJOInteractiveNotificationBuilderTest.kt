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

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.adobe.marketing.mobile.notificationbuilder.NotificationConstructionFailedException
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplateStateKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.HostDataKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.PushInteractionType
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.PushPayloadKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.RemindLaterKeys
import com.adobe.marketing.mobile.notificationbuilder.R
import com.adobe.marketing.mobile.notificationbuilder.internal.PushTemplateImageUtils
import com.adobe.marketing.mobile.notificationbuilder.internal.PushTemplateType
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOBasicPushTemplate
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOCarouselPushTemplate
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOInputBoxPushTemplate
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJOTimerPushTemplate
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJO_MOCKED_FLAT_BODY
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJO_MOCKED_FLAT_TITLE
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.AJO_MOCKED_IMAGE_URL
import com.adobe.marketing.mobile.notificationbuilder.internal.util.MapData
import com.adobe.marketing.mobile.plugin.IPushTemplateTrackingProvider
import com.adobe.marketing.mobile.plugin.PushInteraction
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AJOInteractiveNotificationBuilderTest {

    private lateinit var context: Context
    private lateinit var trackingProvider: IPushTemplateTrackingProvider
    private val interactions = mutableListOf<PushInteraction>()
    private val now = System.currentTimeMillis()

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        val pendingIntent = PendingIntent.getBroadcast(context, 0, Intent("test"), PendingIntent.FLAG_IMMUTABLE)
        trackingProvider = mockk()
        every { trackingProvider.getPendingIntent(capture(interactions)) } returns pendingIntent
        mockkObject(PushTemplateImageUtils)
        every { PushTemplateImageUtils.getScaledBitmap(any(), any(), any(), any()) } returns mockk(relaxed = true)
        every { PushTemplateImageUtils.cacheImages(any()) } answers { firstArg<List<String?>>().size }
        mockkConstructor(RemoteViews::class)
        every { anyConstructed<RemoteViews>().setTextViewText(any(), any()) } just Runs
        every { anyConstructed<RemoteViews>().setImageViewBitmap(any(), any()) } just Runs
        every { anyConstructed<RemoteViews>().setViewVisibility(any(), any()) } just Runs
        every { anyConstructed<RemoteViews>().setOnClickPendingIntent(any(), any()) } just Runs
        every { anyConstructed<RemoteViews>().addView(any(), any()) } just Runs
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun data(type: PushTemplateType, props: JSONObject, vararg extra: Pair<String, String>) = MapData(
        mutableMapOf(
            PushPayloadKeys.TEMPLATE_TYPE to type.value,
            PushPayloadKeys.VERSION to "1",
            PushPayloadKeys.TITLE to AJO_MOCKED_FLAT_TITLE,
            PushPayloadKeys.BODY to AJO_MOCKED_FLAT_BODY,
            PushPayloadKeys.IMAGE_URL to AJO_MOCKED_IMAGE_URL,
            PushPayloadKeys.AJO_TEMPLATE_PROPERTIES to props.toString()
        ).apply { putAll(extra) }
    )

    private fun carousel(mode: String, count: Int, vararg extra: Pair<String, String>): AJOCarouselPushTemplate {
        val items = JSONArray()
        (0 until count).forEach { items.put(JSONObject().put("img", "https://example.com/$it.jpg").put("uri", "app://item$it")) }
        return AJOCarouselPushTemplate(
            data(PushTemplateType.AJO_CAROUSEL, JSONObject().put("adb_carousel_mode", mode).put("adb_carousel_items", items), *extra)
        )
    }

    private fun Throwable?.assertConstructionFailed() =
        assertTrue("expected NotificationConstructionFailedException, got $this", this is NotificationConstructionFailedException)

    private inline fun captureFailure(block: () -> Unit): Throwable? = try {
        block(); null
    } catch (t: Throwable) {
        t
    }

    // --- carousel ---

    @Test
    fun `auto carousel adds one flipper child per loaded image with its own click uri`() {
        val builder = AJOCarouselNotificationBuilder.construct(context, carousel("auto", 3), trackingProvider)

        assertNotNull(builder)
        verify(exactly = 3) { anyConstructed<RemoteViews>().addView(R.id.ajo_carousel_view_flipper, any()) }
        assertEquals(
            listOf("app://item0", "app://item1", "app://item2"),
            interactions.filter { it.type == PushInteractionType.CONTENT_CLICK && it.actionUri?.startsWith("app://item") == true }
                .map { it.actionUri }
        )
    }

    @Test
    fun `auto carousel fails when fewer than two images load`() {
        every { PushTemplateImageUtils.getScaledBitmap(match { it != "https://example.com/0.jpg" }, any(), any(), any()) } returns null

        captureFailure { AJOCarouselNotificationBuilder.construct(context, carousel("auto", 3), trackingProvider) }
            .assertConstructionFailed()
    }

    @Test
    fun `carousel with a single item fails`() {
        captureFailure { AJOCarouselNotificationBuilder.construct(context, carousel("manual", 1), trackingProvider) }
            .assertConstructionFailed()
    }

    @Test
    fun `manual carousel arrows re-render with the wrapped previous and next index`() {
        AJOCarouselNotificationBuilder.construct(
            context,
            carousel("manual", 3, AJOTemplateStateKeys.CAROUSEL_INDEX to "0"),
            trackingProvider
        )

        val rerenders = interactions.filter { it.type == PushInteractionType.RERENDER }
        assertEquals(
            listOf("2", "1"),
            rerenders.map { it.templateExtras?.get(AJOTemplateStateKeys.CAROUSEL_INDEX) }
        )
        assertTrue(rerenders.all { it.actionId == null })
        verify { anyConstructed<RemoteViews>().setOnClickPendingIntent(R.id.ajo_carousel_left, any()) }
        verify { anyConstructed<RemoteViews>().setOnClickPendingIntent(R.id.ajo_carousel_right, any()) }
    }

    @Test
    fun `manual carousel fails when fewer than two images download`() {
        every { PushTemplateImageUtils.cacheImages(any()) } returns 1

        captureFailure { AJOCarouselNotificationBuilder.construct(context, carousel("manual", 3), trackingProvider) }
            .assertConstructionFailed()
    }

    @Test
    fun `manual carousel only alerts once`() {
        val notification = AJOCarouselNotificationBuilder.construct(context, carousel("manual", 2), trackingProvider).build()

        assertTrue(notification.flags and android.app.Notification.FLAG_ONLY_ALERT_ONCE != 0)
    }

    // --- timer ---

    @Test
    fun `running timer schedules an expiry re-render alarm at the end time`() {
        val endSeconds = now / 1000 + 60
        AJOTimerNotificationBuilder.construct(
            context,
            AJOTimerPushTemplate(data(PushTemplateType.AJO_TIMER, JSONObject().put("adb_timer_end", endSeconds))),
            trackingProvider
        )

        val rerender = interactions.single { it.type == PushInteractionType.RERENDER }
        assertEquals(
            mapOf(AJOTemplateStateKeys.TIMER_EXPIRED to "true", AJOTemplateStateKeys.TIMER_END to endSeconds.toString()),
            rerender.templateExtras
        )
        val alarm = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).peekNextScheduledAlarm()
        assertNotNull(alarm)
        assertEquals(endSeconds * 1000, alarm!!.triggerAtTime)
    }

    @Test
    fun `timer without end time or duration fails`() {
        captureFailure {
            AJOTimerNotificationBuilder.construct(
                context,
                AJOTimerPushTemplate(data(PushTemplateType.AJO_TIMER, JSONObject())),
                trackingProvider
            )
        }.assertConstructionFailed()
    }

    @Test
    fun `expiry re-render fails when the notification was dismissed`() {
        captureFailure {
            AJOTimerNotificationBuilder.construct(
                context,
                AJOTimerPushTemplate(
                    data(
                        PushTemplateType.AJO_TIMER,
                        JSONObject().put("adb_timer_duration", 60),
                        AJOTemplateStateKeys.TIMER_EXPIRED to "true",
                        HostDataKeys.NOTIFICATION_ID to "7"
                    )
                ),
                trackingProvider
            )
        }.assertConstructionFailed()
    }

    @Test
    fun `expiry re-render shows the expired content and schedules no alarm`() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(7, NotificationCompat.Builder(context, "c").setSmallIcon(android.R.drawable.star_on).build())

        AJOTimerNotificationBuilder.construct(
            context,
            AJOTimerPushTemplate(
                data(
                    PushTemplateType.AJO_TIMER,
                    JSONObject().put("adb_timer_duration", 60).put("adb_expired_title", "Ended"),
                    AJOTemplateStateKeys.TIMER_EXPIRED to "true",
                    HostDataKeys.NOTIFICATION_ID to "7"
                )
            ),
            trackingProvider
        )

        verify { anyConstructed<RemoteViews>().setTextViewText(R.id.notification_title, "Ended") }
        assertTrue(interactions.none { it.type == PushInteractionType.RERENDER })
        assertNull(shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).peekNextScheduledAlarm())
    }

    // --- input box ---

    @Test
    fun `input box adds a mutable inline reply action before submit`() {
        val notification = AJOInputBoxNotificationBuilder.construct(
            context,
            AJOInputBoxPushTemplate(
                data(PushTemplateType.AJO_INPUT_BOX, JSONObject().put("adb_input_label", "Answer").put("adb_input_placeholder", "Type"))
            ),
            trackingProvider
        ).build()

        val action = notification.actions.single()
        assertEquals("Answer", action.title)
        val remoteInput = action.remoteInputs.single()
        assertEquals(AJOTemplateStateKeys.INPUT_TEXT, remoteInput.resultKey)
        assertEquals("Type", remoteInput.label)
        val submit = interactions.single { it.type == PushInteractionType.INPUT_SUBMIT }
        assertEquals("Answer", submit.actionId)
        assertTrue(submit.mutablePendingIntent)
        assertTrue(notification.flags and android.app.Notification.FLAG_ONLY_ALERT_ONCE != 0)
    }

    @Test
    fun `input box shows feedback and no reply action after submit`() {
        val notification = AJOInputBoxNotificationBuilder.construct(
            context,
            AJOInputBoxPushTemplate(
                data(
                    PushTemplateType.AJO_INPUT_BOX,
                    JSONObject().put("adb_input_feedback", "Thanks"),
                    AJOTemplateStateKeys.INPUT_TEXT to "hi"
                )
            ),
            trackingProvider
        ).build()

        assertNull(notification.actions)
        verify { anyConstructed<RemoteViews>().setTextViewText(R.id.notification_body_expanded, "Thanks") }
        assertTrue(interactions.none { it.type == PushInteractionType.INPUT_SUBMIT })
    }

    // --- remind later (ajo_basic) ---

    @Test
    fun `basic template adds a remind later button with the delay as template state`() {
        val notification = AJOBasicNotificationBuilder.construct(
            context,
            AJOBasicPushTemplate(
                data(
                    PushTemplateType.AJO_BASIC,
                    JSONObject().put("adb_remind_later_text", "Later").put("adb_remind_later_duration", 300)
                )
            ),
            trackingProvider
        ).build()

        assertEquals("Later", notification.actions.single().title)
        val remind = interactions.single { it.type == PushInteractionType.REMIND_LATER }
        assertEquals("Later", remind.actionId)
        assertEquals(mapOf(RemindLaterKeys.REMIND_AFTER to "300"), remind.templateExtras)
    }

    @Test
    fun `remind later absolute time wins over the delay`() {
        val at = now / 1000 + 3600
        AJOBasicNotificationBuilder.construct(
            context,
            AJOBasicPushTemplate(
                data(
                    PushTemplateType.AJO_BASIC,
                    JSONObject().put("adb_remind_later_text", "Later").put("adb_remind_later_time", at).put("adb_remind_later_duration", 300)
                )
            ),
            trackingProvider
        )

        assertEquals(
            mapOf(RemindLaterKeys.REMIND_AT to at.toString()),
            interactions.single { it.type == PushInteractionType.REMIND_LATER }.templateExtras
        )
    }

    @Test
    fun `remind later button is skipped for a past time or without text`() {
        listOf(
            JSONObject().put("adb_remind_later_text", "Later").put("adb_remind_later_time", now / 1000 - 10),
            JSONObject().put("adb_remind_later_duration", 300)
        ).forEach { props ->
            interactions.clear()
            val notification = AJOBasicNotificationBuilder.construct(
                context,
                AJOBasicPushTemplate(data(PushTemplateType.AJO_BASIC, props)),
                trackingProvider
            ).build()

            assertNull(notification.actions)
            assertTrue(interactions.none { it.type == PushInteractionType.REMIND_LATER })
        }
    }
}
