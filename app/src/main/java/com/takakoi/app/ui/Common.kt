package com.takakoi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.takakoi.app.TakaKoiApp
import com.takakoi.app.core.AccountKind
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnKind
import com.takakoi.app.core.formatTaka
import com.takakoi.app.data.Repository
import com.takakoi.app.ui.theme.AppTheme
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun rememberRepo(): Repository = (LocalContext.current.applicationContext as TakaKoiApp).repo

data class Totals(val income: Long, val expense: Long) {
    val net get() = income - expense
}

/** Only real income and spending: transfers, reversals, unmatched gaps and owner-excluded rows don't count. */
val LedgerTxn.isIncome get() = kind == TxnKind.INCOME || (kind == TxnKind.UNMATCHED && !outflow)

/** Counts as spending: real expenses, fees, and gaps the owner chose to count. */
val LedgerTxn.isSpend get() = countsInTotals && !isIncome
val LedgerTxn.isTransfer get() = kind == TxnKind.TRANSFER_IN || kind == TxnKind.TRANSFER_OUT
/** All-accounts lists show a linked transfer once, by its sending side. */
val LedgerTxn.isSecondSide get() = kind == TxnKind.TRANSFER_IN && transferGroupId != null && transferGroupId != id

fun totals(txns: List<LedgerTxn>) = Totals(
    income = txns.filter { it.countsInTotals && it.isIncome }.sumOf { it.amount },
    expense = txns.filter { it.countsInTotals && !it.isIncome }.sumOf { it.amount },
)

private val zone: ZoneId get() = ZoneId.systemDefault()
fun YearMonth.startMillis() = atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
fun YearMonth.endMillis() = plusMonths(1).startMillis()
private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")
private val stampFmt = DateTimeFormatter.ofPattern("d MMM, h:mm a")
private val dayFmt = DateTimeFormatter.ofPattern("EEEE, d MMM")
private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
fun YearMonth.label(): String = format(monthFmt)
fun stamp(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(stampFmt)
fun dayLabel(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(dayFmt)
fun timeLabel(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(timeFmt)
fun dayKey(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

val tabular = TextStyle(fontFeatureSettings = "tnum")

/** Signed, coloured amount. Sign and icon carry the meaning, colour only supports it. */
@Composable
fun Amount(t: LedgerTxn, style: TextStyle = MaterialTheme.typography.titleMedium) {
    val money = AppTheme.money
    val color = when {
        t.reversed || t.kind == TxnKind.UNMATCHED || t.kind == TxnKind.FAKE -> MaterialTheme.colorScheme.onSurfaceVariant
        t.isTransfer -> money.transfer
        t.outflow -> money.expense
        else -> money.income
    }
    val sign = when { t.isTransfer -> "⇄ "; t.outflow -> "−"; else -> "+" }
    Text(
        sign + formatTaka(t.amount).removePrefix("-"),
        style = style.merge(tabular), color = color, fontWeight = FontWeight.SemiBold,
        textDecoration = if (t.reversed || t.kind == TxnKind.FAKE) TextDecoration.LineThrough else null,
    )
}

@Composable
fun Badge(text: String, color: Color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    Text(
        text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.background(color, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun TxnBadges(t: LedgerTxn) = Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    if (t.kind == TxnKind.FEE) Badge("Fee")
    if (t.estimated) Badge("Estimated")
    if (t.reversed) Badge("Refunded")
    if (t.kind == TxnKind.UNMATCHED) Badge("No SMS")
    if (t.kind == TxnKind.FAKE) Badge("Looks fake: bank balance doesn't match", MaterialTheme.colorScheme.errorContainer)
    if (t.excluded && t.kind != TxnKind.UNMATCHED && t.kind != TxnKind.FAKE) Badge("Not in totals")
    if (t.originalCurrency != null) Badge("${t.originalCurrency} ${formatTaka(t.originalAmount ?: 0).removePrefix("৳")}")
}

/** The edit to save from the Entry screen's fields. */
fun editFor(base: com.takakoi.app.core.TxnEdit, t: LedgerTxn, title: String, categoryId: String?, excluded: Boolean) =
    base.copy(
        title = title.trim().takeIf { it.isNotEmpty() && it != t.title } ?: base.title,
        categoryId = if (categoryId != t.categoryId) categoryId else base.categoryId,
        excluded = if (excluded != t.excluded) excluded else base.excluded,
    )
