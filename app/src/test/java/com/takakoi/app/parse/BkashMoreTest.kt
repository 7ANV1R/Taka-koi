package com.takakoi.app.parse

import com.takakoi.app.core.Channel
import com.takakoi.app.core.ParsedSms
import org.junit.Assert.assertEquals
import org.junit.Test

// 7. bKash Send Money, Cash Out and Cash In. Wording from public bKash SMS; check against a real one when it appears.
class BkashMoreTest {
    @Test fun sendMoney() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 50000, balanceAfter = 123456, channel = Channel.TRANSFER, counterparty = "01700000000", fee = 500),
        parse("bKash", "Send Money Tk 500.00 to 01700000000 successful. Ref 1. Fee Tk 5.00. Balance Tk 1,234.56. TrxID ABC at 11/12/2026 10:00"),
    )

    @Test fun cashOut() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 100000, balanceAfter = 21550, channel = Channel.ATM, counterparty = "01700000000", fee = 1850),
        parse("bKash", "Cash Out Tk 1,000.00 to 01700000000 successful. Fee Tk 18.50. Balance Tk 215.50. TrxID ABC at 11/12/2026 10:00"),
    )

    @Test fun cashIn() = assertEquals(
        ParsedSms.Txn(debit = false, amount = 50000, balanceAfter = 173456, channel = Channel.CASH_IN, counterparty = "01700000000"),
        parse("bKash", "Cash In Tk 500.00 from 01700000000 successful. Fee Tk 0.00. Balance Tk 1,734.56. TrxID ABC at 11/12/2026 10:00"),
    )
}
