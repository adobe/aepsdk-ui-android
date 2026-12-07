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

import android.app.Notification
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.IntentActions
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.LOG_TAG
import com.adobe.marketing.mobile.services.Log

/**
 * Posts the pre-built "expired" notification when an AJO timer ends. Registered in this
 * module's manifest, so the host app needs no receiver for the AJO timer.
 */
internal class AJOTimerExpiryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != IntentActions.AJO_TIMER_EXPIRED) return
        val notificationId = intent.getIntExtra(AJOTimer.EXTRA_NOTIFICATION_ID, -1)
        @Suppress("DEPRECATION")
        val notification = intent.getParcelableExtra<Notification>(AJOTimer.EXTRA_NOTIFICATION)
        if (notificationId == -1 || notification == null) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // do not bring back a notification the user already dismissed
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            manager.activeNotifications.none { it.id == notificationId }
        ) {
            Log.debug(LOG_TAG, "AJOTimerExpiryReceiver", "Timer notification already dismissed, not showing the expired view.")
            return
        }
        manager.notify(notificationId, notification)
    }
}
