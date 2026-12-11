package com.takakoi.app.ledger

import com.takakoi.app.core.TxnEdit
import com.takakoi.app.core.TxnKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerCoreTest {
    @Test fun sameSmsTwiceIsOne() {
        val a = cityOut(0, "4,100", "6,159", ch = "ATM")
        assertEquals(1, buildLedger(listOf(a, a), emptyMap()).txns.count { it.smsKey != null })
    }

    @Test fun identicalBodiesAreSeparateEvents() {
        // real City data: "Tk. 4,100 Deposit | Tk. 6,159 Balance" at 22:31, 22:37:07 and 22:37:10 were three real events
        val a = cityIn(0, "4,100", "6,159")
        val b = a.copy(date = a.date + 3000, key = a.key + "b")
        assertEquals(2, buildLedger(listOf(a, b), emptyMap()).txns.count { it.smsKey != null })
    }

    @Test fun sameMinuteDifferentBodyIsTwo() {
        val l = buildLedger(listOf(ibblIn(0, "10", "159.29"), ibblIn(0, "10000", "10159.29")), emptyMap())
        assertEquals(2, l.txns.count { it.smsKey != null })
    }

    @Test fun rebuildIsStable() {
        val raws = listOf(cityOtp(0, "180.00", "Grameenphone Prepaid"), cityOut(1, "180", "16,615"), eblBuy(5, "375.25", "Foodpanda Limi1234", "107397.76"), bkashPay(9, "279.00", "OnnorokomWeb", "16.50"))
        assertEquals(buildLedger(raws, emptyMap()), buildLedger(raws.shuffled(), emptyMap()))
    }

    @Test fun otpSetsCityTitle() {
        val l = buildLedger(listOf(cityOtp(0, "180.00", "Grameenphone Prepaid"), cityOut(1, "180", "16,615")), emptyMap())
        val t = l.txns.single()
        assertEquals("Grameenphone Prepaid", t.title)
        assertEquals(TxnKind.EXPENSE, t.kind)
        assertEquals("mobile", t.categoryId)
    }

    @Test fun npsbFeeSplit() {
        val l = buildLedger(listOf(cityOut(0, "25,010", "33,461", fee = "10")), emptyMap())
        val main = l.txns.single { it.parentTxnId == null }
        val fee = l.txns.single { it.kind == TxnKind.FEE }
        assertEquals(2500000L, main.amount)
        assertEquals(1000L, fee.amount)
        assertEquals(main.id, fee.parentTxnId)
        assertEquals("fee", fee.categoryId)
    }

    @Test fun editsWin() {
        val raw = eblBuy(0, "900", "TASTY TREAT DHAKA BD", "107773.01")
        val l = buildLedger(listOf(raw), mapOf(raw.key to TxnEdit(raw.key, title = "Rent", categoryId = "bills", excluded = true)))
        val t = l.txns.single()
        assertEquals("Rent", t.title); assertEquals("bills", t.categoryId); assertTrue(t.excluded); assertEquals(90000L, t.amount)
    }

    @Test fun dpsExcluded() {
        val l = buildLedger(listOf(sms("CITY BANK", 0, "Dear Customer,\nYour DPS account XXX1**004  for Installment Amount BDT 7,000.00 has been closed and fund has been credited to your desired Account.")), emptyMap())
        val t = l.txns.single()
        assertEquals(TxnKind.INCOME, t.kind); assertEquals("savings", t.categoryId); assertTrue(t.excluded); assertFalse(t.countsInTotals)
    }

    @Test fun accountsPerBankAndEblCard() {
        val l = buildLedger(listOf(cityOut(0, "180", "16,615", ch = "ATM"), eblBuy(1, "900", "X", "107773.01"), bkashPay(2, "279.00", "Y", "16.50")), emptyMap())
        assertEquals(setOf("CITY:main", "EBL:0966", "BKASH:main"), l.accounts.map { it.id }.toSet())
        assertEquals("4001", l.accounts.single { it.id == "CITY:main" }.mask)
    }

    @Test fun categoriesFromKeywords() {
        val l = buildLedger(listOf(
            eblBuy(0, "375.25", "Foodpanda Limi1234", "107397.76"),
            ibblBuy(1, "639.00", "BDT", "GOOGLE *YouTube", "1992.09"),
            cityOut(2, "5,000", "11,615", ch = "ATM"),
            bkashRecv(3, "1,165.42", "GOLD KINEN TECHNOLOGIES LTD-DM4025", "1,223.52"),
            bkashRecv(4, "50.00", "01700000000", "1,273.52"),
        ), emptyMap())
        assertEquals(listOf("food", "subscriptions", "cash", "salary", "received"), l.txns.sortedBy { it.occurredAt }.map { it.categoryId })
    }
}
