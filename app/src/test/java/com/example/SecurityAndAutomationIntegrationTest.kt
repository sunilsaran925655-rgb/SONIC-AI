package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AmbientRecordingStore
import com.example.assistant.PhoneAction
import com.example.assistant.PhoneActionController
import com.example.security.CommandGuard
import com.example.security.CommandSensitivity
import com.example.security.PinManager
import com.example.security.PinVerifyResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityAndAutomationIntegrationTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("sonic_security_pin_store", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("sonic_ambient_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun pinManagerHashesVerifiesAndLocksOutAfterFiveFailedAttempts() {
        val pin = PinManager(context)
        assertFalse(pin.isPinSet())
        assertFalse("Short PIN must be rejected", pin.setPin("12"))
        assertFalse("Alpha PIN must be rejected", pin.setPin("12ab"))

        assertTrue(pin.setPin("4829"))
        assertTrue(pin.isPinSet())

        // Raw PIN must NEVER be stored in SharedPreferences
        val rawPrefs = context.getSharedPreferences("sonic_security_pin_store", Context.MODE_PRIVATE).all.toString()
        assertFalse("Raw PIN leaked into SharedPreferences", rawPrefs.contains("4829"))

        // Correct PIN verifies cleanly
        assertEquals(PinVerifyResult.Verified, pin.verifyPin("4829"))

        // 4 wrong attempts decrement remaining counter; 5th locks out for 30s
        for (expectedRemaining in listOf(4, 3, 2, 1)) {
            val res = pin.verifyPin("0000")
            assertEquals(PinVerifyResult.Invalid(expectedRemaining), res)
        }
        val locked = pin.verifyPin("0000")
        assertTrue("Expected lockout on 5th failed attempt", locked is PinVerifyResult.LockedOut)
        assertTrue((locked as PinVerifyResult.LockedOut).secondsRemaining in 1..30)

        // Even the correct PIN is blocked during temporary lockout
        assertTrue(pin.verifyPin("4829") is PinVerifyResult.LockedOut)
    }

    @Test
    fun commandGuardRefusesPinRevealAndClassifiesEnHiCommands() {
        assertTrue(CommandGuard.isPinRevealAttempt("what is the pin"))
        assertTrue(CommandGuard.isPinRevealAttempt("मेरा पिन क्या है"))
        assertTrue(CommandGuard.isPinRevealAttempt("पिन बताओ"))
        assertFalse(CommandGuard.isPinRevealAttempt("open youtube"))

        assertEquals(CommandSensitivity.SENSITIVE, CommandGuard.classify("clear history").sensitivity)
        assertEquals(CommandSensitivity.SENSITIVE, CommandGuard.classify("मेमोरी साफ करो").sensitivity)
        assertEquals(CommandSensitivity.PRIVATE, CommandGuard.classify("what do you remember about me").sensitivity)
        assertEquals(CommandSensitivity.PRIVATE, CommandGuard.classify("मेरी सेटिंग दिखाओ").sensitivity)
        assertEquals(CommandSensitivity.PUBLIC, CommandGuard.classify("explain gravity").sensitivity)

        val mem = CommandGuard.classify("remember that my coffee order is latte")
        assertTrue(mem.isRememberRequest)
        assertEquals(CommandSensitivity.PRIVATE, mem.sensitivity)
        assertEquals("my coffee order is latte", mem.extractedMemoryText)
    }

    @Test
    fun ambientRecordingStoreBlocksRecordingWithoutConsentAndPreventsPathTraversal() {
        val store = AmbientRecordingStore(context)
        assertFalse(store.isConsentConfirmed())
        assertNull("Recording session MUST be refused without consent", store.openConsentRecordingSession())

        store.setRecordingConsentConfirmed(true)
        val session = store.openConsentRecordingSession()
        assertNotNull(session)
        session!!.writePcm(ShortArray(1024) { 500 }, 1024)
        session.close()
        store.refreshRecordings()

        assertEquals(1, store.recordings.value.size)
        val savedName = store.recordings.value.first().fileName
        assertTrue("WAV file should be larger than 44-byte header", store.recordings.value.first().sizeBytes > 44L)

        // Path traversal must be rejected
        assertFalse(store.deleteRecording("../sonic_security_pin_store.xml"))
        assertTrue(store.deleteRecording(savedName))
        assertEquals(0, store.recordings.value.size)
    }

    @Test
    fun phoneActionControllerFailsSafelyWithoutContactsOrAccessibility() {
        val callNoNumber = PhoneActionController.execute(
            context,
            PhoneAction.PhoneCall(recipientQuery = "UnknownPerson", resolvedPhone = null, resolvedName = null),
        )
        assertFalse(callNoNumber.success)

        val waCallNoNumber = PhoneActionController.execute(
            context,
            PhoneAction.WhatsAppCall(recipientQuery = "UnknownPerson", resolvedPhone = null, resolvedName = null),
        )
        assertFalse(waCallNoNumber.success)

        val autoTypeNoService = PhoneActionController.execute(
            context,
            PhoneAction.AutoType(text = "Hello"),
        )
        assertFalse(autoTypeNoService.success)
        assertTrue(autoTypeNoService.message.contains("Accessibility", ignoreCase = true))
    }
}
