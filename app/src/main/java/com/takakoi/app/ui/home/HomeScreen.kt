@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.takakoi.app.ui.home

import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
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
import com.takakoi.app.core.formatTaka
import com.takakoi.app.ui.AccountRoute
import com.takakoi.app.ui.AppNavBar
import com.takakoi.app.ui.BigMoney
import com.takakoi.app.ui.EditRoute
import com.takakoi.app.ui.InsightsRoute
import com.takakoi.app.ui.SectionTitle
import com.takakoi.app.ui.SettingsRoute
import com.takakoi.app.ui.ShapeIcon
import com.takakoi.app.ui.TxnRow
import com.takakoi.app.ui.TxnsRoute
import com.takakoi.app.ui.accountIcon
import com.takakoi.app.ui.endMillis
import com.takakoi.app.ui.isSecondSide
import com.takakoi.app.ui.isSpend
import com.takakoi.app.ui.label
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.screenPad
import com.takakoi.app.ui.segmentGap
import com.takakoi.app.ui.stamp
import com.takakoi.app.ui.startMillis
import com.takakoi.app.ui.tabular
import com.takakoi.app.ui.theme.AppTheme
import com.takakoi.app.ui.theme.accent
import com.takakoi.app.ui.totals
import kotlinx.coroutines.launch
import java.time.YearMonth

@Composable
fun HomeScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val app = LocalContext.current.applicationContext as TakaKoiApp
    val scope = rememberCoroutineScope()
    val month = YearMonth.now()
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(null)
    val monthTxns by remember(month) { repo.txns(month.startMillis(), month.endMillis()) }.collectAsStateWithLifecycle(emptyList())
    val recentFrom = remember { System.currentTimeMillis() - 45L * 24 * 3600 * 1000 }
    val recent by remember { repo.txns(recentFrom, Long.MAX_VALUE) }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    val syncing by repo.syncing.collectAsStateWithLifecycle()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var menu by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Taka Koi") },
                subtitle = { Text(month.label()) },
                actions = {
                    IconButton(onClick = { nav.navigate(SettingsRoute) }) { Icon(Icons.Rounded.Settings, "Settings") }
                    if (DebugTools.enabled) {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.Sync, "Debug import") }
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
        bottomBar = { AppNavBar(nav) },
    ) { pad ->
        PullToRefreshBox(isRefreshing = syncing, onRefresh = { scope.launch { repo.sync() } }, modifier = Modifier.padding(pad)) {
            val list = accounts
            when {
                list == null || (list.isEmpty() && syncing) -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
                list.isEmpty() -> EmptyState()
                else -> {
                    val cash = list.map { it.a }.filter { it.kind != AccountKind.CREDIT_CARD }.sortedBy { it.bank.ordinal }
                    val cards = list.map { it.a }.filter { it.kind == AccountKind.CREDIT_CARD }
                    val kindOf = list.associate { it.a.id to it.a.kind }
                    val rows = monthTxns.map { it.t }
                    val t = totals(rows)
                    val onCard = rows.filter { it.isSpend && kindOf[it.accountId] == AccountKind.CREDIT_CARD }.sumOf { it.amount }
                    val catName = categories.associate { it.id to it.name }
                    val accName = list.associate { it.a.id to it.a.name }
                    val latest = recent.map { it.t }.filterNot { it.isSecondSide || (it.kind == com.takakoi.app.core.TxnKind.UNMATCHED && it.excluded) }.take(5)
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                        item(key = "worth") { NetWorth(cash, cards) }
                        item(key = "month") {
                            Row(Modifier.padding(horizontal = screenPad).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                MonthTile(Modifier.weight(1f), "Spent", "−" + formatTaka(t.expense), Icons.Rounded.NorthEast, AppTheme.money.expense,
                                    if (onCard > 0) "${formatTaka(onCard)} on card" else "All from bank") { nav.navigate(InsightsRoute) }
                                MonthTile(Modifier.weight(1f), "Income", "+" + formatTaka(t.income), Icons.Rounded.SouthWest, AppTheme.money.income,
                                    "This month") { nav.navigate(InsightsRoute) }
                            }
                        }
                        item(key = "acc-title") { SectionTitle("Banks & wallets") }
                        itemsIndexed(cash, key = { _, a -> a.id }) { i, a -> AccountRow(a, i, cash.size) { nav.navigate(AccountRoute(a.id)) } }
                        if (cards.isNotEmpty()) item(key = "card-title") { SectionTitle("Credit card") }
                        itemsIndexed(cards, key = { _, a -> a.id }) { _, a -> CardPanel(a, rows.filter { it.accountId == a.id && it.isSpend }.sumOf { it.amount }) { nav.navigate(AccountRoute(a.id)) } }
                        if (latest.isNotEmpty()) item(key = "recent-title") {
                            SectionTitle("Recent") {
                                TextButton(onClick = { nav.navigate(TxnsRoute()) }) {
                                    Text("See all"); Spacer(Modifier.size(4.dp)); Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(18.dp))
                                }
                            }
                        }
                        itemsIndexed(latest, key = { _, r -> "r-" + r.id }) { i, r ->
                            TxnRow(r, catName[r.categoryId], accName[r.accountId], i, latest.size) { nav.navigate(EditRoute(r.id)) }
                        }
                    }
                }
            }
        }
    }
}

/** What's yours: banks and wallets only. The card limit is not your money; what you owe on it is shown beside it. */
@Composable
private fun NetWorth(cash: List<LedgerAccount>, cards: List<LedgerAccount>) {
    val worth = cash.sumOf { it.lastBalance ?: 0 }
    val owed = cards.sumOf { it.owed ?: 0 }
    val c = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth().padding(horizontal = screenPad), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer),
    ) {
        Box {
            // Decorative expressive shape, bleeding off the corner.
            Box(Modifier.size(180.dp).offset(x = 230.dp, y = (-50).dp).rotate(18f).background(c.primary.copy(alpha = 0.14f), MaterialShapes.Cookie12Sided.toShape()))
            Column(Modifier.fillMaxWidth().padding(24.dp)) {
                Text("Net worth", style = MaterialTheme.typography.titleMediumEmphasized)
                BigMoney(worth, MaterialTheme.typography.displayLargeEmphasized)
                if (owed > 0) {
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Card owes ${formatTaka(owed)}", c.primary, c.onPrimary)
                        Pill("After bill ${formatTaka(worth - owed).replace("-", "−")}", c.surface.copy(alpha = 0.6f), c.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun Pill(text: String, container: Color, content: Color) = Surface(shape = CircleShape, color = container, contentColor = content) {
    Text(text, style = MaterialTheme.typography.labelLargeEmphasized.merge(tabular), modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
}

@Composable
private fun MonthTile(
    modifier: Modifier, label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, note: String, onClick: () -> Unit,
) {
    Card(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(18.dp)) {
            ShapeIcon(icon, if (label == "Spent") MaterialShapes.Cookie4Sided else MaterialShapes.Clover4Leaf, tint.copy(alpha = 0.18f), tint, 40.dp, 20.dp)
            Spacer(Modifier.height(12.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmallEmphasized.merge(tabular), maxLines = 1)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun AccountRow(a: LedgerAccount, index: Int, count: Int, onClick: () -> Unit) {
    val accent = a.bank.accent()
    ListItem(
        onClick = onClick,
        modifier = Modifier.padding(horizontal = screenPad).padding(bottom = if (index < count - 1) segmentGap else 0.dp),
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = com.takakoi.app.ui.segColors(),
        leadingContent = { ShapeIcon(accountIcon(a.kind), MaterialShapes.Cookie9Sided, accent.copy(alpha = 0.18f), accent, 48.dp, 24.dp) },
        supportingContent = { Text(listOfNotNull(a.mask?.let { "•• $it" }, a.lastBalanceAt?.let(::stamp)).joinToString(" · "), maxLines = 1) },
        trailingContent = { Text(a.lastBalance?.let(::formatTaka) ?: "—", style = MaterialTheme.typography.titleMediumEmphasized.merge(tabular)) },
    ) { Text(a.name, style = MaterialTheme.typography.titleMediumEmphasized) }
}

/** The card on its own: what you owe, this month's swipes, the bill. Swipes already count as spending; paying the bill is a transfer. */
@Composable
private fun CardPanel(a: LedgerAccount, spentThisMonth: Long, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val owed = a.owed ?: 0
    val limit = owed + (a.lastBalance ?: 0)
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(horizontal = screenPad), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh)) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShapeIcon(accountIcon(a.kind), MaterialShapes.Cookie9Sided, a.bank.accent().copy(alpha = 0.18f), a.bank.accent(), 48.dp, 24.dp)
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(a.name, style = MaterialTheme.typography.titleMediumEmphasized)
                    a.mask?.let { Text("•• $it", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("You owe", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    Text(formatTaka(owed), style = MaterialTheme.typography.headlineSmallEmphasized.merge(tabular))
                }
            }
            if (limit > 0) {
                Spacer(Modifier.height(16.dp))
                LinearWavyProgressIndicator(progress = { owed.toFloat() / limit }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Text("Available ${formatTaka(a.lastBalance ?: 0)}", style = MaterialTheme.typography.labelMedium.merge(tabular), color = c.onSurfaceVariant)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Fact(Modifier.weight(1f), "Swiped this month", formatTaka(spentThisMonth))
                val due = a.totalDue
                when {
                    due == null -> Fact(Modifier.weight(1f), "Statement", "None yet")
                    due == 0L -> Fact(Modifier.weight(1f), "Last bill", "Paid", Icons.Rounded.CheckCircle, AppTheme.money.income)
                    else -> Fact(Modifier.weight(1f), "Due by ${a.dueDate}", formatTaka(due), Icons.Rounded.Schedule, c.error)
                }
            }
        }
    }
}

@Composable
private fun Fact(modifier: Modifier, label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, tint: Color = Color.Unspecified) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon?.let { Icon(it, null, tint = tint, modifier = Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)) }
                Text(value, style = MaterialTheme.typography.titleMediumEmphasized.merge(tabular), maxLines = 1)
            }
        }
    }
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
