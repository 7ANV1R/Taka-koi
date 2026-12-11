package com.takakoi.app.ui.home

import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import com.takakoi.app.ui.Totals
import com.takakoi.app.ui.accountIcon
import com.takakoi.app.ui.endMillis
import com.takakoi.app.ui.label
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.stamp
import com.takakoi.app.ui.startMillis
import com.takakoi.app.ui.tabular
import com.takakoi.app.ui.theme.AppTheme
import com.takakoi.app.ui.theme.accent
import com.takakoi.app.ui.totals
import kotlinx.coroutines.launch
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val app = LocalContext.current.applicationContext as TakaKoiApp
    val scope = rememberCoroutineScope()
    val month = remember { YearMonth.now() }
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(null)
    val monthTxns by remember(month) { repo.txns(month.startMillis(), month.endMillis()) }.collectAsStateWithLifecycle(emptyList())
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
                    if (DebugTools.enabled) {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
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
                else -> LazyColumn(
                    Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "summary") { MonthSummary(totals(monthTxns.map { it.t })) }
                    item(key = "accounts-header") {
                        val cash = list.filter { it.a.kind != AccountKind.CREDIT_CARD }.sumOf { it.a.lastBalance ?: 0 }
                        Row(Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.Bottom) {
                            Text("Accounts", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            Text("Banks & wallets ${formatTaka(cash)}", style = MaterialTheme.typography.labelLarge.merge(tabular),
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(list.sortedBy { it.a.bank.ordinal }, key = { it.a.id }) { AccountCard(it.a) { nav.navigate(AccountRoute(it.a.id)) } }
                }
            }
        }
    }
}

@Composable
private fun MonthSummary(t: Totals) {
    val money = AppTheme.money
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(24.dp)) {
            Text("Net this month", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                (if (t.net >= 0) "+" else "−") + formatTaka(t.net).removePrefix("-"),
                style = MaterialTheme.typography.displaySmall.merge(tabular), fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Flow(Modifier.weight(1f), "Income", "+" + formatTaka(t.income), Icons.Rounded.SouthWest, money.income)
                Flow(Modifier.weight(1f), "Spent", "−" + formatTaka(t.expense), Icons.Rounded.NorthEast, money.expense)
            }
        }
    }
}

@Composable
private fun Flow(modifier: Modifier, label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color) {
    Row(modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).background(tint.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint) }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium.merge(tabular), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AccountCard(a: LedgerAccount, onClick: () -> Unit) {
    Card(onClick = onClick, shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(a.bank.accent()))
            Column(Modifier.padding(16.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).background(a.bank.accent().copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(accountIcon(a.kind), null, tint = a.bank.accent())
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.name, style = MaterialTheme.typography.titleMedium)
                        a.mask?.let { Text("•• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(if (a.kind == AccountKind.CREDIT_CARD) "Available limit" else "Balance",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(a.lastBalance?.let(::formatTaka) ?: "—", style = MaterialTheme.typography.headlineSmall.merge(tabular), fontWeight = FontWeight.SemiBold)
                a.lastBalanceAt?.let { Text("as of ${stamp(it)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (a.totalDue == 0L) {
                    Spacer(Modifier.height(10.dp))
                    Text("Bill paid · next statement soon", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 10.dp, vertical = 6.dp))
                } else if (a.totalDue != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Due ${formatTaka(a.totalDue)} · Min ${formatTaka(a.minDue ?: 0)} · Pay by ${a.dueDate}",
                        style = MaterialTheme.typography.labelLarge.merge(tabular), color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState() = Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Text("No bank SMS yet", style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
    Text("New SMS from your banks will show up here on their own. Pull down to check again.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
