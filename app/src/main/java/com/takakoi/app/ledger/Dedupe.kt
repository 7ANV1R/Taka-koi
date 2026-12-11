package com.takakoi.app.ledger

import com.takakoi.app.core.RawSms

internal const val MINUTE = 60_000L
internal const val HOUR_MS = 60 * MINUTE

/**
 * One entry per SMS key (sender + time + body), so re-scans never duplicate.
 * Identical bodies at different times are separate events: City sent "Tk. 4,100 Deposit | Tk. 6,159 Balance"
 * three times on 10 Sep, all real (failed attempts and their reversals).
 */
internal fun dedupe(sorted: List<RawSms>): List<RawSms> = sorted.distinctBy { it.key }
