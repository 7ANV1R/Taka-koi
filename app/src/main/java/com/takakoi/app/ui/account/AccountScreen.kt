@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.takakoi.app.ui.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.core.AccountKind
import com.takakoi.app.core.formatTaka
import com.takakoi.app.ui.BigMoney
import com.takakoi.app.ui.EditRoute
import com.takakoi.app.ui.MonthSwitcher
import com.takakoi.app.ui.ShapeIcon
import com.takakoi.app.ui.accountIcon
import com.takakoi.app.ui.endMillis
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.screenPad
import com.takakoi.app.ui.stamp
import com.takakoi.app.ui.startMillis
import com.takakoi.app.ui.tabular
import com.takakoi.app.ui.theme.accent
import com.takakoi.app.ui.totals
import com.takakoi.app.ui.txns.dayGroupedTxns
import com.takakoi.app.ui.txns.listPadding
import java.time.YearMonth

@Composable
fun AccountScreen(id: String, nav: NavHostController) {
    val repo = rememberRepo()
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    val txns by remember(month) { repo.txns(month.startMillis(), month.endMillis(), id) }.collectAsStateWithLifecycle(emptyList())
    val a = accounts.firstOrNull { it.a.id == id }?.a
    val catName = categories.associate { it.id to it.name }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val card = a?.kind == AccountKind.CREDIT_CARD

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(a?.name ?: "") }, subtitle = { a?.mask?.let { Text("•• $it") } },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                scrollBehavior = scroll,
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = listPadding) {
            if (a != null) item(key = "header") {
                val accent = a.bank.accent()
                Card(Modifier.fillMaxWidth().padding(horizontal = screenPad).padding(bottom = 16.dp), shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.14f))) {
                    Column(Modifier.padding(24.dp)) {
                        ShapeIcon(accountIcon(a.kind), MaterialShapes.Cookie9Sided, accent.copy(alpha = 0.22f), accent, 56.dp, 28.dp)
                        Spacer(Modifier.height(16.dp))
                        Text(if (card) "You owe" else "Balance", style = MaterialTheme.typography.titleMediumEmphasized)
                        BigMoney(if (card) a.owed ?: 0 else a.lastBalance ?: 0)
                        a.lastBalanceAt?.let { Text("as of ${stamp(it)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (card) {
                            Spacer(Modifier.height(12.dp))
                            Text("Available limit ${formatTaka(a.lastBalance ?: 0)}", style = MaterialTheme.typography.labelLarge.merge(tabular))
                            Text(when (a.totalDue) {
                                null -> "No statement yet"
                                0L -> "Last bill paid"
                                else -> "Bill ${formatTaka(a.totalDue)} · min ${formatTaka(a.minDue ?: 0)} · pay by ${a.dueDate}"
                            }, style = MaterialTheme.typography.labelLarge.merge(tabular),
                                color = if ((a.totalDue ?: 0) > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                            Text("Swipes count as spending when made. Paying the bill is a transfer, not spending again.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
            item(key = "month") { MonthSwitcher(month, { month = it }) }
            item(key = "totals") {
                val t = totals(txns.map { it.t })
                Text("In +${formatTaka(t.income)}   ·   Out −${formatTaka(t.expense)}", style = MaterialTheme.typography.labelLarge.merge(tabular),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = screenPad + 4.dp, vertical = 8.dp))
            }
            dayGroupedTxns(txns.map { it.t }, { catName[it] }, null) { nav.navigate(EditRoute(it.id)) }
        }
    }
}
