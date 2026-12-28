package io.cerebrum.lucian

import android.content.Context
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.PhoneNumberUtils
import java.io.IOException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class LocalCapture(val calls: List<CallRecord>, val messages: List<MessageRecord>)

data class CallRecord(
    val recordId: String,
    val occurredAt: Long,
    val number: String,
    val contactName: String?,
    val durationSeconds: Long,
    val direction: String,
) {
    val legacyRecordId: String get() = listOf(occurredAt, number, durationSeconds, direction).joinToString("|")
}

data class MessageRecord(
    val recordId: String,
    val occurredAt: Long,
    val address: String,
    val contactName: String?,
    val body: String,
    val direction: String,
) {
    val legacyRecordId: String get() = listOf(occurredAt, address, direction, body).joinToString("|")
}

class LocalCaptureReader(private val context: Context) {
    private val sourceId: String by lazy {
        synchronized(LocalCaptureReader::class.java) {
            val prefs = context.getSharedPreferences("capture_source", Context.MODE_PRIVATE)
            prefs.getString("id", null) ?: UUID.randomUUID().toString().also {
                check(prefs.edit().putString("id", it).commit()) { "Could not save capture source ID" }
            }
        }
    }

    fun readRecent(): LocalCapture {
        val now = System.currentTimeMillis()
        val lastSuccess = context.getSharedPreferences("sync_state", Context.MODE_PRIVATE).getLong("last_synced_at", 0)
        val start = now - TimeUnit.DAYS.toMillis(7)
        val since = if (lastSuccess in 1..now) minOf(start, lastSuccess - TimeUnit.DAYS.toMillis(1)) else start
        return read(since)
    }
    fun read(since: Long? = null): LocalCapture = LocalCapture(readCalls(since), readMessages(since))

    private fun readCalls(since: Long?): List<CallRecord> {
        val names = contactNames()
        val result = mutableListOf<CallRecord>()
        val projection = arrayOf(CallLog.Calls._ID, CallLog.Calls.DATE, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DURATION)
        val cursor = context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            since?.let { "${CallLog.Calls.DATE} >= ?" },
            since?.let { arrayOf(it.toString()) },
            "${CallLog.Calls.DATE} DESC",
        ) ?: throw IOException("Call log provider returned no cursor")
        cursor.use {
            val date = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
            val id = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
            val number = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
            val type = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
            val duration = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)
            while (cursor.moveToNext()) {
                val phone = cursor.getString(number).orEmpty()
                result += CallRecord("call:$sourceId:${cursor.getLong(id)}", cursor.getLong(date), phone, normalise(phone)?.let(names::get), cursor.getLong(duration), callDirection(cursor.getInt(type)))
            }
        }
        return result
    }

    private fun readMessages(since: Long?): List<MessageRecord> {
        val names = contactNames()
        val result = mutableListOf<MessageRecord>()
        val projection = arrayOf(Telephony.Sms._ID, Telephony.Sms.DATE, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.TYPE)
        val cursor = context.contentResolver.query(Telephony.Sms.CONTENT_URI, projection,
            since?.let { "${Telephony.Sms.DATE} >= ?" }, since?.let { arrayOf(it.toString()) }, "${Telephony.Sms.DATE} DESC")
            ?: throw IOException("SMS provider returned no cursor")
        cursor.use {
            val id = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
            val date = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
            val address = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val body = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val type = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
            while (cursor.moveToNext()) {
                val phone = cursor.getString(address).orEmpty()
                val direction = messageDirection(cursor.getInt(type))
                result += MessageRecord("sms:$sourceId:${cursor.getLong(id)}", cursor.getLong(date), phone, normalise(phone)?.let(names::get), cursor.getString(body).orEmpty(), direction)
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
