@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.takakoi.app.ui.home

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.DebugTools
import com.takakoi.app.TakaKoiApp
import com.takakoi.app.core.AccountKind
import com.takakoi.app.core.LedgerAccount
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnKind
import com.takakoi.app.core.formatTaka
import com.takakoi.app.ui.AccountRoute
import com.takakoi.app.ui.BigMoney
import com.takakoi.app.ui.CardRoute
import com.takakoi.app.ui.EditRoute
import com.takakoi.app.ui.InsightsRoute
import com.takakoi.app.ui.Lu
import com.takakoi.app.ui.SectionTitle
import com.takakoi.app.ui.SettingsRoute
import com.takakoi.app.ui.ShapeIcon
import com.takakoi.app.ui.TxnRow
import com.takakoi.app.ui.TxnsRoute
import com.takakoi.app.ui.accountIcon
import com.takakoi.app.ui.barPadding
import com.takakoi.app.ui.endMillis
import com.takakoi.app.ui.goTab
import com.takakoi.app.ui.isSecondSide
import com.takakoi.app.ui.isSpend
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.screenPad
import com.takakoi.app.ui.segColors
import com.takakoi.app.ui.segmentGap
import com.takakoi.app.ui.stamp
import com.takakoi.app.ui.startMillis
import com.takakoi.app.ui.tabular
import com.takakoi.app.ui.theme.AppTheme
import com.takakoi.app.ui.theme.accent
import com.takakoi.app.ui.totals
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val app = LocalContext.current.applicationContext as TakaKoiApp
    val scope = rememberCoroutineScope()
    val month = YearMonth.now()
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(null)
    // This month and last month together: a salary that lands on the 28th belongs to last month's column.
    val twoMonths by remember(month) { repo.txns(month.minusMonths(1).startMillis(), month.endMillis()) }.collectAsStateWithLifecycle(emptyList())
    val recentFrom = remember { System.currentTimeMillis() - 45L * 24 * 3600 * 1000 }
    val recent by remember { repo.txns(recentFrom, Long.MAX_VALUE) }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    val owner by repo.owner.collectAsStateWithLifecycle()
    val syncing by repo.syncing.collectAsStateWithLifecycle()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var menu by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Taka Koi") },
                actions = {
                    IconButton(onClick = { nav.navigate(SettingsRoute) }) { Icon(Lu.Settings, "Settings") }
                    if (DebugTools.enabled) {
                        IconButton(onClick = { menu = true }) { Icon(Lu.Sync, "Debug import") }
                        DropdownMenu(menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Import SMS dump (debug)") }, onClick = {
                                menu = false
                                scope.launch { Toast.makeText(app, DebugTools.importDump(app), Toast.LENGTH_LONG).show() }
                            })
                        }
                    }
                },
                scrollBehavior = scroll,
            )
        },
    ) { pad ->
        PullToRefreshBox(isRefreshing = syncing, onRefresh = { scope.launch { repo.sync() } }, modifier = Modifier.padding(top = pad.calculateTopPadding())) {
            val list = accounts
            when {
                list == null || (list.isEmpty() && syncing) -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
                list.isEmpty() -> EmptyState()
                else -> {
                    val all = list.map { it.a }
                    val cash = all.filter { it.kind != AccountKind.CREDIT_CARD }.sortedBy { it.bank.ordinal }
                    val cards = all.filter { it.kind == AccountKind.CREDIT_CARD }
                    val cardIds = cards.map { it.id }.toSet()
                    val catName = categories.associate { it.id to it.name }
                    val accName = all.associate { it.id to it.name }
                    val latest = recent.map { it.t }.filterNot { it.isSecondSide || (it.kind == TxnKind.UNMATCHED && it.excluded) }.take(5)
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = barPadding())) {
                        if (owner.walletNumbers.isEmpty() && owner.names.isEmpty()) item(key = "setup") { SetupPrompt { nav.navigate(SettingsRoute) } }
                        item(key = "worth") { NetWorth(cash, cards) { nav.goTab(CardRoute) } }
                        item(key = "months") { Months(month, twoMonths.map { it.t }, cardIds) { nav.goTab(InsightsRoute) } }
                        item(key = "acc-title") { SectionTitle("Banks & wallets") }
                        itemsIndexed(cash, key = { _, a -> a.id }) { i, a ->
                            AccountRow(a, i, cash.size, Modifier.animateItem()) { nav.navigate(AccountRoute(a.id)) }
                        }
                        if (latest.isNotEmpty()) item(key = "recent-title") {
                            SectionTitle("Recent") {
                                TextButton(onClick = { nav.goTab(TxnsRoute()) }) {
                                    Text("See all"); Spacer(Modifier.size(6.dp)); Icon(Lu.Forward, null, Modifier.size(18.dp))
                                }
                            }
                        }
                        itemsIndexed(latest, key = { _, r -> "r-" + r.id }) { i, r ->
                            Box(Modifier.animateItem()) { TxnRow(r, catName[r.categoryId], accName[r.accountId], i, latest.size) { nav.navigate(EditRoute(r.id)) } }
                        }
                    }
                }
            }
        }
    }
}

/** Shown until the owner says which accounts are theirs; without it, money moved to your own wallet looks like spending. */
@Composable
private fun SetupPrompt(onSetUp: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth().padding(horizontal = screenPad).padding(bottom = 12.dp), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = c.tertiaryContainer, contentColor = c.onTertiaryContainer)) {
        Column(Modifier.padding(20.dp)) {
            Text("Which accounts are yours?", style = MaterialTheme.typography.titleMediumEmphasized)
            Text("Add your wallet number and your name as banks write it. Money you move between your own accounts then isn't counted as spending.",
                style = MaterialTheme.typography.bodyMedium)
            FilledTonalButton(onClick = onSetUp, modifier = Modifier.align(Alignment.End).padding(top = 8.dp)) { Text("Set up") }
        }
    }
}

/** Net worth = money in banks and wallets. The card limit isn't yours; what you owe on it is shown under it. */
@Composable
private fun NetWorth(cash: List<LedgerAccount>, cards: List<LedgerAccount>, onCard: () -> Unit) {
    val worth = cash.sumOf { it.lastBalance ?: 0 }
    val owed = cards.sumOf { it.owed ?: 0 }
    val dueDate = cards.firstNotNullOfOrNull { a -> a.dueDate.takeIf { (a.totalDue ?: 0) > 0 } }
    val c = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth().padding(horizontal = screenPad), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer),
    ) {
        Box {
            // The one expressive shape on Home: decoration only, bleeding off the corner.
            Box(Modifier.size(180.dp).offset(x = 230.dp, y = (-50).dp).rotate(18f).background(c.primary.copy(alpha = 0.12f), MaterialShapes.Cookie12Sided.toShape()))
            Column(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = if (cards.isEmpty()) 24.dp else 16.dp)) {
                    Text("Net worth", style = MaterialTheme.typography.titleMediumEmphasized)
                    BigMoney(worth, MaterialTheme.typography.displayLargeEmphasized)
                }
                if (cards.isNotEmpty()) {
                    HorizontalDivider(color = c.onPrimaryContainer.copy(alpha = 0.12f))
                    Column(Modifier.fillMaxWidth().clickable(onClick = onCard).padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Before the first statement SMS nothing says what is owed; don't pretend it is zero.
                        if (cards.all { it.owed == null }) Line("Credit card to pay", "No bill yet")
                        else Line("Credit card to pay" + (dueDate?.let { " · due $it" } ?: ""), if (owed > 0) "−" + formatTaka(owed) else formatTaka(0))
                        if (owed > 0) Line("Left after paying it", formatTaka(worth - owed).replace("-", "−"), strong = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun Line(label: String, value: String, strong: Boolean = false) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(label, style = if (strong) MaterialTheme.typography.titleSmallEmphasized else MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    Text(value, style = (if (strong) MaterialTheme.typography.titleMediumEmphasized else MaterialTheme.typography.bodyLarge).merge(tabular))
}

/** This month so far next to last month, spending and income, so a salary paid at month end is still in view. */
@Composable
private fun Months(month: YearMonth, rows: List<LedgerTxn>, cardIds: Set<String>, onClick: () -> Unit) {
    val start = month.startMillis()
    val now = rows.filter { it.occurredAt >= start }
    val prev = rows.filter { it.occurredAt < start }
    val t = totals(now)
    val p = totals(prev)
    val onCard = now.filter { it.isSpend && it.accountId in cardIds }.sumOf { it.amount }
    val c = MaterialTheme.colorScheme
    fun name(m: YearMonth) = m.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(horizontal = screenPad).padding(top = 12.dp), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh)) {
        Column(Modifier.padding(20.dp)) {
            Text("${name(month)} so far", style = MaterialTheme.typography.titleSmallEmphasized, color = c.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row {
                Figure(Modifier.weight(1f), Lu.Out, "Spent", "−" + formatTaka(t.expense), AppTheme.money.expense,
                    onCard.takeIf { it > 0 }?.let { "${formatTaka(it)} on credit card" })
                Figure(Modifier.weight(1f), Lu.In, "Income", "+" + formatTaka(t.income), AppTheme.money.income, null)
            }
            HorizontalDivider(Modifier.padding(vertical = 14.dp), color = c.outlineVariant)
            Text(name(month.minusMonths(1)), style = MaterialTheme.typography.titleSmallEmphasized, color = c.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row {
                Text("Spent −${formatTaka(p.expense)}", style = MaterialTheme.typography.bodyLarge.merge(tabular), modifier = Modifier.weight(1f))
                Text("Income +${formatTaka(p.income)}", style = MaterialTheme.typography.bodyLarge.merge(tabular), modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Figure(modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String,
                   tint: androidx.compose.ui.graphics.Color, note: String?) = Column(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ShapeIcon(icon, tint.copy(alpha = 0.16f), tint, 28.dp, 16.dp)
        Spacer(Modifier.size(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(6.dp))
    Text(value, style = MaterialTheme.typography.headlineSmallEmphasized.merge(tabular), maxLines = 1)
    note?.let { Text(it, style = MaterialTheme.typography.bodySmall.merge(tabular), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
}

@Composable
private fun AccountRow(a: LedgerAccount, index: Int, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val accent = a.bank.accent()
    ListItem(
        onClick = onClick,
        modifier = modifier.padding(horizontal = screenPad).padding(bottom = if (index < count - 1) segmentGap else 0.dp),
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = segColors(),
        leadingContent = { ShapeIcon(accountIcon(a.kind), accent.copy(alpha = 0.18f), accent, 48.dp, 22.dp) },
        supportingContent = { a.lastBalanceAt?.let { Text("As of ${stamp(it)}", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
        trailingContent = { Text(a.lastBalance?.let(::formatTaka) ?: "—", style = MaterialTheme.typography.titleMediumEmphasized.merge(tabular)) },
    ) { Text(a.name, style = MaterialTheme.typography.titleMediumEmphasized) }
}

@Composable
private fun EmptyState() = Column(
    Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(Modifier.size(120.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.SoftBurst.toShape()))
    Spacer(Modifier.height(24.dp))
    Text("No bank SMS yet", style = MaterialTheme.typography.headlineSmallEmphasized)
    Text("New bank SMS show up here by themselves. Pull down to check now.", textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}
