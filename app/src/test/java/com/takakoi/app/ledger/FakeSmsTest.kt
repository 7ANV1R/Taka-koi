package com.takakoi.app.ledger

import com.takakoi.app.core.TxnKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Texts made to look like a bank SMS must not count as money. */
class FakeSmsTest {
    // Someone types a bKash-looking text from a phone number: it isn't from bKash, so it isn't read at all.
    @Test fun phoneNumberSenderIsIgnored() {
        val fake = sms("+8801712345678", 0, "You have received Tk 5,000.00 from 01700000000. Ref 1. Fee Tk 0.00. Balance Tk 5,016.50. TrxID FAKE1 at 09/12/2026 13:03")
        assertTrue(testLedger(listOf(fake)).txns.isEmpty())
    }

    // A spoofed sender with a made-up balance: the next real SMS carries on from the balance before it.
    @Test fun madeUpBalanceIsMarkedFake() {
        val l = testLedger(listOf(
            bkashRecv(0, "1,000.00", "01700000000", "1,000.00"),
            bkashRecv(10, "5,000.00", "01800000000", "9,999.00"),
            bkashPay(20, "100.00", "Daraz", "900.00"),
        ))
        val fake = l.txns.single { it.amount == 500_000L }
        assertEquals(TxnKind.FAKE, fake.kind)
        assertFalse(fake.countsInTotals)
        assertEquals(90_000L, l.accounts.single().lastBalance)
    }

    // A real SMS after a missed one doesn't fit the chain either, but the next SMS carries on from it: not fake.
    @Test fun missedSmsIsNotFake() {
        val t = testLedger(listOf(
            bkashRecv(0, "1,000.00", "01700000000", "1,000.00"),
            bkashRecv(10, "500.00", "01800000000", "1,700.00"),
            bkashPay(20, "100.00", "Daraz", "1,600.00"),
        )).txns
        assertFalse(t.any { it.kind == TxnKind.FAKE })
    }
}
