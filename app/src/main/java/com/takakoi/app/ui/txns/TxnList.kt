package com.takakoi.app.ui.txns

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.ui.TxnRow
import com.takakoi.app.ui.dayKey
import com.takakoi.app.ui.dayLabel

/** Entries grouped by day, newest first. */
fun LazyListScope.dayGroupedTxns(
    txns: List<LedgerTxn>, categoryName: (String?) -> String?, accountName: ((String) -> String?)?, onOpen: (LedgerTxn) -> Unit,
) {
    txns.groupBy { dayKey(it.occurredAt) }.forEach { (day, rows) ->
        item(key = "day-$day") {
            Text(dayLabel(rows.first().occurredAt), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
        }
        items(rows, key = { it.id }) { t -> TxnRow(t, categoryName(t.categoryId), accountName?.invoke(t.accountId)) { onOpen(t) } }
    }
}

val listPadding = PaddingValues(bottom = 24.dp)
