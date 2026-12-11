package com.takakoi.app.ui.txns

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.core.TxnKind
import com.takakoi.app.core.formatTaka
import com.takakoi.app.ui.AppNavBar
import com.takakoi.app.ui.EditRoute
import com.takakoi.app.ui.MonthSwitcher
import com.takakoi.app.ui.endMillis
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.startMillis
import com.takakoi.app.ui.tabular
import com.takakoi.app.ui.totals
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TxnsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    var accountId by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    val txns by remember(month, accountId, categoryId) { repo.txns(month.startMillis(), month.endMillis(), accountId, categoryId) }
        .collectAsStateWithLifecycle(emptyList())
    // All accounts: one row per linked transfer (the sending side). One account: its own side.
    val rows = txns.map { it.t }.filter { accountId != null || it.kind != TxnKind.TRANSFER_IN || it.transferGroupId == null }
    val t = totals(rows)
    val catName = categories.associate { it.id to it.name }
    val accName = accounts.associate { it.a.id to it.a.name }

    Scaffold(topBar = { TopAppBar(title = { Text("Activity") }) }, bottomBar = { AppNavBar(nav) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = listPadding) {
            item(key = "month") { MonthSwitcher(month, { month = it }, Modifier.fillMaxWidth().padding(horizontal = 8.dp)) }
            item(key = "filters") {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    accounts.forEach { a ->
                        FilterChip(selected = accountId == a.a.id, onClick = { accountId = if (accountId == a.a.id) null else a.a.id }, label = { Text(a.a.name) })
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { c ->
                        FilterChip(selected = categoryId == c.id, onClick = { categoryId = if (categoryId == c.id) null else c.id }, label = { Text(c.name) })
                    }
                }
            }
            item(key = "totals") {
                Text("In +${formatTaka(t.income)}   ·   Out −${formatTaka(t.expense)}   ·   ${rows.size} entries",
                    style = MaterialTheme.typography.labelLarge.merge(tabular), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
            if (rows.isEmpty()) item(key = "empty") {
                Text("Nothing in ${month.month.name.lowercase().replaceFirstChar { it.uppercase() }}.", Modifier.padding(20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            dayGroupedTxns(rows, { catName[it] }, { accName[it] }) { nav.navigate(EditRoute(it.id)) }
        }
    }
}
