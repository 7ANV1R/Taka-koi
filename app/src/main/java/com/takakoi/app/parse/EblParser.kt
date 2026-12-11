package com.takakoi.app.parse

import com.takakoi.app.core.Channel
import com.takakoi.app.core.ParsedSms
import com.takakoi.app.core.parseTaka

internal object EblParser {
    private val purchase = rx("""Purchase txn BDT $AMT from (.+?)\. Card \S*(\d{4}) on .*?Balance: BDT $AMT""")
    private val payment = rx("""Payment of BDT $AMT credited to Card \S*(\d{4}) on .*?Balance: BDT $AMT""")
    private val bill = rx("""Monthly bill \S*(\d{4}) \w+; Total Due: BDT $AMT, Min Due: BDT $AMT, Last Pmt: ([\w-]+)""")

    fun parse(body: String): ParsedSms {
        purchase.find(body)?.let {
            val (amt, merchant, mask, bal) = it.destructured
            return ParsedSms.Txn(
                debit = true, amount = parseTaka(amt), balanceAfter = parseTaka(bal), mask = mask,
                merchant = merchant.replace(Regex("""\d+$"""), "").trim(), channel = Channel.PURCHASE,
            )
        }
        payment.find(body)?.let {
            val (amt, mask, bal) = it.destructured
            return ParsedSms.Txn(debit = false, amount = parseTaka(amt), balanceAfter = parseTaka(bal), mask = mask, channel = Channel.CARD_PAYMENT)
        }
        bill.find(body)?.let {
            val (mask, due, min, date) = it.destructured
            return ParsedSms.CardBill(mask, parseTaka(due), parseTaka(min), date)
        }
        return ParsedSms.Ignore
    }
}
