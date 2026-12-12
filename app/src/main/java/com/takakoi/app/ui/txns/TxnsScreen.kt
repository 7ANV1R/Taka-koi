@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.takakoi.app.ui.txns

import com.takakoi.app.ui.accountIcon
import androidx.compose.material3.Button
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.rememberModalBottomSheetState
import com.takakoi.app.ui.MoneyText
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.background
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import com.takakoi.app.ui.Seat
import com.takakoi.app.ui.ExpandingSearch
import com.takakoi.app.ui.BarButton
import com.takakoi.app.ui.BarGroup
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.BackHandler
import com.takakoi.app.ui.Lu
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnKind
import com.takakoi.app.core.formatTaka
import com.takakoi.app.ui.barPadding
import com.takakoi.app.ui.CategoryIcon
import com.takakoi.app.ui.ConnectedChoice
import com.takakoi.app.ui.EditRoute
import com.takakoi.app.ui.MonthSwitcher
import com.takakoi.app.ui.endMillis
import com.takakoi.app.ui.isIncome
import com.takakoi.app.ui.isSecondSide
import com.takakoi.app.ui.isSpend
import com.takakoi.app.ui.isTransfer
import com.takakoi.app.ui.label
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.screenPad
import com.takakoi.app.ui.startMillis
import com.takakoi.app.ui.tabular
import com.takakoi.app.ui.theme.AppTheme
import com.takakoi.app.ui.totals
import java.time.YearMonth

private enum class Show { ALL, SPENT, INCOME, TRANSFERS }

private fun LedgerTxn.shows(s: Show) = when (s) {
    Show.ALL -> true
    Show.SPENT -> kind != TxnKind.FAKE && outflow && !isTransfer && (kind != TxnKind.UNMATCHED || isSpend)
    Show.INCOME -> kind != TxnKind.FAKE && !outflow && !isTransfer && (kind != TxnKind.UNMATCHED || (countsInTotals && isIncome))
    Show.TRANSFERS -> isTransfer
}

@Composable
fun TxnsScreen(nav: NavHostController, startCategory: String? = null, startMonth: String? = null) {
    val repo = rememberRepo()
    var month by rememberSaveable { mutableStateOf(startMonth?.let(YearMonth::parse) ?: YearMonth.now()) }
    var accountId by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryId by rememberSaveable { mutableStateOf(startCategory) }
    var show by rememberSaveable { mutableStateOf(Show.ALL) }
    var filters by remember { mutableStateOf(false) }
    // null = search closed. An open search looks through every month, not just the one picked.
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    val q = query?.trim().orEmpty()
    BackHandler(query != null) { query = null }
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    val searching = q.isNotEmpty()
    // key(): a new month or filter starts at null (loading), never the last list under the new label.
    val txns = key(month, accountId, categoryId, searching) {
        remember {
            if (searching) repo.txns(0, Long.MAX_VALUE, accountId, categoryId) else repo.txns(month.startMillis(), month.endMillis(), accountId, categoryId)
        }.collectAsStateWithLifecycle(null).value
    }
    val syncing by repo.syncing.collectAsStateWithLifecycle()
    val tooBig by repo.tooBig.collectAsStateWithLifecycle()
    val catName = categories.associate { it.id to it.name }
    val accName = accounts.associate { it.a.id to it.a.name }
    fun LedgerTxn.matches() = !searching || listOfNotNull(title, merchant, catName[categoryId], accName[accountId]).any { it.contains(q, ignoreCase = true) }
    val rows = remember(txns, q, show, accountId, catName, accName) {
        txns.orEmpty().map { it.t }.filter { (accountId != null || !it.isSecondSide) && it.shows(show) && it.matches() }
    }
    // Nothing yet because the first read of the inbox is still running is not "no transactions".
    val loading = txns == null || (rows.isEmpty() && syncing && !searching)
    val t = totals(rows)
    val list = rememberLazyListState()
    val scrolled by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
    val active = listOfNotNull(accountId?.let { accName[it] }, categoryId?.let { catName[it] }).size

    // Our own top bar: a pinned row of actions where the search can take all the room it is given. The big title is
    // the list's first item, so nothing in the bar has to squeeze around it.
    Scaffold(
        topBar = {
            val bg by animateColorAsState(if (scrolled) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface, label = "bar")
            Row(
                Modifier.fillMaxWidth().background(bg).statusBarsPadding().height(64.dp).padding(start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(query != null, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                    IconButton(onClick = { query = null }) { Icon(Lu.Back, "Close search") }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    androidx.compose.animation.AnimatedVisibility(scrolled && query == null, Modifier.align(Alignment.CenterStart), enter = fadeIn(), exit = fadeOut()) {
                        Text("Activity", style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(start = 12.dp))
                    }
                    BarGroup {
                        ExpandingSearch(query != null, query.orEmpty(), { query = it }, { query = "" }, "Search transactions")
                        BarButton(Lu.Filter, "Filter", Seat.LAST, badge = active) { filters = true }
                    }
                }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()), state = list, contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = barPadding())) {
            item(key = "title") {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)) {
                    Text("Activity", style = MaterialTheme.typography.displaySmall)
                    Text(if (loading) "Loading…" else if (rows.size == 1) "1 transaction" else "${rows.size} transactions", style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (tooBig) item(key = "too-big") {
                Text("Your phone ran out of memory reading all your SMS. The newest ones may be missing.", Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.error)
            }
            if (!searching) item(key = "month") { MonthSwitcher(month, { month = it }) }
            item(key = "show") {
                Spacer(Modifier.height(12.dp))
                ConnectedChoice(listOf(Show.ALL to "All", Show.SPENT to "Spent", Show.INCOME to "Income", Show.TRANSFERS to "Transfers"), show, { show = it })
            }
            if (active > 0) item(key = "active") {
                Row(Modifier.padding(horizontal = screenPad).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    accountId?.let { id -> InputChip(selected = true, onClick = { accountId = null }, label = { Text(accName[id] ?: id) },
                        trailingIcon = { Icon(Lu.Close, "Remove", Modifier.size(18.dp)) }) }
                    categoryId?.let { id -> InputChip(selected = true, onClick = { categoryId = null }, label = { Text(catName[id] ?: id) },
                        leadingIcon = { CategoryIcon(id, 24.dp) }, trailingIcon = { Icon(Lu.Close, "Remove", Modifier.size(18.dp)) }) }
                }
            }
            if (loading) item(key = "loading") { Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { LoadingIndicator() } }
            else if (show != Show.TRANSFERS) item(key = "totals") { Totals(t.expense, t.income) }
            if (!loading && rows.isEmpty()) item(key = "empty") {
                Text(if (searching) "Nothing matches “$q”." else "No transactions in ${month.label()}.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            dayGroupedTxns(rows, { catName[it] }, { accName[it] }, monthHeaders = searching) { nav.navigate(EditRoute(it.id)) }
        }
    }

    // One place to narrow the list: tap to pick, tap again to drop. The button says how many you'll see.
    if (filters) ModalBottomSheet(onDismissRequest = { filters = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Filter", style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.weight(1f))
                if (active > 0) TextButton(onClick = { accountId = null; categoryId = null }) { Text("Clear all") }
            }
            FilterGroup("Account") {
                accounts.forEach { a ->
                    val on = accountId == a.a.id
                    FilterChip(on, onClick = { accountId = if (on) null else a.a.id }, label = { Text(a.a.name) },
                        leadingIcon = { Icon(if (on) Lu.Check else accountIcon(a.a.kind), null, Modifier.size(18.dp)) })
                }
            }
            listOf(false to "Spending", true to "Income").forEach { (income, title) ->
                val group = categories.filter { it.income == income }
                if (group.isNotEmpty()) FilterGroup(title) {
                    group.forEach { c ->
                        val on = categoryId == c.id
                        FilterChip(on, onClick = { categoryId = if (on) null else c.id }, label = { Text(c.name) },
                            leadingIcon = { if (on) Icon(Lu.Check, null, Modifier.size(18.dp)) else CategoryIcon(c.id, 24.dp) })
                    }
                }
            }
            Button(onClick = { filters = false }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(when (if (loading) -1 else rows.size) { -1 -> "Loading…"; 0 -> "No transactions match"; 1 -> "Show 1 transaction"; else -> "Show ${rows.size} transactions" })
            }
        }
    }
}

@Composable
private fun Totals(out: Long, income: Long) {
    Row(Modifier.fillMaxWidth().padding(horizontal = screenPad).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Stat(Modifier.weight(1f), "Spent", "−", out, AppTheme.money.expense)
        Stat(Modifier.weight(1f), "Income", "+", income, AppTheme.money.income)
    }
}

@Composable
private fun Stat(modifier: Modifier, label: String, sign: String, value: Long, color: androidx.compose.ui.graphics.Color) {
    Card(modifier, shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MoneyText(value, MaterialTheme.typography.titleLargeEmphasized, color, before = sign)
        }
    }
}

@Composable
private fun FilterGroup(title: String, chips: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(title, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
}
