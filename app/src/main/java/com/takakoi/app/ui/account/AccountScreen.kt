@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.takakoi.app.ui.account

import com.takakoi.app.ui.MoneyText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.core.AccountKind
import com.takakoi.app.core.LedgerAccount
import com.takakoi.app.core.formatTaka
import com.takakoi.app.ui.EditRoute
import com.takakoi.app.ui.Lu
import com.takakoi.app.ui.ShapeIcon
import com.takakoi.app.ui.accountIcon
import com.takakoi.app.ui.barPadding
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.screenPad
import com.takakoi.app.ui.stamp
import com.takakoi.app.ui.tabular
import com.takakoi.app.ui.theme.AppTheme
import com.takakoi.app.ui.theme.accent
import com.takakoi.app.ui.txns.dayGroupedTxns

/**
 * One account's whole history, newest first. The balance card stays pinned (and shrinks once you scroll);
 * day headers stay pinned too, so you always know the date you are looking at.
 * [id] null = the Card tab: shows your credit card (a chooser appears if you have more than one).
 */
@Composable
fun AccountScreen(id: String?, nav: NavHostController) {
    val repo = rememberRepo()
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(null)
    val cards = accounts.orEmpty().map { it.a }.filter { it.kind == AccountKind.CREDIT_CARD }
    var pickedCard by rememberSaveable { mutableStateOf<String?>(null) }
    val a = accounts?.map { it.a }?.firstOrNull { it.id == (id ?: pickedCard ?: cards.firstOrNull()?.id) }
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    val txns by remember(a?.id) { repo.txns(0, Long.MAX_VALUE, a?.id ?: "-") }.collectAsStateWithLifecycle(null)
    val catName = categories.associate { it.id to it.name }
    val list = rememberLazyListState()
    val collapsed by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 40 } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(a?.name ?: "", style = MaterialTheme.typography.titleLargeEmphasized)
                        a?.mask?.let { Text("•• $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                },
                navigationIcon = { if (id != null) IconButton(onClick = { nav.popBackStack() }) { Icon(Lu.Back, "Back") } },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding())) {
            if (id == null && cards.size > 1) Row(Modifier.padding(horizontal = screenPad), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                cards.forEach { c -> FilterChip(c.id == a?.id, { pickedCard = c.id }, { Text(c.mask?.let { "•• $it" } ?: c.name) }) }
            }
            if (a != null) BalanceCard(a, collapsed)
            when {
                txns == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
                txns!!.isEmpty() -> Text("No transactions yet.", Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> LazyColumn(Modifier.fillMaxSize(), state = list,
                    contentPadding = PaddingValues(bottom = barPadding() + pad.calculateBottomPadding())) {
                    dayGroupedTxns(txns!!.map { it.t }, { catName[it] }, null, monthHeaders = true) { nav.navigate(EditRoute(it.id)) }
                }
            }
        }
    }
}

/** Big at the top of the list, one compact line once you scroll. */
@Composable
private fun BalanceCard(a: LedgerAccount, collapsed: Boolean) {
    val motion = MaterialTheme.motionScheme
    val c = MaterialTheme.colorScheme
    val card = a.kind == AccountKind.CREDIT_CARD
    val accent = a.bank.accent()
    val size by animateFloatAsState(if (collapsed) 26f else 44f, motion.defaultSpatialSpec(), label = "balance size")
    Card(
        Modifier.fillMaxWidth().padding(horizontal = screenPad, vertical = 8.dp).animateContentSize(motion.defaultSpatialSpec()),
        shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.14f)),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = if (collapsed) 12.dp else 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(!collapsed, enter = fadeIn(motion.defaultEffectsSpec()) + expandVertically(motion.defaultSpatialSpec()),
                    exit = fadeOut(motion.fastEffectsSpec()) + shrinkVertically(motion.defaultSpatialSpec())) {
                    Row { ShapeIcon(accountIcon(a.kind), accent.copy(alpha = 0.22f), accent, 48.dp, 24.dp); Spacer(Modifier.size(14.dp)) }
                }
                Column(Modifier.weight(1f)) {
                    Text(if (card) "You owe" else "Balance", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                    when {
                        card && a.owed == null -> Text("—", style = MaterialTheme.typography.displayMediumEmphasized.copy(fontSize = size.sp, lineHeight = (size * 1.15f).sp))
                        else -> ((if (card) a.owed else a.lastBalance) ?: 0).let { v ->
                            MoneyText(v, MaterialTheme.typography.displayMediumEmphasized.copy(fontSize = size.sp, lineHeight = (size * 1.15f).sp), before = if (v < 0) "−" else "")
                        }
                    }
                }
            }
            a.lastBalanceAt?.let {
                Text("Last SMS ${stamp(it)}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            if (card) AnimatedVisibility(!collapsed, enter = fadeIn(motion.defaultEffectsSpec()) + expandVertically(motion.defaultSpatialSpec()),
                exit = fadeOut(motion.fastEffectsSpec()) + shrinkVertically(motion.defaultSpatialSpec())) { CardFacts(a) }
        }
    }
}

@Composable
private fun CardFacts(a: LedgerAccount) {
    val c = MaterialTheme.colorScheme
    val owed = a.owed ?: 0
    val left = a.lastBalance ?: 0
    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (owed + left > 0) {
            val p by animateFloatAsState(owed.toFloat() / (owed + left), MaterialTheme.motionScheme.slowSpatialSpec(), label = "used")
            LinearWavyProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
        }
        Text("Limit left ${formatTaka(left)}", style = MaterialTheme.typography.labelLarge.merge(tabular), color = c.onSurfaceVariant)
        val due = a.totalDue
        Row(verticalAlignment = Alignment.CenterVertically) {
            when {
                due == null -> Text("No bill yet", style = MaterialTheme.typography.labelLarge)
                due == 0L -> {
                    Icon(Lu.Check, null, Modifier.size(16.dp), tint = AppTheme.money.income); Spacer(Modifier.size(6.dp))
                    Text("Last bill paid", style = MaterialTheme.typography.labelLarge)
                }
                else -> {
                    Icon(Lu.Clock, null, Modifier.size(16.dp), tint = c.error); Spacer(Modifier.size(6.dp))
                    Text("Bill ${formatTaka(due)} due ${a.dueDate}" + (a.minDue?.let { " · minimum ${formatTaka(it)}" } ?: ""),
                        style = MaterialTheme.typography.labelLarge.merge(tabular), color = c.error)
                }
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}
