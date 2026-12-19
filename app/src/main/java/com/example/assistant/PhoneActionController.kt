package com.example.assistant

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import com.example.service.SonicAccessibilityService

data class PhoneActionExecutionResult(
    val success: Boolean,
    val message: String,
)

/**
 * Official Android API executor for SONIC AI phone automation.
 * Strictly respects user consent, runtime permissions, and WhatsApp / Android OS restrictions.
 */
object PhoneActionController {

    fun parseCommand(rawText: String): PhoneAction? = AutomationCommandParser.parse(rawText)

    @SuppressLint("MissingPermission")
    fun execute(context: Context, action: PhoneAction): PhoneActionExecutionResult {
        return try {
            when (action) {
                is PhoneAction.CopyToClipboard -> {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("SONIC AI", action.text))
                    PhoneActionExecutionResult(true, "Copied to clipboard")
                }

                is PhoneAction.OpenWebsite -> {
                    val safeUrl = if (action.url.startsWith("http://") || action.url.startsWith("https://")) {
                        action.url
                    } else {
                        "https://${action.url}"
                    }
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                    PhoneActionExecutionResult(true, "Opened $safeUrl")
                }

                is PhoneAction.WebSearch -> {
                    val encoded = Uri.encode(action.query)
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    PhoneActionExecutionResult(true, "Searching for \"${action.query}\"")
                }

                is PhoneAction.OpenApp -> {
                    val launchIntent = action.packageCandidates
                        .firstNotNullOfOrNull { pkg -> context.packageManager.getLaunchIntentForPackage(pkg) }
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launchIntent)
                        PhoneActionExecutionResult(true, "Launched ${action.appLabel}")
                    } else {
                        val fallbackUrl = AutomationCommandParser.knownSites[action.appLabel.lowercase()]
                        if (fallbackUrl != null) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                            PhoneActionExecutionResult(true, "${action.appLabel} app not installed — opened web version")
                        } else {
                            PhoneActionExecutionResult(false, "${action.appLabel} is not installed on this device.")
                        }
                    }
                }

                is PhoneAction.OpenSettings -> {
                    val intent = Intent(action.settingsAction).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        if (action.settingsAction == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                    }
                    context.startActivity(intent)
                    PhoneActionExecutionResult(true, "Opened ${action.label}")
                }

                is PhoneAction.DraftMessage -> {
                    val intent = if (action.viaSms) {
                        val number = action.recipientHint.filter { it.isDigit() || it == '+' }
                        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).apply {
                            putExtra("sms_body", action.messageBody)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    } else {
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, action.messageBody)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    context.startActivity(Intent.createChooser(intent, action.title).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                    PhoneActionExecutionResult(true, "Draft ready — review and send in your messaging app")
                }

                is PhoneAction.WhatsAppMessage -> {
                    val encodedText = Uri.encode(action.messageBody)
                    val phoneDigits = action.resolvedPhone?.filter { it.isDigit() }.orEmpty()
                    val url = if (phoneDigits.length >= 7) {
                        "https://api.whatsapp.com/send?phone=$phoneDigits&text=$encodedText"
                    } else {
                        "https://api.whatsapp.com/send?text=$encodedText"
                    }
                    val targetPkg = when {
                        context.packageManager.getLaunchIntentForPackage("com.whatsapp") != null -> "com.whatsapp"
                        context.packageManager.getLaunchIntentForPackage("com.whatsapp.w4b") != null -> "com.whatsapp.w4b"
                        else -> null
                    }
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        if (targetPkg != null) setPackage(targetPkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    PhoneActionExecutionResult(
                        true,
                        "WhatsApp opened with draft — tap Send in WhatsApp (WhatsApp blocks silent auto-send).",
                    )
                }

                is PhoneAction.WhatsAppCall -> {
                    val targetPkg = when {
                        context.packageManager.getLaunchIntentForPackage("com.whatsapp") != null -> "com.whatsapp"
                        context.packageManager.getLaunchIntentForPackage("com.whatsapp.w4b") != null -> "com.whatsapp.w4b"
                        else -> null
                    }
                    if (!action.voipUriString.isNullOrBlank()) {
                        val voipIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(
                                Uri.parse(action.voipUriString),
                                "vnd.android.cursor.item/vnd.com.whatsapp.voip.call",
                            )
                            if (targetPkg != null) setPackage(targetPkg)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val launched = try {
                            context.startActivity(voipIntent)
                            true
                        } catch (_: Exception) {
                            false
                        }
                        if (launched) {
                            return PhoneActionExecutionResult(
                                true,
                                "Starting WhatsApp voice call to ${action.resolvedName ?: action.recipientQuery}",
                            )
                        }
                    }
                    // Honest fallback: open contact's WhatsApp chat so owner can tap Call manually
                    val digits = action.resolvedPhone?.filter { it.isDigit() }.orEmpty()
                    if (digits.length >= 7) {
                        val chatIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://api.whatsapp.com/send?phone=$digits"),
                        ).apply {
                            if (targetPkg != null) setPackage(targetPkg)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(chatIntent)
                        PhoneActionExecutionResult(
                            true,
                            "WhatsApp VoIP row unavailable — opened chat to tap Call",
                        )
                    } else {
                        PhoneActionExecutionResult(
                            false,
                            "No WhatsApp number found for \"${action.recipientQuery}\". Grant Contacts permission or select a contact.",
                        )
                    }
                }

                is PhoneAction.PhoneCall -> {
                    val number = action.resolvedPhone?.filter { it.isDigit() || it == '+' }.orEmpty()
                    if (number.length < 5) {
                        return PhoneActionExecutionResult(
                            false,
                            "Could not find a phone number for \"${action.recipientQuery}\". Grant Contacts permission or dial a number.",
                        )
                    }
                    val hasCallPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CALL_PHONE,
                    ) == PackageManager.PERMISSION_GRANTED
                    val intent = Intent(
                        if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL,
                        Uri.parse("tel:$number"),
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    PhoneActionExecutionResult(
                        true,
                        if (hasCallPerm) "Calling ${action.resolvedName ?: number}" else "Opened dialer with $number",
                    )
                }

                is PhoneAction.DialNumber -> {
                    val number = action.phoneNumber.filter { it.isDigit() || it == '+' }
                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                    PhoneActionExecutionResult(true, "Opened dialer with $number")
                }

                is PhoneAction.EndCall -> {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                        return PhoneActionExecutionResult(false, "Ending calls requires Android 9 (API 28) or newer.")
                    }
                    val hasAnswerPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ANSWER_PHONE_CALLS,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasAnswerPerm) {
                        return PhoneActionExecutionResult(false, "Grant ANSWER_PHONE_CALLS permission in Security to end calls.")
                    }
                    val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                        ?: return PhoneActionExecutionResult(false, "Telecom service unavailable on this device.")
                    @Suppress("DEPRECATION")
                    val ended = telecom.endCall()
                    PhoneActionExecutionResult(
                        ended,
                        if (ended) "Call ended" else "No active call to end (or carrier/OEM restricted endCall).",
                    )
                }

                is PhoneAction.AutoType -> {
                    val service = SonicAccessibilityService.active()
                        ?: return PhoneActionExecutionResult(false, "Enable SONIC AI Accessibility Service in Security to type into apps.")
                    val res = service.typeText(action.text, append = true)
                    PhoneActionExecutionResult(res.success, res.message)
                }

                is PhoneAction.PasteText -> {
                    val service = SonicAccessibilityService.active()
                        ?: return PhoneActionExecutionResult(false, "Enable SONIC AI Accessibility Service in Security to paste.")
                    val res = service.pasteFromClipboard()
                    PhoneActionExecutionResult(res.success, res.message)
                }

                is PhoneAction.CopySelected -> {
                    val service = SonicAccessibilityService.active()
                        ?: return PhoneActionExecutionResult(false, "Enable SONIC AI Accessibility Service in Security to copy focused text.")
                    val res = service.copyFocusedText()
                    PhoneActionExecutionResult(res.success, res.message)
                }

                is PhoneAction.SelectAll -> {
                    val service = SonicAccessibilityService.active()
                        ?: return PhoneActionExecutionResult(false, "Enable SONIC AI Accessibility Service in Security to select all.")
                    val res = service.selectAllText()
                    PhoneActionExecutionResult(res.success, res.message)
                }

                is PhoneAction.DeleteText -> {
                    val service = SonicAccessibilityService.active()
                        ?: return PhoneActionExecutionResult(false, "Enable SONIC AI Accessibility Service in Security to edit text.")
                    val res = service.deleteText(action.lastWordOnly)
                    PhoneActionExecutionResult(res.success, res.message)
                }

                is PhoneAction.ReplaceText -> {
                    val service = SonicAccessibilityService.active()
                        ?: return PhoneActionExecutionResult(false, "Enable SONIC AI Accessibility Service in Security to replace text.")
                    val res = service.replaceText(action.findText, action.replacementText)
                    PhoneActionExecutionResult(res.success, res.message)
                }

                is PhoneAction.SystemNavigate -> {
                    val service = SonicAccessibilityService.active()
                        ?: return PhoneActionExecutionResult(false, "Enable SONIC AI Accessibility Service in Security to navigate screens.")
                    val res = service.performNavAction(action.globalAction, action.label)
                    PhoneActionExecutionResult(res.success, res.message)
                }

                is PhoneAction.CreateReminder -> {
                    val intent = if (action.hour24 != null && action.minute != null) {
                        Intent(AlarmClock.ACTION_SET_ALARM).apply {
                            putExtra(AlarmClock.EXTRA_HOUR, action.hour24)
                            putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
                            putExtra(AlarmClock.EXTRA_MESSAGE, action.message)
                            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    } else {
                        Intent(Intent.ACTION_INSERT).apply {
                            data = CalendarContract.Events.CONTENT_URI
                            putExtra(CalendarContract.Events.TITLE, action.message)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    context.startActivity(intent)
                    PhoneActionExecutionResult(
                        true,
                        if (action.hour24 != null) "Alarm reminder ready in Clock — review & save" else "Reminder draft opened in Calendar",
                    )
                }

                is PhoneAction.CreateNote -> {
                    // Handled directly inside SonicViewModel so it persists in owner's AI Memory
                    PhoneActionExecutionResult(true, "Note saved to AI Memory")
                }

                is PhoneAction.ReadIncomingMessages -> {
                    // Handled inside MainActivity/ViewModel via SonicNotificationListenerService + TTS
                    PhoneActionExecutionResult(true, "Reading incoming messages")
                }
            }
        } catch (e: Exception) {
            PhoneActionExecutionResult(
                false,
                e.localizedMessage ?: "No compatible app available for this action.",
            )
        }
    }

    fun openBatteryOptimizationSettings(context: Context): PhoneActionExecutionResult =
        execute(
            context,
            PhoneAction.OpenSettings(
                settingsAction = Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                label = "Battery Optimization Settings",
            ),
        )

    fun openAccessibilitySettings(context: Context): PhoneActionExecutionResult =
        execute(
            context,
            PhoneAction.OpenSettings(
                settingsAction = Settings.ACTION_ACCESSIBILITY_SETTINGS,
                label = "Accessibility Settings",
            ),
        )

    fun openNotificationListenerSettings(context: Context): PhoneActionExecutionResult =
        execute(
            context,
            PhoneAction.OpenSettings(
                settingsAction = Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
                label = "Notification Access Settings",
            ),
        )
}
