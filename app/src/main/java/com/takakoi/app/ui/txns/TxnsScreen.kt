@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.takakoi.app.ui.txns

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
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
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnKind
import com.takakoi.app.core.formatTaka
import com.takakoi.app.ui.AppNavBar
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
    Show.SPENT -> outflow && !isTransfer && (kind != TxnKind.UNMATCHED || isSpend)
    Show.INCOME -> !outflow && !isTransfer && (kind != TxnKind.UNMATCHED || (countsInTotals && isIncome))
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
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    val txns by remember(month, accountId, categoryId) { repo.txns(month.startMillis(), month.endMillis(), accountId, categoryId) }
        .collectAsStateWithLifecycle(emptyList())
    val rows = txns.map { it.t }.filter { (accountId != null || !it.isSecondSide) && it.shows(show) }
    val t = totals(rows)
    val catName = categories.associate { it.id to it.name }
    val accName = accounts.associate { it.a.id to it.a.name }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val active = listOfNotNull(accountId?.let { accName[it] }, categoryId?.let { catName[it] }).size

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Activity") }, subtitle = { Text("${rows.size} entries") },
                actions = {
                    IconButton(onClick = { filters = true }) {
                        BadgedBox(badge = { if (active > 0) Badge { Text("$active") } }) { Icon(Icons.Rounded.FilterList, "Filter") }
                    }
                },
                scrollBehavior = scroll,
            )
        },
        bottomBar = { AppNavBar(nav) },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = listPadding) {
            item(key = "month") { MonthSwitcher(month, { month = it }) }
            item(key = "show") {
                Spacer(Modifier.height(12.dp))
                ConnectedChoice(listOf(Show.ALL to "All", Show.SPENT to "Spent", Show.INCOME to "Income", Show.TRANSFERS to "Transfers"), show, { show = it })
            }
            if (active > 0) item(key = "active") {
                Row(Modifier.padding(horizontal = screenPad).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    accountId?.let { id -> InputChip(selected = true, onClick = { accountId = null }, label = { Text(accName[id] ?: id) },
                        trailingIcon = { Icon(Icons.Rounded.Close, "Remove", Modifier.size(18.dp)) }) }
                    categoryId?.let { id -> InputChip(selected = true, onClick = { categoryId = null }, label = { Text(catName[id] ?: id) },
                        leadingIcon = { CategoryIcon(id, 24.dp) }, trailingIcon = { Icon(Icons.Rounded.Close, "Remove", Modifier.size(18.dp)) }) }
                }
            }
            item(key = "totals") { Totals(t.expense, t.income) }
            if (rows.isEmpty()) item(key = "empty") {
                Text("Nothing here for ${month.label()}.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            dayGroupedTxns(rows, { catName[it] }, { accName[it] }) { nav.navigate(EditRoute(it.id)) }
        }
    }

    if (filters) ModalBottomSheet(onDismissRequest = { filters = false }) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Filter", style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.weight(1f))
                if (active > 0) TextButton(onClick = { accountId = null; categoryId = null }) { Text("Clear") }
            }
            Text("Account", style = MaterialTheme.typography.titleSmallEmphasized)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.forEach { a -> FilterChip(selected = accountId == a.a.id, onClick = { accountId = if (accountId == a.a.id) null else a.a.id }, label = { Text(a.a.name) }) }
            }
            Text("Category", style = MaterialTheme.typography.titleSmallEmphasized)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { c ->
                    FilterChip(selected = categoryId == c.id, onClick = { categoryId = if (categoryId == c.id) null else c.id },
                        label = { Text(c.name) }, leadingIcon = { CategoryIcon(c.id, 24.dp) })
                }
            }
        }
    }
}

@Composable
private fun Totals(out: Long, income: Long) {
    Row(Modifier.fillMaxWidth().padding(horizontal = screenPad).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Stat(Modifier.weight(1f), "Out", "−" + formatTaka(out), AppTheme.money.expense)
        Stat(Modifier.weight(1f), "In", "+" + formatTaka(income), AppTheme.money.income)
    }
}

@Composable
private fun Stat(modifier: Modifier, label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Card(modifier, shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLargeEmphasized.merge(tabular), color = color, maxLines = 1)
        }
    }
}
