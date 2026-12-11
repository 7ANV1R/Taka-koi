package com.takakoi.app.parse

import com.takakoi.app.core.Channel
import com.takakoi.app.core.ParsedSms
import com.takakoi.app.core.parseTaka

internal object CityParser {
    private val otpA = rx("""OTP is \d+ for Tk\.\s*$AMT (.+?) txn in Citytouch""")
    private val otpB = rx("""For Tk\.\s*$AMT (.+?) txn in Citytouch, OTP is""")
    private val otpCard = rx("""For BDT $AMT transaction at (.+?), OTP is""")
    private val move = rx("""Tk\.\s*$AMT (Withdrawal|Purchased|Deposit)""")
    private val balance = rx("""Tk\.\s*$AMT Balance""")
    private val mask = rx("""A/C:\s*\S*(\d{4})\b""")
    private val channel = rx("""([A-Z/\-]+) TXN""")
    private val fee = rx("""Fee:\s*Tk\.?\s*$AMT""")
    private val dps = rx("""DPS account .*?Installment Amount BDT $AMT has been closed""")

    fun parse(body: String): ParsedSms {
        (otpA.find(body) ?: otpB.find(body) ?: otpCard.find(body))?.let { return ParsedSms.Otp(parseTaka(it.groupValues[1]), it.groupValues[2].trim()) }
        dps.amount(body)?.let { return ParsedSms.Txn(debit = false, amount = it, channel = Channel.DPS) }
        val m = move.find(body) ?: return ParsedSms.Ignore
        val kind = m.groupValues[2].lowercase()
        val ch = when {
            kind == "deposit" -> Channel.DEPOSIT
            kind == "purchased" -> Channel.PURCHASE
            else -> when (channel.text(body)?.uppercase()) {
                "ATM" -> Channel.ATM
                "E-COMM/POS" -> Channel.PURCHASE
                else -> Channel.TRANSFER
            }
        }
        return ParsedSms.Txn(
            debit = kind != "deposit",
            amount = parseTaka(m.groupValues[1]),
            balanceAfter = balance.amount(body),
            mask = mask.text(body),
            channel = ch,
            fee = fee.amount(body) ?: 0,
        )
    }
}
