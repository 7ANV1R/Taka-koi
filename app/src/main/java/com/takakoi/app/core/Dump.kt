package com.takakoi.app.core

private val ROW = Regex("""^Row: \d+ (?:_id=\d+, )?address=(.*?), date=(\d+), body=""", RegexOption.MULTILINE)

/** Parses `adb shell content query --uri content://sms/inbox` output. Used by debug import and local checks. */
fun parseSmsDump(text: String): List<RawSms> {
    // One matcher for the whole text: findAll() makes one per row, and on Android each copies the whole text.
    val m = ROW.toPattern().matcher(text)
    val heads = ArrayList<Triple<Int, Int, Pair<String, Long>>>() // row start, body start, (sender, date)
    while (m.find()) heads += Triple(m.start(), m.end(), m.group(1) to m.group(2).toLong())
    return heads.mapIndexed { i, (_, bodyStart, sd) ->
        val end = heads.getOrNull(i + 1)?.first ?: text.length
        val body = text.substring(bodyStart, end).removeSuffix("\n")
        RawSms(smsKey(sd.first, sd.second, body), sd.first, sd.second, body)
    }
}
