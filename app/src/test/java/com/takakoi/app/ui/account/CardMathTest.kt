package com.takakoi.app.ui.account

import com.takakoi.app.ledger.MIN
import com.takakoi.app.ledger.T0
import com.takakoi.app.ledger.eblBill
import com.takakoi.app.ledger.eblBuy
import com.takakoi.app.ledger.eblPay
import com.takakoi.app.ledger.testLedger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CardMathTest {
    private val raws = listOf(
        eblBuy(0, "500.00", "SHOP A", "99500.00"),
        eblBill(10, "500.00", "100.00", "10-DEC-26"),
        eblBuy(20, "200.00", "SHOP B", "99300.00"),
        eblPay(30, "500.00", "99800.00"),
        eblBill(40, "200.00", "50.00", "10-JAN-27"),
        eblBuy(50, "300.00", "SHOP C", "99500.00"),
        eblPay(60, "50.00", "99550.00"),
    )

    @Test fun oneRowPerBillPlusNotBilledYet() {
        val l = testLedger(raws)
        val a = l.accounts.single()
        val rows = cardCycles(l.txns, a.statements)
        // newest first: not billed yet, then the January bill, then the December one
        assertNull(rows[0].bill); assertEquals(30000L, rows[0].spent); assertEquals(0L, rows[0].paid)
        assertEquals(20000L, rows[1].bill!!.totalDue); assertEquals(20000L, rows[1].spent); assertEquals(5000L, rows[1].paid)
        // the oldest bill: what it covers starts before the SMS history, so it isn't shown
        assertEquals(50000L, rows[2].bill!!.totalDue); assertNull(rows[2].spent); assertEquals(50000L, rows[2].paid)
        assertEquals(3, rows.size)
    }

    @Test fun rowsAddUpToWhatYouOwe() {
        val l = testLedger(raws)
        val a = l.accounts.single()
        val rows = cardCycles(l.txns, a.statements)
        assertEquals(a.owed, rows[1].bill!!.totalDue + rows[0].spent!! - rows[1].paid)
    }

    @Test fun noBillsMeansCalendarMonths() {
        val l = testLedger(listOf(eblBuy(0, "500.00", "SHOP A", "99500.00"), eblBuy(60 * 24 * 40, "200.00", "SHOP B", "99300.00")))
        val rows = cardCycles(l.txns, emptyList())
        assertEquals(listOf(20000L, 50000L), rows.map { it.spent })
        assertEquals(listOf(null, null), rows.map { it.bill })
        assertEquals(true, rows[0].from > T0 + MIN)
    }

    @Test fun dueDateReads() {
        assertEquals(LocalDate.of(2026, 12, 10), dueDay("10-DEC-26"))
        assertEquals(LocalDate.of(2027, 1, 5), dueDay("05-Jan-27"))
        assertNull(dueDay("soon"))
    }
}
