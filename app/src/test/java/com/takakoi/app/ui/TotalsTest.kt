package com.takakoi.app.ui

import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnKind
import org.junit.Assert.assertEquals
import org.junit.Test

class TotalsTest {
    private fun t(kind: TxnKind, amount: Long, excluded: Boolean = false, reversed: Boolean = false) = LedgerTxn(
        "x$amount", "a", null, kind, amount, null, null, false, null, 0, "", null, null, null, null, excluded, reversed, null,
    )

    @Test fun countsOnlyIncomeExpenseFee() {
        val r = totals(listOf(
            t(TxnKind.INCOME, 1000), t(TxnKind.EXPENSE, 300), t(TxnKind.FEE, 20),
            t(TxnKind.TRANSFER_OUT, 5000), t(TxnKind.TRANSFER_IN, 5000), t(TxnKind.UNMATCHED, 77, excluded = true),
            t(TxnKind.EXPENSE, 400, reversed = true), t(TxnKind.EXPENSE, 50, excluded = true),
        ))
        assertEquals(Totals(income = 1000, expense = 320), r)
        assertEquals(680L, r.net)
    }
}
