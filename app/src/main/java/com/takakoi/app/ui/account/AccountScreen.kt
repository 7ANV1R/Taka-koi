package com.takakoi.app.ui.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.core.AccountKind
import com.takakoi.app.core.formatTaka
import com.takakoi.app.ui.EditRoute
import com.takakoi.app.ui.MonthSwitcher
import com.takakoi.app.ui.endMillis
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.stamp
import com.takakoi.app.ui.startMillis
import com.takakoi.app.ui.tabular
import com.takakoi.app.ui.theme.accent
import com.takakoi.app.ui.totals
import com.takakoi.app.ui.txns.dayGroupedTxns
import com.takakoi.app.ui.txns.listPadding
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(id: String, nav: NavHostController) {
    val repo = rememberRepo()
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    val account by remember { repo.accounts() }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    val txns by remember(month) { repo.txns(month.startMillis(), month.endMillis(), id) }.collectAsStateWithLifecycle(emptyList())
    val a = account.firstOrNull { it.a.id == id }?.a
    val catName = categories.associate { it.id to it.name }

    Scaffold(topBar = {
        TopAppBar(title = { Text(a?.name ?: "") }, navigationIcon = {
            IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        })
    }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = listPadding) {
            if (a != null) item(key = "header") {
                Card(Modifier.fillMaxWidth().padding(16.dp), shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = a.bank.accent().copy(alpha = 0.12f))) {
                    Column(Modifier.padding(24.dp)) {
                        Text(if (a.kind == AccountKind.CREDIT_CARD) "Available limit" else "Balance", style = MaterialTheme.typography.labelLarge)
                        Text(a.lastBalance?.let(::formatTaka) ?: "—", style = MaterialTheme.typography.displaySmall.merge(tabular), fontWeight = FontWeight.SemiBold)
                        a.lastBalanceAt?.let { Text("as of ${stamp(it)}", style = MaterialTheme.typography.bodySmall) }
                        if (a.totalDue != null && a.totalDue > 0) Text("Due ${formatTaka(a.totalDue)} · Min ${formatTaka(a.minDue ?: 0)} · Pay by ${a.dueDate}",
                            style = MaterialTheme.typography.labelLarge.merge(tabular), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
            item(key = "month") { MonthSwitcher(month, { month = it }, Modifier.fillMaxWidth().padding(horizontal = 8.dp)) }
            item(key = "totals") {
                val t = totals(txns.map { it.t })
                Text("In +${formatTaka(t.income)}   ·   Out −${formatTaka(t.expense)}", style = MaterialTheme.typography.labelLarge.merge(tabular),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
            }
            dayGroupedTxns(txns.map { it.t }, { catName[it] }, null) { nav.navigate(EditRoute(it.id)) }
        }
    }
}
