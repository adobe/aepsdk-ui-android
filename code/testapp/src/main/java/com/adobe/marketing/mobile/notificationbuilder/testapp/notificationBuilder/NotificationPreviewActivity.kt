package com.adobe.marketing.mobile.notificationbuilder.testapp.notificationBuilder

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.ScrollView
import android.widget.TextView
import com.adobe.marketing.mobile.notificationbuilder.NotificationBuilderPlugin
import org.json.JSONObject

/**
 * Renders the collapsed and expanded views of a sample payload inside the app, for screenshots
 * and layout checks. Start it with:
 * `adb shell am start -n <pkg>/.notificationBuilder.NotificationPreviewActivity --es dir ajo_basic --es file ajo_basic_timer.json`
 * Add `--ez expired true` to preview the expired timer state.
 */
class NotificationPreviewActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dir = intent.getStringExtra("dir")
        val file = intent.getStringExtra("file")
        val template = Template.values().firstOrNull { it.directoryName == dir }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFD7E3BE.toInt())
            setPadding(24, 48, 24, 24)
        }
        if (template == null || file == null) {
            root.addView(label("Unknown template or file"))
        } else {
            try {
                val data = FileUtil.readNotificationData(this, template, file).toMutableMap()
                if (intent.getBooleanExtra("expired", false)) data.pastTimer()
                data["notificationId"] = "1"
                val notification = NotificationBuilderPlugin().buildPushTemplateNotification(data, DemoTrackingProvider)
                    ?: throw IllegalStateException("Plugin returned no notification")
                @Suppress("DEPRECATION")
                root.addView(label("Collapsed"))
                @Suppress("DEPRECATION")
                root.addView(card(notification.contentView))
                root.addView(label("Expanded"))
                @Suppress("DEPRECATION")
                root.addView(card(notification.bigContentView))
            } catch (e: Exception) {
                root.addView(label("Error: ${e.message}"))
            }
        }
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun MutableMap<String, String>.pastTimer() {
        val key = "adb_template_properties"
        val props = JSONObject(this[key] ?: "{}")
        props.optJSONObject("adb_timer")?.apply {
            remove("duration")
            put("end_time", 1)
        }
        this[key] = props.toString()
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 14f
        setPadding(0, 24, 0, 8)
    }

    private fun card(views: RemoteViews?): View {
        val frame = FrameLayout(this).apply {
            setBackgroundColor(0xFFE9EFDD.toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        if (views == null) {
            frame.addView(label("(no view)"))
        } else {
            frame.addView(views.apply(applicationContext, frame))
        }
        return frame
    }
}
