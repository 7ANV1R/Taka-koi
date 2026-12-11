package com.takakoi.app.parse

import com.takakoi.app.core.Channel
import com.takakoi.app.core.Owner
import com.takakoi.app.core.ParsedSms
import com.takakoi.app.core.parseTaka

internal object IbblParser {
    private val purchased = rx("""Purchased $AMT (BDT|USD)\s+at (.+?),\s*[A-Z]{2}\s""")
    private val withdrawn = rx("""Withdrawn $AMT BDT""")
    private val avlBal = rx("""Avl Bal:\s*$AMT""")
    private val credited = rx("""Tk $AMT has been credited to A/C""")
    private val charge = rx("""Dear Customer (.+?):\s*Tk $AMT has been debited from A/C""")
    private val acBal = rx("""Balance Tk\.?\s*$AMT""")
    private val cellfin = rx("""Send Money bKash Successful.*?bKash Wallet:\s*\S*?(\d{4})\b.*?Amount:\s*$AMT""")
    private val balanceOnly = rx("""Balance is $AMT""")

    fun parse(body: String, owner: Owner): ParsedSms {
        purchased.find(body)?.let {
            val (amt, cur, merchant) = it.destructured
            return ParsedSms.Txn(
                debit = true, amount = parseTaka(amt), currency = cur.uppercase(), balanceAfter = avlBal.amount(body),
                merchant = merchant.replace(Regex("""\s+\d+$"""), "").trim(), channel = Channel.PURCHASE,
            )
        }
        withdrawn.amount(body)?.let { return ParsedSms.Txn(debit = true, amount = it, balanceAfter = avlBal.amount(body), channel = Channel.ATM) }
        credited.amount(body)?.let { return ParsedSms.Txn(debit = false, amount = it, balanceAfter = acBal.amount(body), channel = Channel.DEPOSIT) }
        charge.find(body)?.let {
            return ParsedSms.Txn(debit = true, amount = parseTaka(it.groupValues[2]), balanceAfter = acBal.amount(body),
                channel = Channel.BANK_CHARGE, merchant = it.groupValues[1].trim())
        }
        cellfin.find(body)?.let {
            val (last4, amt) = it.destructured
            return ParsedSms.Txn(debit = true, amount = parseTaka(amt), channel = Channel.TRANSFER,
                counterparty = "bKash ••$last4", ownTarget = owner.isOwnWallet(last4))
        }
        balanceOnly.amount(body)?.let { return ParsedSms.BalanceOnly(it) }
        return ParsedSms.Ignore
    }
}
