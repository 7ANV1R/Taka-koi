package com.takakoi.app.ledger

import com.takakoi.app.core.ParsedSms
import com.takakoi.app.core.RawSms
import com.takakoi.app.core.TxnEdit
import com.takakoi.app.core.TxnKind
import com.takakoi.app.parse.parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pins the findings from the final whole-branch review. */
class ReviewFixesTest {
    private fun ledger(vararg raws: RawSms, edits: Map<String, TxnEdit> = emptyMap()) = buildLedger(raws.toList(), edits).txns

    // 1. A whole amount followed by a comma must not crash the rebuild.
    @Test fun trailingCommaAmountParses() {
        assertEquals(ParsedSms.BalanceOnly(696300), parse("IBBL", "Dear Customer, Balance is 6963, Helpline-16259"))
        val t = ledger(cityIn(0, "30,000", "30,000"), cityOut(10, "25,010", "4,990", fee = "10, VAT: Tk 1.50"))
        assertEquals(1000L, t.single { it.kind == TxnKind.FEE }.amount)
    }

    // 3. A transfer to someone else is Send Money, never an own transfer.
    @Test fun sendToOtherPersonIsNotOwnTransfer() {
        val t = ledger(scNps(0, "Jane Doe", "2,000.00"), ibblIn(60, "1990", "5000.00"))
        assertTrue(t.none { it.kind == TxnKind.TRANSFER_OUT || it.kind == TxnKind.TRANSFER_IN })
        assertEquals(200000L, t.single { it.kind == TxnKind.EXPENSE }.amount)
    }

    // 4. A card bill payment with no matching debit is a transfer in, not income.
    @Test fun unlinkedCardPaymentIsTransferIn() {
        val t = ledger(eblPay(0, "25332.72", "101308.01")).single()
        assertEquals(TxnKind.TRANSFER_IN, t.kind)
        assertFalse(t.countsInTotals)
    }

    // 5. A USD entry takes the balance drop only when it is close to the rate estimate.
    @Test fun usdIgnoresUnrelatedGap() {
        val t = ledger(ibblIn(0, "1000", "10000.00"), ibblBuy(10, "10.00", "USD", "SHOP", "3700.00"))
        val usd = t.single { it.originalCurrency == "USD" }
        assertEquals(130000L, usd.amount); assertTrue(usd.estimated)
        assertEquals(500000L, t.single { it.kind == TxnKind.UNMATCHED }.amount)
    }

    @Test fun usdTakesCloseBalanceDrop() {
        val usd = ledger(ibblIn(0, "1000", "10000.00"), ibblBuy(10, "10.00", "USD", "SHOP", "8750.00")).single { it.originalCurrency == "USD" }
        assertEquals(125000L, usd.amount); assertFalse(usd.estimated)
    }

    // 8. A friend paying back the same amount is not a reversal; an unlink edit cancels a reversal.
    @Test fun personToPersonCreditIsNotReversal() {
        val t = ledger(bkashPay(0, "500.00", "KFC", "1000.00"), bkashRecv(10, "500.00", "01700000000", "1500.00"))
        assertTrue(t.none { it.reversed })
    }

    @Test fun unlinkEditCancelsReversal() {
        val raws = arrayOf(cityIn(0, "1,000", "1,000"), cityOut(10, "500", "500"), cityIn(20, "500", "1,000"))
        val debit = ledger(*raws).single { it.outflow && it.smsKey != null }
        assertTrue(debit.reversed)
        val t = ledger(*raws, edits = mapOf(debit.id to TxnEdit(debit.id, unlinked = true)))
        assertTrue(t.none { it.reversed })
    }

    // 9. A failed City transfer refunds amount plus fee: all three rows are a reversal.
    @Test fun failedCityTransferWithFeeIsReversal() {
        val t = ledger(cityIn(0, "30,000", "30,000"), cityOut(10, "25,010", "4,990", fee = "10"), cityIn(15, "25,010", "30,000"))
        assertEquals(3, t.count { it.reversed })
        assertTrue(t.none { it.countsInTotals && it.occurredAt > T0 })
    }
}
