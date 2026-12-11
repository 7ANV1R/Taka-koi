package com.takakoi.app.parse

import com.takakoi.app.core.Channel
import com.takakoi.app.core.ParsedSms
import com.takakoi.app.core.parseTaka

internal object BkashParser {
    private val payment = rx("""Payment of Tk $AMT to (.+?) is successful""")
    private val depositIb = rx("""received deposit from iBanking of Tk $AMT from (.+?)\.\s""")
    private val deposit = rx("""received deposit of Tk $AMT from (.+?)\.\s""")
    private val received = rx("""You have received Tk $AMT from (.+?)\.\s""")
    private val bill = rx("""Bill successfully paid.*?Biller:\s*(.+?)\s*\n.*?Amount:\s*Tk $AMT""")
    private val sendMoney = rx("""Send Money Tk $AMT to (.+?) successful""")
    private val cashOut = rx("""Cash Out Tk $AMT to (.+?) successful""")
    private val cashIn = rx("""Cash In Tk $AMT from (.+?) successful""")
    private val fee = rx("""Fee:?\s*Tk $AMT""")
    private val balance = rx("""Balance Tk $AMT""")

    fun parse(body: String): ParsedSms {
        val bal = balance.amount(body)
        val f = fee.amount(body) ?: 0
        payment.find(body)?.let {
            return ParsedSms.Txn(debit = true, amount = parseTaka(it.groupValues[1]), balanceAfter = bal, merchant = it.groupValues[2].trim(), channel = Channel.PAYMENT, fee = f)
        }
        (depositIb.find(body) ?: deposit.find(body))?.let {
            return ParsedSms.Txn(debit = false, amount = parseTaka(it.groupValues[1]), balanceAfter = bal, channel = Channel.DEPOSIT, counterparty = it.groupValues[2].trim(), fee = f)
        }
        received.find(body)?.let {
            return ParsedSms.Txn(debit = false, amount = parseTaka(it.groupValues[1]), balanceAfter = bal, channel = Channel.RECEIVED, counterparty = it.groupValues[2].trim(), fee = f)
        }
        sendMoney.find(body)?.let {
            return ParsedSms.Txn(debit = true, amount = parseTaka(it.groupValues[1]), balanceAfter = bal, channel = Channel.TRANSFER, counterparty = it.groupValues[2].trim(), fee = f)
        }
        cashOut.find(body)?.let {
            return ParsedSms.Txn(debit = true, amount = parseTaka(it.groupValues[1]), balanceAfter = bal, channel = Channel.ATM, counterparty = it.groupValues[2].trim(), fee = f)
        }
        cashIn.find(body)?.let {
            return ParsedSms.Txn(debit = false, amount = parseTaka(it.groupValues[1]), balanceAfter = bal, channel = Channel.CASH_IN, counterparty = it.groupValues[2].trim(), fee = f)
        }
        bill.find(body)?.let {
            return ParsedSms.Txn(debit = true, amount = parseTaka(it.groupValues[2]), balanceAfter = bal, merchant = it.groupValues[1].trim(), channel = Channel.PAYMENT, fee = f)
        }
        return ParsedSms.Ignore
    }
}
