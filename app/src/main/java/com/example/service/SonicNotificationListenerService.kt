package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class IncomingMessageEntry(
    val id: String,
    val appLabel: String,
    val packageName: String,
    val sender: String,
    val message: String,
    val timestampMs: Long,
    val hasDirectReply: Boolean,
    internal val replyAction: Notification.Action? = null,
)

/**
 * Explicit-consent Android NotificationListenerService that reads ONLY messaging notifications
 * (WhatsApp, WhatsApp Business, Messages, Telegram) strictly in-memory so the authenticated
 * owner can listen aloud or draft safe replies.
 *
 * Zero cloud upload, zero silent background replies, clears cleanly on demand.
 */
class SonicNotificationListenerService : NotificationListenerService() {

    private val allowedPackages = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Business",
        "com.google.android.apps.messaging" to "Messages",
        "com.android.mms" to "Messages",
        "org.telegram.messenger" to "Telegram",
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val appLabel = allowedPackages[sbn.packageName] ?: return
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val body = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()
            ?.trim()
            .orEmpty()
        if (sender.isBlank() || body.isBlank()) return

        // Ignore summary/system notifications like "3 new messages"
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val replyAction = notification.actions?.firstOrNull { action ->
            action.remoteInputs?.isNotEmpty() == true && action.actionIntent != null
        }

        val entry = IncomingMessageEntry(
            id = "${sbn.key}_${sbn.postTime}",
            appLabel = appLabel,
            packageName = sbn.packageName,
            sender = sender.take(80),
            message = body.take(400),
            timestampMs = sbn.postTime,
            hasDirectReply = replyAction != null,
            replyAction = replyAction,
        )
        addIncoming(entry)
    }

    companion object {
        private const val MAX_RECENT = 15

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _recentMessages = MutableStateFlow<List<IncomingMessageEntry>>(emptyList())
        val recentMessages: StateFlow<List<IncomingMessageEntry>> = _recentMessages.asStateFlow()

        fun isPermissionGranted(context: Context): Boolean {
            return try {
                val enabled = Settings.Secure.getString(
                    context.contentResolver,
                    "enabled_notification_listeners",
                ).orEmpty()
                val cn = ComponentName(context, SonicNotificationListenerService::class.java)
                enabled.contains(cn.flattenToString()) || enabled.contains(cn.flattenToShortString())
            } catch (_: Exception) {
                false
            }
        }

        private fun addIncoming(entry: IncomingMessageEntry) {
            val current = _recentMessages.value.toMutableList()
            current.removeAll { it.sender == entry.sender && it.message == entry.message && it.packageName == entry.packageName }
            current.add(0, entry)
            _recentMessages.value = current.take(MAX_RECENT)
        }

        fun clearMessages() {
            _recentMessages.value = emptyList()
        }

        /**
         * Sends a user-confirmed reply using the messaging app's official Notification RemoteInput PendingIntent.
         * Never called automatically without explicit owner confirmation.
         */
        fun sendConfirmedDirectReply(
            context: Context,
            entry: IncomingMessageEntry,
            replyText: String,
        ): Boolean {
            val action = entry.replyAction ?: return false
            val remoteInputs = action.remoteInputs ?: return false
            val pendingIntent: PendingIntent = action.actionIntent ?: return false
            return try {
                val intent = Intent()
                val bundle = Bundle()
                for (ri in remoteInputs) {
                    bundle.putCharSequence(ri.resultKey, replyText)
                }
                RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
                pendingIntent.send(context, 0, intent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
