package com.takakoi.app.core

import java.security.MessageDigest

private val TAKA = Regex("""\d{1,3}(?:,\d{2,3})*(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?""")

/** "25,332.72" -> 2533272 poisha. String math only: money never touches floating point. */
fun parseTaka(s: String): Long {
    val t = s.trim()
    require(TAKA.matches(t)) { "Not an amount: $s" }
    val (whole, frac) = t.replace(",", "").split('.').let { it[0] to it.getOrElse(1) { "" } }
    return whole.toLong() * 100 + frac.padEnd(2, '0').toLong()
}

/** 2533272 -> "৳25,332.72"; 18000 -> "৳180"; -500 -> "-৳5". */
fun formatTaka(poisha: Long): String {
    val abs = kotlin.math.abs(poisha)
    val whole = (abs / 100).toString().reversed().chunked(3).joinToString(",").reversed()
    val frac = abs % 100
    return (if (poisha < 0) "-" else "") + "৳" + whole + (if (frac == 0L) "" else ".%02d".format(frac))
}

fun smsKey(sender: String, date: Long, body: String): String =
    MessageDigest.getInstance("SHA-256").digest("$sender|$date|$body".toByteArray())
        .joinToString("") { "%02x".format(it) }
