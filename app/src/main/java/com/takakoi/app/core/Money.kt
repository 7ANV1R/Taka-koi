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

/** Short taka for tight spots: thousand (K), lakh (L), crore (Cr), three significant digits at most. Sign not included. */
fun compactTaka(poisha: Long): String {
    val t = kotlin.math.abs(poisha) / 100.0
    if (t < 1000) return "৳" + kotlin.math.round(t).toLong()
    val units = listOf(1e3 to "K", 1e5 to "L", 1e7 to "Cr")
    var i = units.indexOfLast { t >= it.first }
    fun shown(v: Double) = when { v >= 100 -> "%.0f"; v >= 10 -> "%.1f"; else -> "%.2f" }.format(java.util.Locale.US, v).toDouble()
    var v = shown(t / units[i].first)
    // 99.99 lakh rounds to 100: say 1 crore instead. (1000 thousand is 10 lakh, so K steps by 100 too.)
    if (i < units.lastIndex && v * units[i].first >= units[i + 1].first) { i++; v = shown(t / units[i].first) }
    val n = if (v == kotlin.math.floor(v)) v.toLong().toString() else v.toString().trimEnd('0').trimEnd('.')
    return "৳" + n + units[i].second
}
