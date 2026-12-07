package com.adobe.marketing.mobile.notificationbuilder.testapp.notificationBuilder

import android.app.PendingIntent
import com.adobe.marketing.mobile.plugin.IPushTemplateTrackingProvider
import com.adobe.marketing.mobile.plugin.PushInteraction

// The demo does no tracking, so it supplies no tracking intents.
object DemoTrackingProvider : IPushTemplateTrackingProvider {
    override fun getPendingIntent(interaction: PushInteraction): PendingIntent? = null
}
