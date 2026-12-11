package com.takakoi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Commute
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LocalAtm
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.CallReceived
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
import androidx.compose.ui.graphics.vector.ImageVector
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
private val LedgerTxn.isIncome get() = kind == TxnKind.INCOME || (kind == TxnKind.UNMATCHED && !outflow)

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

fun categoryIcon(id: String?): ImageVector = when (id) {
    "food" -> Icons.Rounded.Restaurant
    "groceries" -> Icons.Rounded.LocalGroceryStore
    "transport" -> Icons.Rounded.Commute
    "mobile" -> Icons.Rounded.Smartphone
    "bills" -> Icons.Rounded.Bolt
    "shopping" -> Icons.Rounded.ShoppingBag
    "health" -> Icons.Rounded.MedicalServices
    "subscriptions" -> Icons.Rounded.Subscriptions
    "cash" -> Icons.Rounded.LocalAtm
    "loan" -> Icons.Rounded.Payments
    "fee" -> Icons.Rounded.Percent
    "send" -> Icons.Rounded.Send
    "salary" -> Icons.Rounded.Work
    "received" -> Icons.Rounded.CallReceived
    "refund" -> Icons.Rounded.Redeem
    "savings" -> Icons.Rounded.Savings
    "other", "other_income" -> Icons.AutoMirrored.Rounded.ReceiptLong
    null -> Icons.Rounded.HelpOutline
    else -> Icons.AutoMirrored.Rounded.Label
}

fun accountIcon(kind: AccountKind): ImageVector = when (kind) {
    AccountKind.BANK -> Icons.Rounded.AccountBalance
    AccountKind.CREDIT_CARD -> Icons.Rounded.CreditCard
    AccountKind.WALLET -> Icons.Rounded.AccountBalanceWallet
}

private val LedgerTxn.isTransfer get() = kind == TxnKind.TRANSFER_IN || kind == TxnKind.TRANSFER_OUT

/** Signed, coloured amount. Sign and icon carry the meaning, colour only supports it. */
@Composable
fun Amount(t: LedgerTxn, style: TextStyle = MaterialTheme.typography.titleMedium) {
    val money = AppTheme.money
    val color = when {
        t.reversed || t.kind == TxnKind.UNMATCHED -> MaterialTheme.colorScheme.onSurfaceVariant
        t.isTransfer -> money.transfer
        t.outflow -> money.expense
        else -> money.income
    }
    val sign = when { t.isTransfer -> "⇄ "; t.outflow -> "−"; else -> "+" }
    Text(
        sign + formatTaka(t.amount).removePrefix("-"),
        style = style.merge(tabular), color = color, fontWeight = FontWeight.SemiBold,
        textDecoration = if (t.reversed) TextDecoration.LineThrough else null,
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
    if (t.reversed) Badge("Reversed")
    if (t.kind == TxnKind.UNMATCHED) Badge("Unmatched")
    if (t.excluded && t.kind != TxnKind.UNMATCHED) Badge("Not counted")
    if (t.originalCurrency != null) Badge("${t.originalCurrency} ${formatTaka(t.originalAmount ?: 0).removePrefix("৳")}")
}

@Composable
fun TxnRow(t: LedgerTxn, categoryName: String?, accountName: String?, onClick: () -> Unit) {
    val transfer = t.isTransfer
    ListItem(
        modifier = Modifier.semantics { contentDescription = "${t.title}, ${formatTaka(t.amount)}" },
        onClick = onClick,
        leadingContent = {
            Box(
                Modifier.size(44.dp).background(
                    if (transfer) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer, CircleShape,
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (transfer) Icons.AutoMirrored.Rounded.CompareArrows else categoryIcon(t.categoryId), null,
                    tint = if (transfer) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        },
        content = { Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            val parts = listOfNotNull(if (transfer) "Transfer" else categoryName, accountName, timeLabel(t.occurredAt))
            androidx.compose.foundation.layout.Column {
                Text(parts.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (t.kind == TxnKind.FEE || t.estimated || t.reversed || t.excluded || t.originalCurrency != null) {
                    androidx.compose.foundation.layout.Spacer(Modifier.size(4.dp)); TxnBadges(t)
                }
            }
        },
        trailingContent = { Amount(t) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
fun MonthSwitcher(month: YearMonth, onChange: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange(month.minusMonths(1)) }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Previous month") }
        Text(month.label(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        IconButton(onClick = { onChange(month.plusMonths(1)) }, enabled = month < YearMonth.now()) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Next month")
        }
    }
}

/** The edit to save from the Entry screen's fields. */
fun editFor(base: com.takakoi.app.core.TxnEdit, t: LedgerTxn, title: String, categoryId: String?, excluded: Boolean) =
    base.copy(
        title = title.trim().takeIf { it.isNotEmpty() && it != t.title } ?: base.title,
        categoryId = if (categoryId != t.categoryId) categoryId else base.categoryId,
        excluded = if (excluded != t.excluded) excluded else base.excluded,
    )
