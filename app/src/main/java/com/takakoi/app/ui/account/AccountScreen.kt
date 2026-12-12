@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.takakoi.app.ui.account

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.core.AccountKind
import com.takakoi.app.core.LedgerAccount
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.ui.CategoryIcon
import com.takakoi.app.ui.ConnectedChoice
import com.takakoi.app.ui.EditRoute
import com.takakoi.app.ui.FitText
import com.takakoi.app.ui.Lu
import com.takakoi.app.ui.MoneyText
import com.takakoi.app.ui.SectionTitle
import com.takakoi.app.ui.ShapeIcon
import com.takakoi.app.ui.accountIcon
import com.takakoi.app.ui.barPadding
import com.takakoi.app.ui.categoryColor
import com.takakoi.app.ui.dayKey
import com.takakoi.app.ui.isSpend
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.screenPad
import com.takakoi.app.ui.segColors
import com.takakoi.app.ui.segmentGap
import com.takakoi.app.ui.theme.AppTheme
import com.takakoi.app.ui.theme.accent
import com.takakoi.app.ui.txns.dayGroupedTxns
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private const val ALL = "all"

/** The amount's collapsed size as a share of its full size (≈ 44sp → 26sp). */
private const val SMALL = 0.6f

/**
 * One account's money and history. [id] null = the Card tab: a card's bill, limit, bills by month and where you use it,
 * then every entry. With 2+ cards a switch on top picks one card or all of them.
 * The top card shrinks with the scroll itself, one pixel per pixel, and grows back the same way.
 */
@Composable
fun AccountScreen(id: String?, nav: NavHostController) {
    val repo = rememberRepo()
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(null)
    val all = accounts.orEmpty().map { it.a }
    val cards = all.filter { it.kind == AccountKind.CREDIT_CARD }.sortedWith(compareBy({ it.bank.ordinal }, { it.mask }))
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val sel = id ?: picked?.takeIf { p -> p == ALL && cards.size > 1 || cards.any { it.id == p } } ?: if (cards.size > 1) ALL else cards.firstOrNull()?.id
    val a = all.firstOrNull { it.id == sel }
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    // key: a fresh null (loading) per account, so switching cards never shows the last card's list.
    val txns = key(a?.id) { if (a == null) null else remember { repo.txns(0, Long.MAX_VALUE, a.id) }.collectAsStateWithLifecycle(null).value }
    val catName = categories.associate { it.id to it.name }

    // Kept when you open an entry and come back; fresh when you switch cards.
    val bar = key(sel) { rememberTopAppBarState() }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(bar)
    val list = key(sel) { rememberLazyListState() }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (sel == ALL) "Cards" else a?.bank?.label ?: "", style = MaterialTheme.typography.titleLargeEmphasized)
                        a?.mask?.let { Text("•• $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                },
                navigationIcon = { if (id != null) IconButton(onClick = { nav.popBackStack() }) { Icon(Lu.Back, "Back") } },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding())) {
            if (id == null && cards.size > 1) ConnectedChoice(
                listOf(ALL to "All") + cards.map { it.id to (it.mask?.let { m -> "•• $m" } ?: it.name) },
                sel ?: ALL, { picked = it }, Modifier.padding(bottom = 4.dp),
            )
            when {
                sel == ALL -> {
                    val known = cards.filter { it.owed != null }
                    Hero(bar, "You owe on all cards", known.takeIf { it.isNotEmpty() }?.sumOf { it.owed!! }, MaterialTheme.colorScheme.primary) {
                        Limit(known.sumOf { it.owed!! }.takeIf { known.isNotEmpty() }, known.sumOf { it.lastBalance ?: 0 }, MaterialTheme.colorScheme.primary)
                    }
                }
                a == null -> return@Column
                a.kind == AccountKind.CREDIT_CARD -> Hero(bar, "You owe", a.owed, a.bank.accent()) { Limit(a.owed, a.lastBalance, a.bank.accent()) }
                else -> Hero(bar, "Balance", a.lastBalance ?: 0, a.bank.accent())
            }
            LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = barPadding() + pad.calculateBottomPadding())) {
                if (sel == ALL) {
                    item(key = "cards-title") { SectionTitle("Your cards") }
                    itemsIndexed(cards, key = { _, c -> "card-" + c.id }) { i, c -> CardRow(c, i, cards.size) { picked = c.id } }
                    return@LazyColumn
                }
                if (a == null) return@LazyColumn
                val rows = txns?.map { it.t }
                if (a.kind == AccountKind.CREDIT_CARD) {
                    item(key = "bill") { BillCard(a) }
                    if (rows != null) cardSections(a, rows, catName)
                    if (!rows.isNullOrEmpty()) item(key = "history-title") { SectionTitle("All activity") }
                }
                when {
                    rows == null -> item(key = "loading") { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() } }
                    rows.isEmpty() -> item(key = "empty") {
                        Text("No transactions yet.", Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> dayGroupedTxns(rows, { catName[it] }, null, monthHeaders = true) { nav.navigate(EditRoute(it.id)) }
                }
            }
        }
    }
}

/** Lays out at full size, takes [scale] of its height, and draws scaled from the top-left corner: the text never moves sideways. */
private fun Modifier.shrink(scale: () -> Float, onHeight: (Int) -> Unit) = layout { m, c ->
    val pl = m.measure(c)
    onHeight(pl.height)
    val s = scale()
    layout(pl.width, (pl.height * s).roundToInt()) { pl.placeWithLayer(0, 0) { scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0f, 0f) } }
}

/** Folds shut as [p] goes 0 → 1, fading out on the way. */
private fun Modifier.fold(p: () -> Float, onHeight: (Int) -> Unit) = clipToBounds().layout { m, c ->
    val pl = m.measure(c)
    onHeight(pl.height)
    val open = 1f - p()
    layout(pl.width, (pl.height * open).roundToInt()) { pl.placeWithLayer(0, 0) { alpha = ((open - 0.3f) / 0.7f).coerceIn(0f, 1f) } }
}

/** Padding that goes from 20dp to 12dp with [p]. */
private fun Modifier.gap(p: () -> Float) = layout { m, _ ->
    val h = lerp(20.dp, 12.dp, p()).roundToPx()
    val pl = m.measure(Constraints.fixed(0, h))
    layout(0, h) { pl.place(0, 0) }
}

/**
 * The pinned top card. Everything in it follows one number, how far the scroll has collapsed it: the amount scales
 * from its top-left corner, the details fold and fade, the padding tightens. The scroll range equals exactly the
 * height it loses, so the list under it moves with the finger.
 */
@Composable
private fun Hero(bar: TopAppBarState, label: String, amount: Long?, accent: Color, details: (@Composable () -> Unit)? = null) {
    var amountH by remember { mutableIntStateOf(0) }
    var detailsH by remember { mutableIntStateOf(0) }
    val padLoss = with(LocalDensity.current) { 16.dp.toPx() } // 20dp → 12dp, top and bottom
    LaunchedEffect(amountH, detailsH) {
        if (amountH == 0) return@LaunchedEffect // not measured yet: a restored, collapsed bar keeps its place
        bar.heightOffsetLimit = -(amountH * (1 - SMALL) + detailsH + padLoss)
        bar.heightOffset = bar.heightOffset // re-clamp into the new range
    }
    val p = { bar.collapsedFraction.coerceIn(0f, 1f) }
    val style = MaterialTheme.typography.displayMediumEmphasized
    Card(
        Modifier.fillMaxWidth().padding(horizontal = screenPad, vertical = 8.dp),
        shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.14f)),
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.gap(p))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.shrink({ 1f - (1f - SMALL) * p() }) { amountH = it }) {
                if (amount == null) Text("—", style = style) else MoneyText(amount, style, before = if (amount < 0) "−" else "")
            }
            if (details != null) Box(Modifier.fold(p) { detailsH = it }) { details() }
            Spacer(Modifier.gap(p))
        }
    }
}

/**
 * A thick bar of the limit: used vs available, both numbers labelled. No limit figure: the SMS never state it, and
 * owed + available misses interest and fees the bank hasn't texted about, so it would look made up.
 */
@Composable
private fun Limit(used: Long?, available: Long?, accent: Color) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 16.dp)) {
        if (used == null || available == null || used + available <= 0) {
            if (available != null) Labelled("Available", available, Modifier)
            if (used == null) Text("What you owe shows after your first bill SMS.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            return@Column
        }
        val f by animateFloatAsState(used.toFloat() / (used + available), MaterialTheme.motionScheme.slowSpatialSpec(), label = "used")
        Box(Modifier.padding(bottom = 8.dp).fillMaxWidth().height(12.dp).clip(CircleShape).background(c.surface.copy(alpha = 0.7f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(f.coerceIn(0f, 1f)).background(accent, CircleShape))
        }
        Row {
            Labelled("Used", used, Modifier.weight(1f).padding(end = 8.dp))
            Labelled("Available", available, Modifier.weight(1f), end = true)
        }
    }
}

@Composable
private fun Labelled(label: String, amount: Long, modifier: Modifier, end: Boolean = false) =
    Column(modifier, horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
        MoneyText(amount, MaterialTheme.typography.titleMediumEmphasized)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

private val dayMonth = DateTimeFormatter.ofPattern("d MMM")
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy")
private fun niceDay(d: LocalDate) = d.format(if (d.year == LocalDate.now().year) dayMonth else dayMonthYear)
private fun dueLabel(raw: String) = dueDay(raw)?.let(::niceDay) ?: raw

/** The latest bill: amount, minimum, due date, and whether it's paid. */
@Composable
private fun BillCard(a: LedgerAccount) {
    val c = MaterialTheme.colorScheme
    val last = a.statements.lastOrNull()
    Card(
        Modifier.fillMaxWidth().padding(horizontal = screenPad, vertical = 8.dp), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Latest bill", style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.weight(1f))
                if (last != null) BillStatus(a.totalDue ?: 0, last.dueDate)
            }
            if (last == null) {
                Text("No bill SMS yet.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                return@Column
            }
            Row(Modifier.padding(top = 12.dp)) {
                Labelled("Bill", last.totalDue, Modifier.weight(1f).padding(end = 8.dp))
                Labelled("Minimum", last.minDue, Modifier.weight(1f).padding(end = 8.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    FitText(dueLabel(last.dueDate), MaterialTheme.typography.titleMediumEmphasized)
                    Text("Due by", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                }
            }
            val left = a.totalDue ?: 0
            if (left in 1 until last.totalDue) {
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = c.outlineVariant)
                Row {
                    Labelled("Paid so far", last.totalDue - left, Modifier.weight(1f).padding(end = 8.dp))
                    Labelled("Left to pay", left, Modifier.weight(1f), end = true)
                }
            }
        }
    }
}

@Composable
private fun BillStatus(left: Long, dueRaw: String) {
    val c = MaterialTheme.colorScheme
    val days = dueDay(dueRaw)?.let { ChronoUnit.DAYS.between(LocalDate.now(), it) }
    val (text, urgent) = when {
        left <= 0 -> "Paid" to false
        days == null -> "Not paid" to true
        days < 0 -> "Overdue" to true
        days == 0L -> "Due today" to true
        days == 1L -> "Due tomorrow" to true
        else -> "Due in $days days" to false
    }
    val (bg, fg) = when {
        left <= 0 -> AppTheme.money.income.copy(alpha = 0.16f) to AppTheme.money.income
        urgent -> c.errorContainer to c.onErrorContainer
        else -> c.secondaryContainer to c.onSecondaryContainer
    }
    Row(Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (left <= 0) Lu.Check else Lu.Clock, null, Modifier.size(14.dp), tint = fg)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
    }
}

/** Bills by month, then where the card gets used. */
private fun LazyListScope.cardSections(a: LedgerAccount, rows: List<LedgerTxn>, catName: Map<String, String>) {
    val cycles = cardCycles(rows, a.statements).take(12)
    if (cycles.isNotEmpty()) {
        item(key = "cycles-title") { SectionTitle(if (a.statements.isEmpty()) "By month" else "Bills") }
        item(key = "cycles") { CycleTable(cycles, billed = a.statements.isNotEmpty()) }
    }
    val since = System.currentTimeMillis() - 90L * 24 * 3600 * 1000
    val spend = rows.filter { it.isSpend && it.occurredAt >= since }
    if (spend.isNotEmpty()) {
        item(key = "where-title") {
            SectionTitle("Where you use it") {
                Text("Last 3 months", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(key = "where") { Where(spend, catName) }
    }
}

private fun cellAmount(v: Long) = (v + 50) / 100 * 100 // whole taka: easier to scan in a table

/** One row per bill (or month): what you spent, the bill, what you paid. Money cells shrink instead of cutting off. */
@Composable
private fun CycleTable(cycles: List<CardCycle>, billed: Boolean) {
    val c = MaterialTheme.colorScheme
    val head = MaterialTheme.typography.labelMedium
    val cell = MaterialTheme.typography.bodyMedium
    val monthFmt = DateTimeFormatter.ofPattern("MMM yyyy")
    Card(
        Modifier.fillMaxWidth().padding(horizontal = screenPad), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            @Composable
            fun Line(first: @Composable (Modifier) -> Unit, spent: @Composable () -> Unit, bill: @Composable () -> Unit, paid: @Composable () -> Unit) =
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    first(Modifier.weight(1.2f).padding(end = 6.dp))
                    for (cellContent in listOf(spent, bill, paid)) Box(Modifier.weight(1f).padding(start = 6.dp), contentAlignment = Alignment.CenterEnd) { cellContent() }
                }
            @Composable
            fun Money(v: Long?, color: Color) =
                if (v == null) Text("—", style = cell, color = c.onSurfaceVariant) else MoneyText(cellAmount(v), cell, color)
            @Composable
            fun Head(h: String) = Text(h, style = head, color = c.onSurfaceVariant, maxLines = 1)

            Line({ Spacer(it) }, { Head("Spent") }, { Head("Bill") }, { Head("Paid") })
            cycles.forEach { r ->
                HorizontalDivider(color = c.outlineVariant)
                val label = when {
                    r.bill != null -> "Due ${dueLabel(r.bill.dueDate)}"
                    billed -> "Not billed yet"
                    else -> dayKey(r.to).format(monthFmt)
                }
                val fullyPaid = r.bill != null && r.paid >= r.bill.totalDue
                Line(
                    { Text(label, style = MaterialTheme.typography.labelLarge, modifier = it) },
                    { Money(r.spent, Color.Unspecified) },
                    { Money(r.bill?.totalDue, Color.Unspecified) },
                    { Money(r.paid.takeIf { r.bill != null || !billed }, if (fullyPaid) AppTheme.money.income else Color.Unspecified) },
                )
            }
            if (billed) Text(
                "Spent: new spending the bill covers. Paid: what you paid after the bill came.",
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Top categories as one bar with a legend, then the places you pay most. */
@Composable
private fun Where(spend: List<LedgerTxn>, catName: Map<String, String>) {
    val c = MaterialTheme.colorScheme
    val total = spend.sumOf { it.amount }.coerceAtLeast(1)
    val byCat = spend.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amount } }.entries.sortedByDescending { it.value }
    // Top four, the rest folded into Other (merged with the real Other category if it's already there).
    val top = (byCat.take(4).map { it.key to it.value } + ("other" to byCat.drop(4).sumOf { it.value }))
        .groupBy({ it.first }, { it.second }).map { (k, v) -> k to v.sum() }.filter { it.second > 0 }
    val places = spend.groupBy { (it.merchant ?: it.title).trim().lowercase() }.values
        .map { l -> l to l.sumOf { it.amount } }.sortedByDescending { it.second }.take(5)
    Card(
        Modifier.fillMaxWidth().padding(horizontal = screenPad), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                top.forEach { (id, v) -> Box(Modifier.weight(v.toFloat() / total).fillMaxHeight().background(categoryColor(id))) }
            }
            Spacer(Modifier.height(8.dp))
            top.forEach { (id, v) ->
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(categoryColor(id), CircleShape))
                    Text(id?.let { catName[it] } ?: "Other", style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                    Text("${v * 100 / total}%", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.padding(end = 10.dp))
                    MoneyText(cellAmount(v), MaterialTheme.typography.titleSmall)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = c.outlineVariant)
            Text("Most used places", style = MaterialTheme.typography.titleSmallEmphasized, color = c.onSurfaceVariant)
            places.forEach { (l, v) ->
                val t = l.first()
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CategoryIcon(l.groupingBy { it.categoryId }.eachCount().maxByOrNull { it.value }?.key, 32.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (l.size == 1) "Once" else "${l.size} times", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    MoneyText(cellAmount(v), MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

/** One card in the all-cards list: what you owe on it and where its bill stands. Tap to open it. */
@Composable
private fun CardRow(a: LedgerAccount, index: Int, count: Int, onClick: () -> Unit) {
    val accent = a.bank.accent()
    val last = a.statements.lastOrNull()
    val note = when {
        last == null -> null
        (a.totalDue ?: 0) <= 0 -> "Bill paid"
        else -> "Bill due ${dueLabel(last.dueDate)}"
    }
    ListItem(
        onClick = onClick,
        modifier = Modifier.padding(horizontal = screenPad).padding(bottom = if (index < count - 1) segmentGap else 0.dp),
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = segColors(),
        leadingContent = { ShapeIcon(accountIcon(a.kind), accent.copy(alpha = 0.18f), accent, 44.dp, 22.dp) },
        supportingContent = { Text(listOfNotNull(a.mask?.let { "•• $it" }, note).joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = {
            a.owed?.let { MoneyText(it, MaterialTheme.typography.titleMediumEmphasized) } ?: Text("—", style = MaterialTheme.typography.titleMediumEmphasized)
        },
    ) { Text(a.bank.label, style = MaterialTheme.typography.titleMediumEmphasized) }
}
