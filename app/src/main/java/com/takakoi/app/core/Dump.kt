package com.takakoi.app.core

private val ROW = Regex("""^Row: \d+ (?:_id=\d+, )?address=(.*?), date=(\d+), body=""", RegexOption.MULTILINE)

/** Parses `adb shell content query --uri content://sms/inbox` output. Used by debug import and local checks. */
fun parseSmsDump(text: String): List<RawSms> {
    val heads = ROW.findAll(text).toList()
    return heads.mapIndexed { i, m ->
        val end = heads.getOrNull(i + 1)?.range?.first ?: text.length
        val body = text.substring(m.range.last + 1, end).removeSuffix("\n")
        val sender = m.groupValues[1]
        val date = m.groupValues[2].toLong()
        RawSms(smsKey(sender, date, body), sender, date, body)
    }
}
