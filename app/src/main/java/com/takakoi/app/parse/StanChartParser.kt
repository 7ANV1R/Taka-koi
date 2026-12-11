package com.takakoi.app.parse

import com.takakoi.app.core.Channel
import com.takakoi.app.core.Owner
import com.takakoi.app.core.ParsedSms
import com.takakoi.app.core.parseTaka

internal object StanChartParser {
    private val withdrawn = rx("""BDT $AMT (?:was|were) withdrawn from""")
    private val deposited = rx("""BDT $AMT (?:was|were) deposited to""")
    private val debited = rx("""BDT $AMT (?:was|were) debited from""")
    private val paidAt = rx("""BDT $AMT ha(?:ve|s) been paid at (.+?) using""")
    private val nps = rx("""NPS transfer request to (.+?) amount BDT $AMT""")
    private val balance = rx("""available balance is now BDT $AMT""")
    private val mask = rx("""(?:Acc\. ending|Account No\.)\s*x*(\d{4})\b""")

    fun parse(body: String, owner: Owner): ParsedSms {
        val bal = balance.amount(body)
        val m = mask.text(body)
        withdrawn.amount(body)?.let { return ParsedSms.Txn(debit = true, amount = it, balanceAfter = bal, mask = m, channel = Channel.ATM) }
        deposited.amount(body)?.let { return ParsedSms.Txn(debit = false, amount = it, balanceAfter = bal, mask = m, channel = Channel.DEPOSIT) }
        debited.amount(body)?.let { return ParsedSms.Txn(debit = true, amount = it, balanceAfter = bal, mask = m, channel = Channel.PAYMENT) }
        paidAt.find(body)?.let {
            return ParsedSms.Txn(debit = true, amount = parseTaka(it.groupValues[1]), merchant = it.groupValues[2].trim(), channel = Channel.PURCHASE)
        }
        nps.find(body)?.let {
            val name = it.groupValues[1].trim()
            return ParsedSms.Txn(debit = true, amount = parseTaka(it.groupValues[2]), channel = Channel.TRANSFER, counterparty = name, ownTarget = owner.isOwnPayee(name))
        }
        return ParsedSms.Ignore
    }
}
