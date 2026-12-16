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

package com.adobe.marketing.mobile.notificationbuilder.internal.extensions

import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.AJOTemplateStateKeys
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.PushInteractionType
import com.adobe.marketing.mobile.notificationbuilder.PushTemplateConstants.RemindLaterKeys
import com.adobe.marketing.mobile.notificationbuilder.internal.templates.BasicPushTemplate
import com.adobe.marketing.mobile.plugin.IPushTemplateTrackingProvider
import com.adobe.marketing.mobile.plugin.PushInteraction
import com.adobe.marketing.mobile.services.Log

/**
 * AJO-only `NotificationCompat.Builder` extensions that obtain the interaction
 * [android.app.PendingIntent]s (content tap, action buttons, dismiss) from the host-supplied
 * [IPushTemplateTrackingProvider] instead of building them locally.
 *
 * These are separate from the shared (AEP/ACC) click/delete/button extensions so the host owns
 * tracking and intent handling for AJO templates while this add-on owns rendering. Interactive
 * templates (remind later, input box, carousel arrows, timer expiry) send their state as
 * `templateExtras`; the host hands it back on the re-render.
 *
 * If the host returns `null` (an interaction type it does not handle), the action is left unwired.
 */

private const val SELF_TAG = "AJONotificationCompatBuilderExtensions"

/**
 * Sets the content-tap action for an AJO notification using the host [trackingProvider].
 *
 * @param trackingProvider the host's [IPushTemplateTrackingProvider]
 * @param actionUri the content action uri, forwarded only for [PushTemplateConstants.ActionType.DEEPLINK]
 *     / [PushTemplateConstants.ActionType.WEBURL]; `null` otherwise so the host opens the app
 * @param actionType the [PushTemplateConstants.ActionType] of the content action
 */
internal fun NotificationCompat.Builder.setAJONotificationClickAction(
    trackingProvider: IPushTemplateTrackingProvider,
    actionUri: String?,
    actionType: PushTemplateConstants.ActionType?
): NotificationCompat.Builder {
    val uri = actionUri.takeIf { isUriAction(actionType) }
    val pendingIntent = trackingProvider.getPendingIntent(
        PushInteraction(PushInteractionType.CONTENT_CLICK, actionUri = uri)
    )
    pendingIntent?.let { setContentIntent(it) } ?: logUnwired(PushInteractionType.CONTENT_CLICK)
    return this
}

/**
 * Sets the dismiss (delete) action for an AJO notification using the host [trackingProvider].
 *
 * @param trackingProvider the host's [IPushTemplateTrackingProvider]
 */
internal fun NotificationCompat.Builder.setAJONotificationDeleteAction(
    trackingProvider: IPushTemplateTrackingProvider
): NotificationCompat.Builder {
    val pendingIntent = trackingProvider.getPendingIntent(PushInteraction(PushInteractionType.DISMISS))
    pendingIntent?.let { setDeleteIntent(it) } ?: logUnwired(PushInteractionType.DISMISS)
    return this
}

/**
 * Adds the AJO action buttons, obtaining each button's [android.app.PendingIntent] from the host
 * [trackingProvider]. A button the host returns no PendingIntent for is not added.
 *
 * @param trackingProvider the host's [IPushTemplateTrackingProvider]
 * @param actionButtons the list of [BasicPushTemplate.ActionButton] to attach
 */
internal fun NotificationCompat.Builder.addAJOActionButtons(
    trackingProvider: IPushTemplateTrackingProvider,
    actionButtons: List<BasicPushTemplate.ActionButton>?
): NotificationCompat.Builder {
    if (actionButtons.isNullOrEmpty()) {
        return this
    }
    for (eachButton in actionButtons) {
        val uri = eachButton.link.takeIf { isUriAction(eachButton.type) }
        val pendingIntent = trackingProvider.getPendingIntent(
            PushInteraction(PushInteractionType.BUTTON_CLICK, actionUri = uri, actionId = eachButton.label)
        )
        if (pendingIntent == null) {
            logUnwired(PushInteractionType.BUTTON_CLICK)
            continue
        }
        addAction(0, eachButton.label, pendingIntent)
    }
    return this
}

/**
 * Adds the "remind me later" button. The host removes the notification on tap and re-posts it at
 * the reminder time, which is [remindAtSeconds] (epoch seconds) when set, otherwise
 * [remindAfterSeconds] after the tap. No button is added without a [label], or when the reminder
 * time is missing or already past.
 *
 * @param trackingProvider the host's [IPushTemplateTrackingProvider]
 * @param label the button label, also used as the tracking action id
 * @param remindAtSeconds absolute reminder time in epoch seconds
 * @param remindAfterSeconds reminder delay in seconds
 * @param nowMillis the current time in epoch milliseconds
 */
internal fun NotificationCompat.Builder.addAJORemindLaterAction(
    trackingProvider: IPushTemplateTrackingProvider,
    label: String?,
    remindAtSeconds: Long?,
    remindAfterSeconds: Long?,
    nowMillis: Long = System.currentTimeMillis()
): NotificationCompat.Builder {
    if (label.isNullOrEmpty()) return this
    val reminder = when {
        remindAtSeconds != null ->
            if (remindAtSeconds * 1000 > nowMillis) RemindLaterKeys.REMIND_AT to remindAtSeconds else null
        remindAfterSeconds != null && remindAfterSeconds > 0 -> RemindLaterKeys.REMIND_AFTER to remindAfterSeconds
        else -> null
    }
    if (reminder == null) {
        Log.debug(
            PushTemplateConstants.LOG_TAG,
            SELF_TAG,
            "Remind later button has no future reminder time; not adding it."
        )
        return this
    }
    val pendingIntent = trackingProvider.getPendingIntent(
        PushInteraction(
            PushInteractionType.REMIND_LATER,
            actionId = label,
            templateExtras = mapOf(reminder.first to reminder.second.toString())
        )
    )
    pendingIntent?.let { addAction(0, label, it) } ?: logUnwired(PushInteractionType.REMIND_LATER)
    return this
}

/**
 * Adds an inline reply action. The entered text is returned under
 * [AJOTemplateStateKeys.INPUT_TEXT] when the host re-renders the notification after the reply.
 *
 * @param trackingProvider the host's [IPushTemplateTrackingProvider]
 * @param label the action label, also used as the tracking action id
 * @param placeholder the hint shown in the input field; the [label] when `null`
 */
internal fun NotificationCompat.Builder.addAJOInputAction(
    trackingProvider: IPushTemplateTrackingProvider,
    label: String,
    placeholder: String?
): NotificationCompat.Builder {
    // RemoteInput writes the reply into the intent, so the PendingIntent must be mutable
    val pendingIntent = trackingProvider.getPendingIntent(
        PushInteraction(PushInteractionType.INPUT_SUBMIT, actionId = label, mutablePendingIntent = true)
    )
    if (pendingIntent == null) {
        logUnwired(PushInteractionType.INPUT_SUBMIT)
        return this
    }
    val remoteInput = RemoteInput.Builder(AJOTemplateStateKeys.INPUT_TEXT)
        .setLabel(placeholder ?: label)
        .build()
    addAction(
        NotificationCompat.Action.Builder(0, label, pendingIntent)
            .addRemoteInput(remoteInput)
            .build()
    )
    return this
}

/**
 * Sets a tap action on [viewId] of a custom AJO view using the host [trackingProvider]. A tap is a
 * content click that opens [actionUri], or the app when it is `null`.
 *
 * @return `true` if the action was wired
 */
internal fun RemoteViews.setAJOViewClickAction(
    trackingProvider: IPushTemplateTrackingProvider,
    viewId: Int,
    actionUri: String?
): Boolean {
    val pendingIntent = trackingProvider.getPendingIntent(
        PushInteraction(PushInteractionType.CONTENT_CLICK, actionUri = actionUri)
    ) ?: return false.also { logUnwired(PushInteractionType.CONTENT_CLICK) }
    setOnClickPendingIntent(viewId, pendingIntent)
    return true
}

/**
 * Sets a re-render action on [viewId] of a custom AJO view. The host rebuilds the notification
 * with [templateExtras] merged into the message data. The tap is not tracked.
 *
 * @return `true` if the action was wired
 */
internal fun RemoteViews.setAJOViewRerenderAction(
    trackingProvider: IPushTemplateTrackingProvider,
    viewId: Int,
    templateExtras: Map<String, String>
): Boolean {
    val pendingIntent = trackingProvider.getPendingIntent(
        PushInteraction(PushInteractionType.RERENDER, templateExtras = templateExtras)
    ) ?: return false.also { logUnwired(PushInteractionType.RERENDER) }
    setOnClickPendingIntent(viewId, pendingIntent)
    return true
}

/**
 * Returns [actionUri] when [actionType] is a deeplink or web url, otherwise `null` (open the app).
 */
internal fun ajoActionUri(actionUri: String?, actionType: PushTemplateConstants.ActionType?): String? =
    actionUri.takeIf { isUriAction(actionType) }

/**
 * Whether the [actionType] carries an action uri (deeplink or web url) that should be forwarded to
 * the host; [PushTemplateConstants.ActionType.OPENAPP] / [PushTemplateConstants.ActionType.NONE] /
 * [PushTemplateConstants.ActionType.DISMISS] carry none (a `null` uri opens the app).
 */
private fun isUriAction(actionType: PushTemplateConstants.ActionType?): Boolean =
    actionType == PushTemplateConstants.ActionType.DEEPLINK ||
        actionType == PushTemplateConstants.ActionType.WEBURL

private fun logUnwired(type: String) {
    Log.debug(
        PushTemplateConstants.LOG_TAG,
        SELF_TAG,
        "Host returned no PendingIntent for interaction '$type'; leaving it unwired."
    )
}
