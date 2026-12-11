package com.takakoi.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony.Sms
import com.takakoi.app.core.Bank
import com.takakoi.app.core.RawSms
import com.takakoi.app.core.smsKey

class SmsSource(private val context: Context) {
    fun hasPermission() = context.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    /** Bank SMS with date >= [since]. Only the allowlisted senders are read; nothing else leaves the provider. */
    fun readSince(since: Long): List<RawSms> {
        if (!hasPermission()) return emptyList()
        val senders = Bank.allSenders.map { it.uppercase() }.toTypedArray()
        val selection = "${Sms.DATE} >= ? AND UPPER(TRIM(${Sms.ADDRESS})) IN (${senders.joinToString { "?" }})"
        val out = ArrayList<RawSms>()
        context.contentResolver.query(
            Sms.Inbox.CONTENT_URI, arrayOf(Sms.ADDRESS, Sms.DATE, Sms.BODY), selection, arrayOf(since.toString(), *senders), "${Sms.DATE} ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val sender = c.getString(0)?.let { a -> Bank.of(a)?.senders?.firstOrNull { it.equals(a.trim(), true) } } ?: continue
                val date = c.getLong(1)
                val body = c.getString(2) ?: continue
                out += RawSms(smsKey(sender, date, body), sender, date, body)
            }
        }
        return out
    }
}
