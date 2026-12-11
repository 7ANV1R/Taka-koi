package com.takakoi.app.ledger

import com.takakoi.app.core.RawSms

internal const val MINUTE = 60_000L
internal const val HOUR_MS = 60 * MINUTE

/** Banks resend identical SMS (City, 10 Sep 22:37). Same sender + body within 10 min = one. Input must be time-sorted. */
internal fun dedupe(sorted: List<RawSms>): List<RawSms> {
    val lastKept = HashMap<String, Long>()
    return sorted.filter { r ->
        val k = r.sender + '\u0000' + r.body
        val prev = lastKept[k]
        if (prev != null && r.date - prev <= 10 * MINUTE) false else { lastKept[k] = r.date; true }
    }
}
