package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppLanguage
import com.example.security.PinVerifyResult
import com.example.ui.theme.GlassBorderPink
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassBorderViolet
import com.example.ui.theme.SonicElectricViolet
import com.example.ui.theme.SonicError
import com.example.ui.theme.SonicLavenderGlow
import com.example.ui.theme.SonicNeonPink
import com.example.ui.theme.SonicTextMuted
import com.example.ui.theme.SonicTextPrimary
import com.example.ui.theme.SonicTextSecondary
import kotlinx.coroutines.delay

enum class PinDialogMode {
    SETUP,
    VERIFY,
    DISABLE,
}

@Composable
fun PinConfirmDialog(
    mode: PinDialogMode,
    language: AppLanguage,
    reasonText: String?,
    lockoutSecondsInitial: Long = 0L,
    onVerifyPin: (String) -> PinVerifyResult,
    onSetupPin: (String) -> Boolean,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isHindi = language == AppLanguage.HI
    var enteredPin by remember { mutableStateOf("") }
    var firstSetupPin by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lockoutSeconds by remember { mutableLongStateOf(lockoutSecondsInitial) }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0L) {
            delay(1000L)
            lockoutSeconds = (lockoutSeconds - 1L).coerceAtLeast(0L)
            if (lockoutSeconds == 0L) {
                errorMessage = null
            }
        }
    }

    val isConfirmStep = mode == PinDialogMode.SETUP && firstSetupPin != null

    val title = when (mode) {
        PinDialogMode.SETUP -> when {
            isConfirmStep && isHindi -> "PIN की पुष्टि करें"
            isConfirmStep -> "Confirm your PIN"
            isHindi -> "नया सुरक्षा PIN सेट करें"
            else -> "Set Security PIN"
        }
        PinDialogMode.VERIFY -> if (isHindi) "PIN आवश्यक है" else "PIN Verification"
        PinDialogMode.DISABLE -> if (isHindi) "PIN हटाने के लिए पुष्टि करें" else "Confirm to Disable PIN"
    }

    val subtitle = when {
        lockoutSeconds > 0L -> if (isHindi) {
            "बहुत गलत प्रयास। ${lockoutSeconds}s प्रतीक्षा करें।"
        } else {
            "Too many attempts. Try again in ${lockoutSeconds}s."
        }
        !reasonText.isNullOrBlank() -> reasonText
        mode == PinDialogMode.SETUP && isConfirmStep ->
            if (isHindi) "वही 4–6 अंकों का PIN फिर दर्ज करें" else "Re-enter the same 4–6 digit PIN"
        mode == PinDialogMode.SETUP ->
            if (isHindi) "4 से 6 अंकों का PIN चुनें (डिवाइस पर सुरक्षित हैश)" else "Choose a 4–6 digit PIN (stored hashed locally)"
        else -> if (isHindi) "आगे बढ़ने के लिए अपना PIN दर्ज करें" else "Enter your security PIN to continue"
    }

    fun submitCurrentPin() {
        if (lockoutSeconds > 0L) return
        if (enteredPin.length < 4) {
            errorMessage = if (isHindi) "कम से कम 4 अंक दर्ज करें" else "Enter at least 4 digits"
            return
        }
        when (mode) {
            PinDialogMode.SETUP -> {
                if (firstSetupPin == null) {
                    firstSetupPin = enteredPin
                    enteredPin = ""
                    errorMessage = null
                } else if (enteredPin == firstSetupPin) {
                    if (onSetupPin(enteredPin)) {
                        onSuccess()
                    } else {
                        errorMessage = if (isHindi) "PIN सेव नहीं हो सका" else "Failed to save PIN"
                        enteredPin = ""
                        firstSetupPin = null
                    }
                } else {
                    errorMessage = if (isHindi) "PIN मेल नहीं खाया, फिर से कोशिश करें" else "PINs did not match. Try again."
                    enteredPin = ""
                    firstSetupPin = null
                }
            }
            PinDialogMode.VERIFY, PinDialogMode.DISABLE -> {
                when (val result = onVerifyPin(enteredPin)) {
                    is PinVerifyResult.Verified -> {
                        errorMessage = null
                        onSuccess()
                    }
                    is PinVerifyResult.Invalid -> {
                        enteredPin = ""
                        errorMessage = if (isHindi) {
                            "गलत PIN (${result.attemptsRemaining} प्रयास शेष)"
                        } else {
                            "Incorrect PIN (${result.attemptsRemaining} attempts left)"
                        }
                    }
                    is PinVerifyResult.LockedOut -> {
                        enteredPin = ""
                        lockoutSeconds = result.secondsRemaining
                        errorMessage = if (isHindi) {
                            "${result.secondsRemaining}s के लिए लॉक किया गया"
                        } else {
                            "Locked for ${result.secondsRemaining}s"
                        }
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassCard(
            shape = RoundedCornerShape(28.dp),
            fillColor = Color(0xF0120822),
            borderBrush = Brush.linearGradient(listOf(GlassBorderPink, GlassBorderViolet)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .testTag("pin_confirm_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(SonicNeonPink.copy(alpha = 0.35f), SonicElectricViolet.copy(alpha = 0.35f))
                                    )
                                )
                                .border(1.dp, GlassBorderPink, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = SonicLavenderGlow,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = SonicTextPrimary,
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("pin_dialog_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close PIN dialog",
                            tint = SonicTextSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SonicTextSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Glowing PIN dots (supports 4 to 6 digits)
                val dotCount = if (mode == PinDialogMode.SETUP) 6 else maxOf(4, enteredPin.length.coerceAtMost(6))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (i in 0 until dotCount) {
                        val filled = i < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(if (filled) 16.dp else 13.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) {
                                        Brush.linearGradient(listOf(SonicNeonPink, SonicLavenderGlow))
                                    } else {
                                        Brush.linearGradient(listOf(Color(0x4429153D), Color(0x4429153D)))
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (filled) SonicNeonPink else GlassBorderSubtle,
                                    CircleShape,
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMessage ?: " ",
                    style = MaterialTheme.typography.labelMedium,
                    color = SonicError,
                    textAlign = TextAlign.Center,
                    minLines = 1,
                )

                Spacer(modifier = Modifier.height(12.dp))

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            row.forEach { digit ->
                                PinKeyButton(
                                    label = digit,
                                    enabled = lockoutSeconds == 0L && enteredPin.length < 6,
                                    onClick = {
                                        enteredPin += digit
                                        errorMessage = null
                                        if (mode != PinDialogMode.SETUP && enteredPin.length == 6) {
                                            submitCurrentPin()
                                        }
                                    },
                                    modifier = Modifier.testTag("pin_key_$digit"),
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Backspace
                        Surface(
                            onClick = {
                                if (enteredPin.isNotEmpty()) {
                                    enteredPin = enteredPin.dropLast(1)
                                }
                            },
                            shape = CircleShape,
                            color = Color(0x331A102E),
                            border = BorderStroke(1.dp, GlassBorderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(62.dp)
                                .testTag("pin_key_backspace"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = "Backspace",
                                    tint = SonicTextSecondary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        PinKeyButton(
                            label = "0",
                            enabled = lockoutSeconds == 0L && enteredPin.length < 6,
                            onClick = {
                                enteredPin += "0"
                                errorMessage = null
                            },
                            modifier = Modifier.testTag("pin_key_0"),
                        )

                        // Confirm / Enter
                        val canSubmit = lockoutSeconds == 0L && enteredPin.length >= 4
                        Surface(
                            onClick = { submitCurrentPin() },
                            enabled = canSubmit,
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(
                                1.dp,
                                if (canSubmit) SonicNeonPink else GlassBorderSubtle,
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSubmit) {
                                        Brush.linearGradient(listOf(SonicNeonPink, SonicElectricViolet))
                                    } else {
                                        Brush.linearGradient(listOf(Color(0x33201038), Color(0x33201038)))
                                    }
                                )
                                .testTag("pin_key_submit"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Confirm PIN",
                                    tint = if (canSubmit) SonicTextPrimary else SonicTextMuted,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                TextButton(onClick = onDismiss) {
                    Text(
                        text = if (isHindi) "रद्द करें" else "Cancel",
                        color = SonicTextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(62.dp)
            .clip(CircleShape)
            .background(Color(0x551A102E))
            .border(1.dp, if (enabled) GlassBorderViolet else GlassBorderSubtle, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
            ),
            color = if (enabled) SonicTextPrimary else SonicTextMuted,
        )
    }
}
