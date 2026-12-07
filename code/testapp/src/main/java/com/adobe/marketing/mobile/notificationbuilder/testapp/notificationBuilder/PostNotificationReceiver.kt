package com.adobe.marketing.mobile.notificationbuilder.testapp.notificationBuilder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.adobe.marketing.mobile.notificationbuilder.NotificationBuilderPlugin
import org.json.JSONObject

/**
 * Posts a sample AJO payload under a fixed notification id, so the same notification can be
 * updated in place from adb while the shade is open:
 * `adb shell am broadcast -n <pkg>/.notificationBuilder.PostNotificationReceiver --es dir ajo_basic --es file ajo_basic_timer.json`
 * Add `--ez expired true` to post the expired timer state, `--ei id N` for another notification id.
 */
class PostNotificationReceiver : BroadcastReceiver() {
    @Suppress("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val template = Template.values().firstOrNull { it.directoryName == intent.getStringExtra("dir") } ?: return
        val file = intent.getStringExtra("file") ?: return
        val data = FileUtil.readNotificationData(context, template, file).toMutableMap()
        if (intent.getBooleanExtra("expired", false)) {
            val props = JSONObject(data["adb_template_properties"] ?: "{}")
            props.optJSONObject("adb_timer")?.apply {
                remove("duration")
                put("end_time", 1)
            }
            data["adb_template_properties"] = props.toString()
        }
        val id = intent.getIntExtra("id", NOTIFICATION_ID)
        data["notificationId"] = id.toString()
        val notification = NotificationBuilderPlugin().buildPushTemplateNotification(data, DemoTrackingProvider) ?: return
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    private companion object {
        const val NOTIFICATION_ID = 42
    }
}
