@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.takakoi.app.ui.insights

import com.takakoi.app.ui.Seat
import com.takakoi.app.ui.BarButton
import com.takakoi.app.ui.BarGroup
import com.takakoi.app.ui.Lu
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.core.AccountKind
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.formatTaka
import com.takakoi.app.ui.barPadding
import com.takakoi.app.ui.BigMoney
import com.takakoi.app.ui.CategoryIcon
import com.takakoi.app.ui.MonthSwitcher
import com.takakoi.app.ui.SectionTitle
import com.takakoi.app.ui.SettingsRoute
import com.takakoi.app.ui.TxnsRoute
import com.takakoi.app.ui.categoryColor
import com.takakoi.app.ui.dayKey
import com.takakoi.app.ui.endMillis
import com.takakoi.app.ui.isSpend
import com.takakoi.app.ui.label
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.screenPad
import com.takakoi.app.ui.segmentGap
import com.takakoi.app.ui.startMillis
import com.takakoi.app.ui.tabular
import com.takakoi.app.ui.totals
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MONTHS = 6
/** Categories that get their own colour slot in the split bar; the rest fold into "Other". */
private val slotted = setOf("cash", "loan", "send", "food", "shopping", "mobile", "bills", "groceries")

@Composable
fun InsightsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    val first = month.minusMonths(MONTHS - 1L)
    // Tagged with its month: on a switch the last window stays up (no flicker) but never counts as "no spending".
    val loaded by remember(month) { repo.txns(first.startMillis(), month.endMillis()).map { month to it } }.collectAsStateWithLifecycle(null)
    val txns = loaded?.second.orEmpty()
    val syncing by repo.syncing.collectAsStateWithLifecycle()
    val loading = loaded?.first != month || (txns.isEmpty() && syncing)
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    val catName = categories.associate { it.id to it.name }
    val cardIds = accounts.filter { it.a.kind == AccountKind.CREDIT_CARD }.map { it.a.id }.toSet()
    val byMonth = txns.map { it.t }.groupBy { YearMonth.from(dayKey(it.occurredAt)) }
    val rows = byMonth[month].orEmpty()
    val spent = totals(rows).expense
    // This month so far vs the same days of last month, so a part month isn't compared with a whole one.
    val days = if (month == YearMonth.now()) LocalDate.now().dayOfMonth else 31
    val prevSpent = totals(byMonth[month.minusMonths(1)].orEmpty().filter { dayKey(it.occurredAt).dayOfMonth <= days }).expense
    val spend = rows.filter { it.isSpend }
    val perCat = spend.groupBy { it.categoryId }.mapValues { (_, v) -> v.sumOf { it.amount } }.entries.sortedByDescending { it.value }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Insights") },
                actions = { BarGroup { BarButton(Lu.Settings, "Settings", Seat.ALONE) { nav.navigate(SettingsRoute) } } },
                scrollBehavior = scroll,
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()), contentPadding = PaddingValues(bottom = barPadding())) {
            item(key = "month") { MonthSwitcher(month, { month = it }) }
            if (loaded == null) item(key = "loading") { Loading() } else {
                item(key = "hero") { Hero(month, spent, prevSpent) }
                item(key = "trend") {
                    SectionTitle("Spending, last $MONTHS months")
                    ChartCard {
                        MonthBars((0 until MONTHS).map { first.plusMonths(it.toLong()) }.map { it to totals(byMonth[it].orEmpty()).expense }, month) { month = it }
                    }
                }
                if (spend.isNotEmpty()) {
                    item(key = "split-title") { SectionTitle("Where it went") }
                    item(key = "split") { ChartCard { SplitBar(perCat.map { it.key to it.value }, catName) } }
                    itemsIndexed(perCat, key = { _, e -> "c-" + e.key }) { i, e ->
                        CategoryMeter(e.key, catName[e.key] ?: "Uncategorised", e.value, spent, perCat.first().value, i, perCat.size) {
                            nav.navigate(TxnsRoute(categoryId = e.key, month = month.toString()))
                        }
                    }
                    item(key = "source") {
                        SectionTitle("Paid from")
                        val onCard = spend.filter { it.accountId in cardIds }.sumOf { it.amount }
                        ChartCard { SourceSplit(spent - onCard, onCard) }
                    }
                    item(key = "daily") {
                        SectionTitle("Spending per day")
                        ChartCard { DailyBars(month, spend) }
                    }
                } else if (loading) item(key = "loading") { Loading() } else item(key = "none") {
                    Text("No spending in ${month.label()}.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Loading() = Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }

@Composable
private fun Hero(month: YearMonth, spent: Long, prev: Long) {
    val c = MaterialTheme.colorScheme
    val days = if (month == YearMonth.now()) LocalDate.now().dayOfMonth else month.lengthOfMonth()
    Card(Modifier.fillMaxWidth().padding(horizontal = screenPad).padding(top = 12.dp), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = c.tertiaryContainer, contentColor = c.onTertiaryContainer)) {
        Column(Modifier.padding(24.dp)) {
            Text("Spent in ${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())}", style = MaterialTheme.typography.titleMediumEmphasized)
            BigMoney(spent, MaterialTheme.typography.displayMediumEmphasized)
            Text("About ${formatTaka(spent / days)} a day", style = MaterialTheme.typography.bodyMedium)
            if (prev > 0) {
                Spacer(Modifier.height(12.dp))
                val pct = ((spent - prev) * 100.0 / prev).roundToInt()
                val prev = month.minusMonths(1)
                val prevName = if (month == YearMonth.now()) "1–${minOf(days, prev.lengthOfMonth())} ${prev.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}"
                    else prev.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
                Row(Modifier.background(c.surface.copy(alpha = 0.55f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (pct > 0) Lu.Up else Lu.Down, null, Modifier.size(18.dp), tint = c.onSurface)
                    Spacer(Modifier.width(6.dp))
                    Text(if (pct == 0) "Same as $prevName" else "${abs(pct)}% ${if (pct > 0) "more" else "less"} than $prevName",
                        style = MaterialTheme.typography.labelLargeEmphasized, color = c.onSurface)
                }
            }
        }
    }
}

@Composable
private fun ChartCard(content: @Composable () -> Unit) = Card(
    Modifier.fillMaxWidth().padding(horizontal = screenPad), shape = MaterialTheme.shapes.extraLarge,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
) { Column(Modifier.padding(20.dp)) { content() } }

/** One hue for one series; the chosen month is the full step, the others a lighter step. Tap a bar to open that month. */
@Composable
private fun MonthBars(data: List<Pair<YearMonth, Long>>, selected: YearMonth, onPick: (YearMonth) -> Unit) {
    val max = (data.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    val bar = MaterialTheme.colorScheme.primary
    val grow = remember(data) { androidx.compose.animation.core.Animatable(0f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    androidx.compose.runtime.LaunchedEffect(data) { grow.animateTo(1f, spec) }
    val sel = data.firstOrNull { it.first == selected }
    Text(sel?.let { "${it.first.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}: ${formatTaka(it.second)}" } ?: "",
        style = MaterialTheme.typography.labelLargeEmphasized.merge(tabular))
    Spacer(Modifier.height(12.dp))
    Canvas(
        Modifier.fillMaxWidth().height(140.dp)
            .semantics { contentDescription = "Spending per month: " + data.joinToString { "${it.first.month}: ${formatTaka(it.second)}" } }
            .pointerInput(data) { detectTapGestures { p -> onPick(data[(p.x / size.width * data.size).toInt().coerceIn(0, data.lastIndex)].first) } },
    ) {
        val slot = size.width / data.size
        val w = slot * 0.56f
        data.forEachIndexed { i, (m, v) ->
            val h = if (v == 0L) 4.dp.toPx() else (v.toFloat() / max) * size.height * grow.value
            drawRoundRect(
                if (m == selected) bar else bar.copy(alpha = 0.32f), Offset(i * slot + (slot - w) / 2, size.height - h), Size(w, h),
                CornerRadius(12.dp.toPx()),
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        data.forEach { (m, _) ->
            Text(m.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()), Modifier.weight(1f), textAlign = TextAlign.Center,
                style = if (m == selected) MaterialTheme.typography.labelMediumEmphasized else MaterialTheme.typography.labelMedium,
                color = if (m == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Part-to-whole as one segmented bar: fixed colour per category, 2dp surface gaps, everything else folded into Other. */
@Composable
private fun SplitBar(parts: List<Pair<String?, Long>>, names: Map<String, String>) {
    val total = parts.sumOf { it.second }.coerceAtLeast(1)
    val shown = parts.filter { it.first in slotted }.take(6)
    val other = total - shown.sumOf { it.second }
    val segs = shown.map { (id, v) -> Triple(names[id] ?: "?", v, categoryColor(id)) } + if (other > 0) listOf(Triple("Other", other, categoryColor(null))) else emptyList()
    Row(Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(10.dp))
        .semantics { contentDescription = "Spending split: " + segs.joinToString { "${it.first} ${it.second * 100 / total}%" } },
        horizontalArrangement = Arrangement.spacedBy(segmentGap)) {
        segs.forEach { (_, v, color) -> Box(Modifier.weight(v.toFloat().coerceAtLeast(total / 200f)).fillMaxHeight().background(color)) }
    }
    Spacer(Modifier.height(14.dp))
    // Legend: identity never by colour alone; text stays in text ink.
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        segs.forEach { (name, v, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(color, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text("$name ${pct(v, total)}", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun CategoryMeter(id: String?, name: String, amount: Long, total: Long, max: Long, index: Int, count: Int, onClick: () -> Unit) {
    val color = categoryColor(id)
    ListItem(
        onClick = onClick,
        modifier = Modifier.padding(horizontal = screenPad).padding(top = if (index == 0) 12.dp else 0.dp, bottom = if (index < count - 1) segmentGap else 0.dp),
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = com.takakoi.app.ui.segColors(),
        leadingContent = { CategoryIcon(id) },
        supportingContent = {
            Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)) {
                val f by androidx.compose.animation.core.animateFloatAsState(amount.toFloat() / max, MaterialTheme.motionScheme.slowSpatialSpec(), label = "meter")
                Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(color, CircleShape))
            }
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(formatTaka(amount), style = MaterialTheme.typography.titleSmallEmphasized.merge(tabular))
                Text(pct(amount, total), style = MaterialTheme.typography.labelMedium.merge(tabular), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    ) { Text(name, style = MaterialTheme.typography.titleMediumEmphasized) }
}

/** Two parts of one whole: paid from banks and wallets vs swiped on a credit card. */
@Composable
private fun SourceSplit(bank: Long, card: Long) {
    val total = (bank + card).coerceAtLeast(1)
    // Theme colours, not category slots: "bank vs card" must not read as "Cash vs Loan".
    val bankColor = MaterialTheme.colorScheme.primary
    val cardColor = MaterialTheme.colorScheme.tertiary
    Row(Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(10.dp)), horizontalArrangement = Arrangement.spacedBy(segmentGap)) {
        if (bank > 0) Box(Modifier.weight(bank.toFloat()).fillMaxHeight().background(bankColor))
        if (card > 0) Box(Modifier.weight(card.toFloat()).fillMaxHeight().background(cardColor))
    }
    Spacer(Modifier.height(14.dp))
    Row {
        Legend(Modifier.weight(1f), bankColor, "Banks & wallets", bank, total)
        Legend(Modifier.weight(1f), cardColor, "Credit card", card, total)
    }
}

@Composable
private fun Legend(modifier: Modifier, color: Color, label: String, value: Long, total: Long) = Column(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape)); Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(formatTaka(value), style = MaterialTheme.typography.titleMediumEmphasized.merge(tabular))
    Text(pct(value, total), style = MaterialTheme.typography.labelMedium.merge(tabular), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Spend per day of the month, one hue; the biggest day is named. */
@Composable
private fun DailyBars(month: YearMonth, spend: List<LedgerTxn>) {
    val perDay = LongArray(month.lengthOfMonth())
    spend.forEach { perDay[dayKey(it.occurredAt).dayOfMonth - 1] += it.amount }
    val max = (perDay.maxOrNull() ?: 0).coerceAtLeast(1)
    val top = perDay.indices.maxByOrNull { perDay[it] } ?: 0
    val bar = MaterialTheme.colorScheme.tertiary
    val grow = remember(month, perDay.sum()) { androidx.compose.animation.core.Animatable(0f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    androidx.compose.runtime.LaunchedEffect(month, perDay.sum()) { grow.animateTo(1f, spec) }
    Text("Most on ${month.atDay(top + 1).dayOfMonth} ${month.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} · ${formatTaka(perDay[top])}",
        style = MaterialTheme.typography.labelLargeEmphasized.merge(tabular))
    Spacer(Modifier.height(12.dp))
    Canvas(Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = "Daily spending, biggest on day ${top + 1}" }) {
        val slot = size.width / perDay.size
        val w = (slot - 2.dp.toPx()).coerceAtLeast(1f)
        perDay.forEachIndexed { i, v ->
            val h = if (v == 0L) 2.dp.toPx() else (v.toFloat() / max) * size.height * grow.value
            drawRoundRect(if (i == top) bar else bar.copy(alpha = 0.45f), Offset(i * slot, size.height - h), Size(w, h), CornerRadius(4.dp.toPx()))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text("1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text("${perDay.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun pct(part: Long, whole: Long): String {
    val p = part * 100 / whole.coerceAtLeast(1)
    return if (p == 0L && part > 0) "<1%" else "$p%"
}
