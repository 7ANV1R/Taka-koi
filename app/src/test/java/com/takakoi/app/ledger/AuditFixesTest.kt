package com.takakoi.app.ledger

import com.takakoi.app.core.Bank
import com.takakoi.app.core.RawSms
import com.takakoi.app.core.TxnKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Findings from the logic audit after the redesign. Each test failed before its fix. */
class AuditFixesTest {
    private fun ledger(vararg raws: RawSms) = testLedger(raws.toList())
    private fun bkashCashIn(min: Long, amt: String, bal: String) =
        sms("bKash", min, "Cash In Tk $amt from 01700000000 successful. Fee Tk 0.00. Balance Tk $bal. TrxID X at 09/12/2026 13:03")

    // An OTP that names a transfer (NPSB) must not turn the transfer into a payment: it can still be your own move.
    @Test fun transferOtpKeepsItATransfer() {
        val t = ledger(cityOtp(0, "10,000.00", "NPSB Fund Transfer"), cityOut(1, "10,000", "5,000"), scIn(30, "10,000.00", "60,000.00")).txns
        assertEquals(listOf(TxnKind.TRANSFER_OUT, TxnKind.TRANSFER_IN), t.map { it.kind })
    }

    // Adding money to a wallet right after paying the same amount is not a refund.
    @Test fun walletTopUpIsNotARefund() {
        val t = ledger(bkashPay(0, "1,000.00", "Daraz", "0.00"), bkashIn(10, "1,000.00", "City Bank", "1,000.00")).txns
        assertFalse(t.any { it.reversed })
    }

    // Paying the card right after a swipe of the same amount is not a refund of the swipe.
    @Test fun cardPaymentIsNotARefund() {
        val t = ledger(eblBuy(0, "5,000.00", "SHOP", "95,000.00"), eblPay(10, "5,000.00", "100,000.00")).txns
        assertFalse(t.any { it.reversed })
    }

    // Cash put in at a bKash agent is not the other side of a bank transfer you sent to someone.
    @Test fun agentCashInIsNotYourTransfer() {
        val t = ledger(cityOut(0, "2,000", "8,000"), bkashCashIn(600, "2,000.00", "2,016.50")).txns
        assertEquals(TxnKind.EXPENSE, t.first { it.accountId.startsWith("CITY") }.kind)
    }

    // A later SMS without a balance still moves the balance: net worth must not stay at the old figure.
    @Test fun balanceRollsForwardPastSmsWithoutBalance() {
        val a = ledger(scIn(0, "1,000.00", "50,000.00"), scAtmNoBal(10, "2,000.00")).accounts.single()
        assertEquals(4_800_000L, a.lastBalance)
    }

    // Phones and carriers differ in sender case; a bank SMS must not be dropped for it.
    @Test fun senderMatchIgnoresCase() {
        assertEquals(Bank.CITY, Bank.of("City Bank"))
        assertEquals(Bank.BKASH, Bank.of("BKASH"))
    }

    // A "Balance is" SMS is the freshest balance there is.
    @Test fun balanceOnlySmsUpdatesTheBalance() {
        val a = ledger(ibblIn(0, "100", "500"), sms("IBBL", 60, "Dear Customer, Balance is 6963, Helpline-16259")).accounts.single { it.bank == Bank.IBBL }
        assertEquals(696_300L, a.lastBalance)
    }
}
