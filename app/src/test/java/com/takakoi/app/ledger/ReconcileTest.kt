package com.takakoi.app.ledger

import com.takakoi.app.core.TxnKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReconcileTest {
    private fun ledger(vararg raws: com.takakoi.app.core.RawSms) = buildLedger(raws.toList(), emptyMap())

    @Test fun usdFromBalanceDrop() {
        val t = ledger(ibblIn(0, "1000", "2302.32"), ibblBuy(10, "3.18", "USD", "NAME-CHEAP.COM* X", "1885.34")).txns
        val usd = t.single { it.originalCurrency == "USD" }
        assertEquals(41698L, usd.amount); assertEquals(318L, usd.originalAmount); assertFalse(usd.estimated)
        assertTrue(t.none { it.kind == TxnKind.FEE || it.kind == TxnKind.UNMATCHED })
    }

    @Test fun usdEstimated() {
        val usd = ledger(ibblBuy(0, "3.18", "USD", "NAME-CHEAP.COM* X", "1885.34")).txns.single()
        assertEquals(41340L, usd.amount); assertTrue(usd.estimated)
    }

    @Test fun hiddenFee() {
        val t = ledger(ibblAtm(0, "1000", "2963.37"), ibblBuy(10, "639.00", "BDT", "GOOGLE *YouTube", "2302.32")).txns
        val yt = t.single { it.merchant == "GOOGLE *YouTube" }
        val fee = t.single { it.kind == TxnKind.FEE }
        assertEquals(63900L, yt.amount); assertEquals(2205L, fee.amount); assertEquals(yt.id, fee.parentTxnId); assertTrue(fee.countsInTotals)
    }

    @Test fun noBalanceWaits() {
        val t = ledger(scIn(0, "7,000.00", "89,595.90"), scAtmNoBal(10, "20000.00"), scOut(20, "5,000.00", "64,595.90")).txns
        assertTrue(t.none { it.kind == TxnKind.FEE || it.kind == TxnKind.UNMATCHED })
    }

    @Test fun gapIsUnmatched() {
        val t = ledger(ibblIn(0, "100", "1000.00"), ibblAtm(10, "100", "1900.00")).txns
        val gap = t.single { it.kind == TxnKind.UNMATCHED }
        assertEquals(100000L, gap.amount); assertFalse(gap.outflow); assertTrue(gap.excluded); assertFalse(gap.countsInTotals)
    }

    @Test fun bigDropIsUnmatchedNotFee() {
        val t = ledger(ibblIn(0, "100", "5000.00"), ibblAtm(10, "100", "3900.00")).txns
        assertEquals(100000L, t.single { it.kind == TxnKind.UNMATCHED }.amount)
        assertTrue(t.single { it.kind == TxnKind.UNMATCHED }.outflow)
        assertTrue(t.none { it.kind == TxnKind.FEE })
    }

    @Test fun cityRoundingTolerated() {
        val t = ledger(cityIn(0, "50,000", "50,128"), cityOut(10, "25,332", "24,796"), eblPay(70, "25332.72", "101308.01")).txns
        assertTrue(t.none { it.kind == TxnKind.UNMATCHED || it.kind == TxnKind.FEE })
    }

    @Test fun statedFeeNotDoubleCounted() {
        val t = ledger(cityIn(0, "38,000", "58,471"), cityOut(10, "25,010", "33,461", fee = "10")).txns
        assertTrue(t.none { it.kind == TxnKind.UNMATCHED }); assertEquals(1, t.count { it.kind == TxnKind.FEE })
    }

    @Test fun summary() {
        val l = ledger(cityOut(0, "180", "16,795"), cityOut(10, "180", "16,615"), eblBuy(20, "900", "X", "107773.01"), eblBill(30, "25332.71", "8510.28", "10-DEC-26"))
        val city = l.accounts.single { it.id == "CITY:main" }
        assertEquals(1661500L, city.lastBalance); assertEquals(T0 + 10 * MIN, city.lastBalanceAt)
        val ebl = l.accounts.single { it.id == "EBL:0966" }
        assertEquals(10777301L, ebl.lastBalance); assertEquals(2533271L, ebl.totalDue); assertEquals(851028L, ebl.minDue); assertEquals("10-DEC-26", ebl.dueDate)
    }

    @Test fun sameBalanceBatchIsOneCheckpoint() {
        val t = ledger(scIn(0, "100.00", "117.79"), scDebit(10, "1.96", "102.79"), scDebit(10, "13.04", "102.79", sec = 2)).txns
        assertTrue(t.none { it.kind == TxnKind.FEE || it.kind == TxnKind.UNMATCHED })
    }

    @Test fun cityOneTakaRoundingTolerated() {
        val t = ledger(cityIn(0, "1,000", "1,100"), cityOut(10, "419", "680", ch = "E-COMM/POS")).txns
        assertTrue(t.none { it.kind == TxnKind.FEE || it.kind == TxnKind.UNMATCHED })
    }

    @Test fun failedAttemptsReversedBeforeTransferLinking() {
        val t = ledger(
            cityIn(0, "4,100", "6,159"),
            cityOtp(5, "4,100.00", "bKash"), cityOut(6, "4,100", "6,159"), cityIn(6, "4,100", "6,159").let { it.copy(date = it.date + 4000, key = it.key + "x") },
            cityOtp(8, "4,100.00", "bKash"), cityOut(9, "4,100", "2,059"),
        ).txns.filter { it.smsKey != null }
        assertEquals(2, t.count { it.reversed })
        assertEquals(1, t.count { it.kind == TxnKind.TRANSFER_OUT && !it.reversed })
        assertTrue(t.none { it.kind == TxnKind.UNMATCHED })
    }

    @Test fun oneSidedTransferInferredFromBalance() {
        val t = ledger(bkashPay(0, "107.00", "Grameenphone Ltd", "99.50"), cellfin(10, "140.00", "01731101392"), bkashPay(20, "50.00", "DTCA", "189.50")).txns
        val inferred = t.single { it.kind == TxnKind.TRANSFER_IN }
        assertEquals("BKASH:main", inferred.accountId); assertEquals(14000L, inferred.amount)
        assertEquals(t.single { it.kind == TxnKind.TRANSFER_OUT }.transferGroupId, inferred.transferGroupId)
        assertTrue(t.none { it.kind == TxnKind.UNMATCHED })
    }

    @Test fun inferredWhenSenderSmsArrivesLate() {
        // real: bKash balance SMS 19:04, CellFin SMS 19:05
        val t = ledger(bkashPay(0, "107.00", "Grameenphone Ltd", "99.50"), bkashPay(20, "50.00", "DTCA", "189.50"), cellfin(21, "140.00", "01731101392")).txns
        assertEquals(14000L, t.single { it.kind == TxnKind.TRANSFER_IN }.amount)
        assertTrue(t.none { it.kind == TxnKind.UNMATCHED })
    }

    @Test fun billPaidAfterStatementShowsNothingDue() {
        val l = ledger(eblBill(0, "25332.71", "8510.28", "10-DEC-26"), eblPay(60, "25332.72", "101308.01"))
        val ebl = l.accounts.single { it.id == "EBL:0966" }
        assertEquals(0L, ebl.totalDue); assertEquals(0L, ebl.minDue)
    }

    @Test fun partPaymentLowersDue() {
        val l = ledger(eblBill(0, "25332.71", "8510.28", "10-DEC-26"), eblPay(60, "10000.00", "90000.00"))
        val ebl = l.accounts.single { it.id == "EBL:0966" }
        assertEquals(1533271L, ebl.totalDue); assertEquals(0L, ebl.minDue)
    }

    @Test fun cardOwesUnpaidBillPlusNewSwipes() {
        val bill = eblBill(0, "25332.71", "8510.28", "10-DEC-26")
        val buy = eblBuy(30, "1,000.00", "SHOP", "100000.00")
        assertEquals(2633271L, ledger(bill, buy).accounts.single { it.id == "EBL:0966" }.owed)
        assertEquals(100000L, ledger(bill, buy, eblPay(60, "25332.71", "125332.71")).accounts.single { it.id == "EBL:0966" }.owed)
    }
}
