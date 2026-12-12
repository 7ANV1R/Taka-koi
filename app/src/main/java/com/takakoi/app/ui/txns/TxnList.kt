package com.takakoi.app.ui.txns

import com.takakoi.app.ui.MoneyText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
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
import com.takakoi.app.ui.screenPad
import com.takakoi.app.ui.tabular
import com.takakoi.app.ui.totals
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val thisYearFmt = DateTimeFormatter.ofPattern("EEE, d MMMM")
private val otherYearFmt = DateTimeFormatter.ofPattern("EEE, d MMMM yyyy")
private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")

/** "Today", "Yesterday", else the date with its month (and year when it isn't this year). */
fun dayTitle(day: LocalDate): String = when (day) {
    LocalDate.now() -> "Today"
    LocalDate.now().minusDays(1) -> "Yesterday"
    else -> day.format(if (day.year == LocalDate.now().year) thisYearFmt else otherYearFmt)
}

/**
 * Entries grouped by day, newest first. Each day's header stays pinned while you scroll its rows, so you
 * always see which date you are in. [monthHeaders] adds a line at each month's start with its money in and out.
 */
fun LazyListScope.dayGroupedTxns(
    txns: List<LedgerTxn>, categoryName: (String?) -> String?, accountName: ((String) -> String?)?,
    monthHeaders: Boolean = false, onOpen: (LedgerTxn) -> Unit,
) {
    val days = txns.groupBy { dayKey(it.occurredAt) }
    // Grouped once: filtering all rows per month made a 10-year history freeze the screen for half a second.
    val months = if (monthHeaders) days.entries.groupBy({ YearMonth.from(it.key) }, { it.value }) else emptyMap()
    var month: YearMonth? = null
    days.forEach { (day, rows) ->
        val ym = YearMonth.from(day)
        if (monthHeaders && ym != month) {
            month = ym
            val inMonth = months.getValue(ym).flatten()
            item(key = "month-$ym", contentType = "month") { MonthHeader(ym, inMonth) }
        }
        stickyHeader(key = "day-$day", contentType = "day") { DayHeader(day, totals(rows).expense) }
        itemsIndexed(rows, key = { _, t -> t.id }, contentType = { _, _ -> "txn" }) { i, t ->
            Column(Modifier.animateItem()) { TxnRow(t, categoryName(t.categoryId), accountName?.invoke(t.accountId), i, rows.size) { onOpen(t) } }
        }
    }
}

@androidx.compose.runtime.Composable
private fun DayHeader(day: LocalDate, spent: Long) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
            .padding(start = screenPad + 4.dp, end = screenPad + 4.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(dayTitle(day), style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        if (spent > 0) MoneyText(spent, MaterialTheme.typography.labelLarge, MaterialTheme.colorScheme.onSurfaceVariant, before = "Spent ")
    }
}

/** Month start in an account's history: all money that came in and went out, transfers included. */
@androidx.compose.runtime.Composable
private fun MonthHeader(ym: YearMonth, rows: List<LedgerTxn>) {
    val live = rows.filter { !it.reversed && !(it.kind == com.takakoi.app.core.TxnKind.UNMATCHED && it.excluded) }
    val inn = live.filter { !it.outflow }.sumOf { it.amount }
    val out = live.filter { it.outflow }.sumOf { it.amount }
    Column(Modifier.fillMaxWidth().padding(start = screenPad + 4.dp, end = screenPad + 4.dp, top = 28.dp, bottom = 2.dp)) {
        Text(ym.format(monthFmt), style = MaterialTheme.typography.titleLargeEmphasized)
        Text("Came in +${formatTaka(inn)}  ·  Went out −${formatTaka(out)}", style = MaterialTheme.typography.bodyMedium.merge(tabular),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
