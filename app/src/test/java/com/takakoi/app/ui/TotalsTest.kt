package com.takakoi.app.ui

import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnKind
import org.junit.Assert.assertEquals
import org.junit.Test

class TotalsTest {
    private fun t(kind: TxnKind, amount: Long, excluded: Boolean = false, reversed: Boolean = false, outflow: Boolean = false) = LedgerTxn(
        "x$amount", "a", null, kind, amount, null, null, false, null, 0, "", null, null, null, null, excluded, reversed, null, outflow,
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

    // 6. An Unmatched row the owner chose to count goes in by its direction.
    @Test fun includedUnmatchedCountsByDirection() {
        val r = totals(listOf(t(TxnKind.UNMATCHED, 900, outflow = true), t(TxnKind.UNMATCHED, 40, outflow = false), t(TxnKind.UNMATCHED, 7, excluded = true, outflow = true)))
        assertEquals(Totals(income = 40, expense = 900), r)
    }

    // 10. Save writes only what the owner changed.
    @Test fun editKeepsOnlyChangedFields() {
        val row = t(TxnKind.EXPENSE, 100).copy(title = "Online Transfer", categoryId = "send")
        assertEquals(com.takakoi.app.core.TxnEdit("x100", categoryId = "food"),
            editFor(com.takakoi.app.core.TxnEdit("x100"), row, title = "Online Transfer ", categoryId = "food", excluded = false))
        assertEquals(com.takakoi.app.core.TxnEdit("x100", title = "Rent", excluded = true),
            editFor(com.takakoi.app.core.TxnEdit("x100", title = "Rent"), row.copy(title = "Rent"), title = "Rent", categoryId = "send", excluded = true))
    }
}
