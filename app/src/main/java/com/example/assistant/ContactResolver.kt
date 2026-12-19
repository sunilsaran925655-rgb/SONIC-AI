package com.example.assistant

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String,
    val normalizedDigits: String,
    val whatsappVoipUri: Uri? = null,
)

/**
 * Official Android ContactsContract lookup helper (requires explicit READ_CONTACTS runtime consent).
 * Returns real device contacts only — never returns placeholder or fake contacts.
 */
object ContactResolver {

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun normalizePhoneDigits(raw: String): String =
        raw.filter { it.isDigit() || it == '+' }

    fun findContactsByName(context: Context, queryName: String, maxResults: Int = 8): List<ContactMatch> {
        val clean = queryName.trim()
        if (clean.isEmpty() || !hasContactsPermission(context)) return emptyList()

        val results = LinkedHashMap<String, ContactMatch>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%$clean%")

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                args,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)

                while (cursor.moveToNext() && results.size < maxResults) {
                    val contactId = cursor.getLong(idIdx)
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val number = cursor.getString(numIdx)?.trim().orEmpty()
                    val digits = normalizePhoneDigits(number)
                    if (name.isBlank() || digits.length < 5) continue

                    val key = "${name.lowercase()}_${digits.takeLast(10)}"
                    if (!results.containsKey(key)) {
                        val voipUri = findWhatsAppVoipUri(context, contactId)
                        results[key] = ContactMatch(
                            displayName = name,
                            phoneNumber = number,
                            normalizedDigits = digits,
                            whatsappVoipUri = voipUri,
                        )
                    }
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        } catch (_: Exception) {
            return emptyList()
        }

        // Prioritize exact or prefix matches first
        val lowerQuery = clean.lowercase()
        return results.values.sortedWith(
            compareBy<ContactMatch> {
                when {
                    it.displayName.lowercase() == lowerQuery -> 0
                    it.displayName.lowercase().startsWith(lowerQuery) -> 1
                    else -> 2
                }
            }.thenBy { it.displayName.lowercase() }
        )
    }

    /**
     * Queries official WhatsApp VoIP call data rows exposed via ContactsContract when available.
     * Never bypasses WhatsApp or Android security.
     */
    private fun findWhatsAppVoipUri(context: Context, contactId: Long): Uri? {
        val projection = arrayOf(ContactsContract.Data._ID)
        val selection = "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?"
        val args = arrayOf(
            contactId.toString(),
            "vnd.android.cursor.item/vnd.com.whatsapp.voip.call",
        )
        return try {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                selection,
                args,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val dataId = cursor.getLong(0)
                    Uri.withAppendedPath(ContactsContract.Data.CONTENT_URI, dataId.toString())
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
