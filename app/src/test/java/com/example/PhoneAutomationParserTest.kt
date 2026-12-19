package com.example

import com.example.assistant.AutomationCommandParser
import com.example.assistant.PhoneAction
import com.example.assistant.PhoneActionSensitivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneAutomationParserTest {

    @Test
    fun parsesWhatsAppMessagesEnglishAndHindi() {
        val en = AutomationCommandParser.parse("send whatsapp to Rahul saying I am on my way")
        assertTrue(en is PhoneAction.WhatsAppMessage)
        en as PhoneAction.WhatsAppMessage
        assertEquals("Rahul", en.recipientQuery)
        assertEquals("I am on my way", en.messageBody)
        assertEquals(PhoneActionSensitivity.PIN_AND_CONFIRM, en.sensitivity)

        val hi = AutomationCommandParser.parse("राहुल को व्हाट्सएप करो कि मैं आ रहा हूँ")
        assertTrue(hi is PhoneAction.WhatsAppMessage)
        hi as PhoneAction.WhatsAppMessage
        assertEquals("राहुल", hi.recipientQuery)
        assertEquals("मैं आ रहा हूँ", hi.messageBody)
    }

    @Test
    fun parsesWhatsAppCallsEnglishAndHindi() {
        val en = AutomationCommandParser.parse("whatsapp voice call Priya")
        assertTrue(en is PhoneAction.WhatsAppCall)
        en as PhoneAction.WhatsAppCall
        assertEquals("Priya", en.recipientQuery)
        assertEquals(PhoneActionSensitivity.PIN_AND_CONFIRM, en.sensitivity)

        val enAlt = AutomationCommandParser.parse("call Amit on whatsapp")
        assertTrue(enAlt is PhoneAction.WhatsAppCall)
        assertEquals("Amit", (enAlt as PhoneAction.WhatsAppCall).recipientQuery)

        val hi = AutomationCommandParser.parse("प्रिया को व्हाट्सएप कॉल करो")
        assertTrue(hi is PhoneAction.WhatsAppCall)
        assertEquals("प्रिया", (hi as PhoneAction.WhatsAppCall).recipientQuery)
    }

    @Test
    fun parsesPhoneCallsDialAndEndCall() {
        val callName = AutomationCommandParser.parse("call Mom")
        assertTrue(callName is PhoneAction.PhoneCall)
        assertEquals("Mom", (callName as PhoneAction.PhoneCall).recipientQuery)
        assertEquals(PhoneActionSensitivity.PIN_AND_CONFIRM, callName.sensitivity)

        val dial = AutomationCommandParser.parse("dial +91 98765 43210")
        assertTrue(dial is PhoneAction.DialNumber)
        assertEquals("+919876543210", (dial as PhoneAction.DialNumber).phoneNumber)

        val end = AutomationCommandParser.parse("end call")
        assertTrue(end is PhoneAction.EndCall)
        assertEquals(PhoneActionSensitivity.PIN_AND_CONFIRM, end!!.sensitivity)

        val endHi = AutomationCommandParser.parse("कॉल काटो")
        assertTrue(endHi is PhoneAction.EndCall)
    }

    @Test
    fun parsesAutoTypingEditingAndNavigation() {
        val type = AutomationCommandParser.parse("type good morning everyone")
        assertTrue(type is PhoneAction.AutoType)
        assertEquals("good morning everyone", (type as PhoneAction.AutoType).text)

        val paste = AutomationCommandParser.parse("paste")
        assertTrue(paste is PhoneAction.PasteText)

        val select = AutomationCommandParser.parse("select all")
        assertTrue(select is PhoneAction.SelectAll)

        val delWord = AutomationCommandParser.parse("delete last word")
        assertTrue(delWord is PhoneAction.DeleteText)
        assertTrue((delWord as PhoneAction.DeleteText).lastWordOnly)

        val replace = AutomationCommandParser.parse("replace hello with namaste")
        assertTrue(replace is PhoneAction.ReplaceText)
        replace as PhoneAction.ReplaceText
        assertEquals("hello", replace.findText)
        assertEquals("namaste", replace.replacementText)

        val back = AutomationCommandParser.parse("go back")
        assertTrue(back is PhoneAction.SystemNavigate)
        assertEquals("Back", (back as PhoneAction.SystemNavigate).label)
    }

    @Test
    fun parsesRemindersNotesAndApps() {
        val rem = AutomationCommandParser.parse("remind me to drink water at 6:30 pm")
        assertTrue(rem is PhoneAction.CreateReminder)
        rem as PhoneAction.CreateReminder
        assertEquals(18, rem.hour24)
        assertEquals(30, rem.minute)

        val note = AutomationCommandParser.parse("create note buy fresh milk")
        assertTrue(note is PhoneAction.CreateNote)
        assertEquals("buy fresh milk", (note as PhoneAction.CreateNote).noteContent)

        val chrome = AutomationCommandParser.parse("open chrome")
        assertTrue(chrome is PhoneAction.OpenApp)
        assertEquals("Chrome", (chrome as PhoneAction.OpenApp).appLabel)

        val a11y = AutomationCommandParser.parse("open accessibility settings")
        assertTrue(a11y is PhoneAction.OpenSettings)

        val read = AutomationCommandParser.parse("read my messages")
        assertNotNull(read)
        assertTrue(read is PhoneAction.ReadIncomingMessages)
    }
}
