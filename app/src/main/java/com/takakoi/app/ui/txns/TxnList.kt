package com.takakoi.app.ui.txns

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.formatTaka
import com.takakoi.app.ui.TxnRow
import com.takakoi.app.ui.dayKey
import com.takakoi.app.ui.dayLabel
import com.takakoi.app.ui.screenPad
import com.takakoi.app.ui.tabular
import com.takakoi.app.ui.totals

/** Entries grouped by day, newest first; each day is one segmented group with its spend on the right. */
fun LazyListScope.dayGroupedTxns(
    txns: List<LedgerTxn>, categoryName: (String?) -> String?, accountName: ((String) -> String?)?, onOpen: (LedgerTxn) -> Unit,
) {
    txns.groupBy { dayKey(it.occurredAt) }.forEach { (day, rows) ->
        item(key = "day-$day") {
            val spent = totals(rows).expense
            Row(Modifier.fillMaxWidth().padding(start = screenPad + 4.dp, end = screenPad + 4.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(dayLabel(rows.first().occurredAt), style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                if (spent > 0) Text("−" + formatTaka(spent), style = MaterialTheme.typography.labelLarge.merge(tabular), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        itemsIndexed(rows, key = { _, t -> t.id }) { i, t -> TxnRow(t, categoryName(t.categoryId), accountName?.invoke(t.accountId), i, rows.size) { onOpen(t) } }
    }
}

val listPadding = PaddingValues(bottom = 32.dp)
