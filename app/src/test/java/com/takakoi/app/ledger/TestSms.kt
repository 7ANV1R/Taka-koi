package com.takakoi.app.ledger

import com.takakoi.app.core.Owner
import com.takakoi.app.core.RawSms
import com.takakoi.app.core.TxnEdit
import com.takakoi.app.core.smsKey

/** A made-up owner: tests never carry a real person's number or name. */
internal val ME = Owner(walletNumbers = setOf("01700000077"), names = setOf("Test Owner", "Owner CityBank"))
internal fun testLedger(raws: List<RawSms>, edits: Map<String, TxnEdit> = emptyMap()) = buildLedger(raws, edits, owner = ME)

internal const val T0 = 1_780_000_000_000L
internal const val MIN = 60_000L
internal const val HOUR = 60 * MIN

internal fun sms(sender: String, minute: Long, body: String): RawSms {
    val date = T0 + minute * MIN
    return RawSms(smsKey(sender, date, body), sender, date, body)
}

internal fun cityOut(min: Long, amt: String, bal: String, ch: String = "CITYTOUCH", fee: String? = null) =
    sms("CITY BANK", min, "01-Dec-2026\n$ch TXN\nTk. $amt Withdrawal\nTk. $bal Balance\nA/C: 1111***7070" + (fee?.let { "\nNPSB Fee: Tk $it" } ?: ""))
internal fun cityIn(min: Long, amt: String, bal: String) =
    sms("CITY BANK", min, "01-Dec-2026\nTk. $amt Deposit\nTk. $bal Balance\nA/C: 1111***7070")
internal fun cityOtp(min: Long, amt: String, merchant: String) =
    sms("CITY BANK", min, "OTP is 1234 for Tk. $amt $merchant txn in Citytouch, validity 2 min.")
internal fun eblBuy(min: Long, amt: String, merchant: String, bal: String) =
    sms("EBL", min, "EBL CARDS: Purchase txn BDT $amt from $merchant. Card 5210771100**4321 on 07-Dec-26 06:01:26 PM BST. Balance: BDT $bal. EBL Helpline 16230")
internal fun eblPay(min: Long, amt: String, bal: String) =
    sms("EBL", min, "EBL CARDS: Payment of BDT $amt credited to Card 5210771100**4321 on 01-Dec-26 11:00:53 AM. Balance: BDT $bal. Thank You.")
internal fun eblBill(min: Long, due: String, minDue: String, by: String) =
    sms("EBL", min, "Monthly bill 5210771100******4321 NOV2026; Total Due: BDT $due, Min Due: BDT $minDue, Last Pmt: $by. Statement link x")
internal fun ibblBuy(min: Long, amt: String, cur: String, merchant: String, bal: String) =
    sms("IBBL", min, "Dear IBB PLC CH\nPurchased $amt $cur\nat $merchant, US\non 06.12.26 10:49\nCard ***1357\nAvl Bal: $bal BDT\nHelp:16259")
internal fun ibblIn(min: Long, amt: String, bal: String) =
    sms("IBBL", min, "Dear Customer ATM Tk $amt has been credited to A/C209**55550000 Balance Tk.$bal Islami Bank Help:1,16259")
internal fun ibblAtm(min: Long, amt: String, bal: String) =
    sms("IBBL", min, "Dear IBB PLC CH\nWithdrawn $amt BDT\nATM/CRM: IBBL1088\nat 06.12.26 17:44\nCard ***1357\nAvl Bal: $bal BDT\nHelp:16259")
internal fun cellfin(min: Long, amt: String, wallet: String) =
    sms("IBBL", min, "CellFin\nSend Money bKash Successful.\nFrom: 1234567890000\nbKash Wallet: $wallet\nAmount: $amt")
internal fun bkashIn(min: Long, amt: String, from: String, bal: String) =
    sms("bKash", min, "You have received deposit from iBanking of Tk $amt from $from. Fee Tk 0.00. Balance Tk $bal. TrxID X at 09/12/2026 03:03")
internal fun bkashRecv(min: Long, amt: String, from: String, bal: String) =
    sms("bKash", min, "You have received Tk $amt from $from. Fee Tk 0.00. Balance Tk $bal. TrxID X at 12/11/2026 17:53")
internal fun bkashPay(min: Long, amt: String, to: String, bal: String) =
    sms("bKash", min, "Payment of Tk $amt to $to is successful. Balance Tk $bal. TrxID X at 09/12/2026 03:04")
internal fun scNps(min: Long, to: String, amt: String) =
    sms("StanChartBD", min, "Dear Customer,Your NPS transfer request to $to amount BDT $amt has been processed successfully.")
internal fun scIn(min: Long, amt: String, bal: String) =
    sms("StanChartBD", min, "Dear Client, BDT $amt was deposited to Acc. ending xxxxxxx8080 on 30-Nov-26. Available balance is now BDT $bal. For enquiries, please call 16233.")
internal fun scOut(min: Long, amt: String, bal: String) =
    sms("StanChartBD", min, "Dear Client, BDT $amt was withdrawn from Acc. ending xxxxxxx8080 on 03-Dec-26. Your available balance is now BDT $bal")
internal fun scAtmNoBal(min: Long, amt: String) =
    sms("StanChartBD", min, "Dear Client, BDT $amt were withdrawn from Account No. xxxxxxx8080 on 01-Dec-26 using an ATM. Thank you!")
internal fun scDebit(min: Long, amt: String, bal: String, sec: Long = 0) =
    sms("StanChartBD", min, "Dear Client, BDT $amt was debited from Acc. ending xxxxxxx8080 on 24-Oct-26. Available balance is now BDT $bal.").let { it.copy(date = it.date + sec * 1000) }
