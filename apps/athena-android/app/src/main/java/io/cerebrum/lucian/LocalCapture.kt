package io.cerebrum.lucian

import android.content.Context
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.PhoneNumberUtils
import java.io.IOException
import java.util.Locale

data class LocalCapture(val calls: List<CallRecord>, val messages: List<MessageRecord>)

data class CallRecord(
    val occurredAt: Long,
    val number: String,
    val contactName: String?,
    val durationSeconds: Long,
    val direction: String,
) {
    val recordId: String
        get() = listOf(occurredAt, number, durationSeconds, direction).joinToString("|")
}

data class MessageRecord(
    val occurredAt: Long,
    val address: String,
    val contactName: String?,
    val body: String,
    val direction: String,
) {
    val recordId: String
        get() = listOf(occurredAt, address, direction, body).joinToString("|")
}

class LocalCaptureReader(private val context: Context) {
    fun read(): LocalCapture = LocalCapture(readCalls(), readMessages())

    private fun readCalls(): List<CallRecord> {
        val names = contactNames()
        val result = mutableListOf<CallRecord>()
        val projection = arrayOf(CallLog.Calls.DATE, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DURATION)
        val cursor = context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            null,
            null,
            "${CallLog.Calls.DATE} DESC",
        ) ?: throw IOException("Call log provider returned no cursor")
        cursor.use {
            val date = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
            val number = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
            val type = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
            val duration = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)
            while (cursor.moveToNext()) {
                val phone = cursor.getString(number).orEmpty()
                result += CallRecord(cursor.getLong(date), phone, normalise(phone)?.let(names::get), cursor.getLong(duration), callDirection(cursor.getInt(type)))
            }
        }
        return result
    }

    private fun readMessages(): List<MessageRecord> {
        val names = contactNames()
        val result = mutableListOf<MessageRecord>()
        val projection = arrayOf(Telephony.Sms.DATE, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.TYPE)
        context.contentResolver.query(Telephony.Sms.CONTENT_URI, projection, null, null, "${Telephony.Sms.DATE} DESC")?.use { cursor ->
            val date = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
            val address = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val body = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val type = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
            while (cursor.moveToNext()) {
                val phone = cursor.getString(address).orEmpty()
                val direction = messageDirection(cursor.getInt(type))
                result += MessageRecord(cursor.getLong(date), phone, normalise(phone)?.let(names::get), cursor.getString(body).orEmpty(), direction)
            }
        }
        return result
    }

    private fun contactNames(): Map<String, String?> {
        val names = mutableMapOf<String, MutableSet<String>>()
        val projection = arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        context.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, projection, null, null, null)?.use { cursor ->
            val number = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val name = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val key = normalise(cursor.getString(number).orEmpty()) ?: continue
                val label = cursor.getString(name).orEmpty()
                if (label.isNotBlank()) names.getOrPut(key) { mutableSetOf() }.add(label)
            }
        }
        return names.mapValues { (_, labels) -> labels.singleOrNull() }
    }

    private fun normalise(value: String): String? = PhoneNumberUtils.formatNumberToE164(value, Locale.getDefault().country)

    private fun callDirection(type: Int): String = when (type) {
        CallLog.Calls.INCOMING_TYPE -> "Incoming"
        CallLog.Calls.OUTGOING_TYPE -> "Outgoing"
        CallLog.Calls.MISSED_TYPE -> "Missed"
        CallLog.Calls.VOICEMAIL_TYPE -> "Voicemail"
        CallLog.Calls.REJECTED_TYPE -> "Rejected"
        CallLog.Calls.BLOCKED_TYPE -> "Blocked"
        else -> "Unknown"
    }

    private fun messageDirection(type: Int): String = when (type) {
        Telephony.Sms.MESSAGE_TYPE_SENT,
        Telephony.Sms.MESSAGE_TYPE_OUTBOX,
        -> "Outgoing"
        Telephony.Sms.MESSAGE_TYPE_INBOX,
        Telephony.Sms.MESSAGE_TYPE_ALL,
        -> "Incoming"
        Telephony.Sms.MESSAGE_TYPE_DRAFT -> "Draft"
        Telephony.Sms.MESSAGE_TYPE_FAILED -> "Failed"
        Telephony.Sms.MESSAGE_TYPE_QUEUED -> "Queued"
        else -> "Unknown"
    }
}
