package com.takakoi.app.ledger

import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnEdit
import com.takakoi.app.core.TxnKind
import com.takakoi.app.core.TxnKind.EXPENSE
import com.takakoi.app.core.TxnKind.INCOME
import com.takakoi.app.core.TxnKind.TRANSFER_IN
import com.takakoi.app.core.TxnKind.TRANSFER_OUT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransfersTest {
    private fun ledger(vararg raws: com.takakoi.app.core.RawSms, edits: Map<String, TxnEdit> = emptyMap()) = buildLedger(raws.toList(), edits).txns
    private fun List<LedgerTxn>.kinds() = map { it.kind }
    private fun assertPaired(a: LedgerTxn, b: LedgerTxn) {
        assertEquals(TRANSFER_OUT, a.kind); assertEquals(TRANSFER_IN, b.kind)
        assertNotNull(a.transferGroupId); assertEquals(a.transferGroupId, b.transferGroupId)
        assertFalse(a.countsInTotals); assertFalse(b.countsInTotals)
    }

    @Test fun cityToEblCardPayment() {
        val t = ledger(cityOut(0, "25,332", "24,795"), eblPay(60, "25332.72", "101308.01"))
        assertPaired(t[0], t[1])
        assertEquals(listOf(2533272L, 2533272L), t.map { it.amount })
        assertEquals(2, t.size)
    }

    @Test fun bkashCreditBeforeCityDebit() {
        val t = ledger(bkashIn(0, "980.00", "City Bank", "1,143.50"), cityOut(3, "980", "34,107"))
        assertPaired(t.single { it.accountId == "CITY:main" }, t.single { it.accountId == "BKASH:main" })
    }

    @Test fun stanchartNpsToCity() {
        val t = ledger(scNps(0, "Tanvir CityBank", "38,000.00"), cityIn(1, "38,000", "38,107"))
        assertPaired(t[0], t[1])
    }

    @Test fun transferGapBecomesFee() {
        val t = ledger(scNps(0, "Md Tanvirul Islam", "5,000.00"), ibblIn(2, "4990", "6463.37"))
        val out = t.single { it.kind == TRANSFER_OUT }
        val fee = t.single { it.kind == TxnKind.FEE }
        assertEquals(499000L, out.amount); assertEquals(1000L, fee.amount); assertEquals(out.id, fee.parentTxnId)
    }

    @Test fun cellfinOwnWalletOneSided() {
        val t = ledger(cellfin(0, "140.00", "01731101392")).single()
        assertEquals(TRANSFER_OUT, t.kind); assertFalse(t.countsInTotals)
    }

    @Test fun cityBkashOtpOneSided() {
        val t = ledger(cityOtp(0, "1,020.00", "bKash"), cityOut(1, "1,020", "35,087")).single()
        assertEquals(TRANSFER_OUT, t.kind)
    }

    @Test fun cellfinOtherWallet() {
        val t = ledger(cellfin(0, "260.00", "01700003986")).single()
        assertEquals(EXPENSE, t.kind); assertEquals("send", t.categoryId); assertTrue(t.countsInTotals)
    }

    @Test fun npsToOtherPersonIsSendMoney() {
        val t = ledger(scNps(0, "Jane Doe", "2,000.00")).single()
        assertEquals(EXPENSE, t.kind); assertEquals("send", t.categoryId)
    }

    @Test fun purchaseNeverLinks() {
        val t = ledger(eblBuy(0, "500", "SHOP", "100000.00"), bkashRecv(60, "500.00", "01700000000", "600.00"))
        assertEquals(listOf(EXPENSE, INCOME), t.kinds())
    }

    @Test fun beyond48hDoesNotLink() {
        val t = ledger(cityOut(0, "980", "34,107"), bkashIn(49 * 60, "980.00", "City Bank", "1,143.50"))
        assertEquals(listOf(EXPENSE, INCOME), t.kinds())
    }

    @Test fun unlinkSticks() {
        val out = cityOut(0, "25,332", "24,795")
        val t = ledger(out, eblPay(60, "25332.72", "101308.01"), edits = mapOf(out.key to TxnEdit(out.key, unlinked = true)))
        assertEquals(listOf(EXPENSE, TRANSFER_IN), t.kinds()) // the card side stays a one-sided bill payment, never income
        assertTrue(t[1].transferGroupId == t[1].id && t[0].transferGroupId == null)
    }

    @Test fun manualLink() {
        val a = cityOut(0, "5,000", "11,615", ch = "ATM")
        val b = ibblIn(30, "4000", "45679.19")
        val t = ledger(a, b, edits = mapOf(a.key to TxnEdit(a.key, linkWith = b.key)))
        assertPaired(t.single { it.kind == TRANSFER_OUT }, t.single { it.kind == TRANSFER_IN })
        assertEquals(100000L, t.single { it.kind == TxnKind.FEE }.amount)
    }

    @Test fun reversal() {
        val t = ledger(cityOut(0, "4,100", "6,159"), cityIn(0, "4,100", "10,259"))
        assertTrue(t.all { it.reversed }); assertTrue(t.none { it.countsInTotals })
    }

    @Test fun creditBeforeDebitIsNotReversal() {
        val t = ledger(cityIn(0, "4,100", "6,159"), cityOut(9, "4,100", "2,059", ch = "ATM"))
        assertTrue(t.none { it.reversed })
    }
}
