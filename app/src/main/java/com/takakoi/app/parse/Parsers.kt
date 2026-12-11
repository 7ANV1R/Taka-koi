package com.takakoi.app.parse

import com.takakoi.app.core.Bank
import com.takakoi.app.core.Owner
import com.takakoi.app.core.ParsedSms
import com.takakoi.app.core.parseTaka

/** Amount like 25,332 / 25332.72 / 0.91. */
internal const val AMT = """(\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)(?![\d])"""

internal fun Regex.amount(body: String, group: Int = 1): Long? = find(body)?.groupValues?.get(group)?.let(::parseTaka)
internal fun Regex.text(body: String, group: Int = 1): String? = find(body)?.groupValues?.get(group)?.trim()
internal fun rx(p: String) = Regex(p, setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

fun parse(sender: String, body: String, owner: Owner = Owner()): ParsedSms = when (Bank.of(sender)) {
    Bank.CITY -> CityParser.parse(body)
    Bank.STANCHART -> StanChartParser.parse(body, owner)
    Bank.EBL -> EblParser.parse(body)
    Bank.IBBL -> IbblParser.parse(body, owner)
    Bank.BKASH -> BkashParser.parse(body)
    null -> ParsedSms.Ignore
}
