@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.takakoi.app.ui.edit

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LoadingIndicator
import com.takakoi.app.ui.Lu
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnEdit
import com.takakoi.app.core.TxnKind
import com.takakoi.app.ui.Amount
import com.takakoi.app.ui.CategoryIcon
import com.takakoi.app.ui.ShapeIcon
import com.takakoi.app.ui.TxnBadges
import com.takakoi.app.ui.TxnRow
import com.takakoi.app.ui.editFor
import com.takakoi.app.ui.isTransfer
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.segmentGap
import com.takakoi.app.ui.stamp
import kotlinx.coroutines.launch

@Composable
fun EditScreen(id: String, nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val entity by remember { repo.txn(id) }.collectAsStateWithLifecycle(null)
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(emptyList())
    val t = entity?.t ?: return
    var title by rememberSaveable(id) { mutableStateOf(t.title) }
    var categoryId by rememberSaveable(id) { mutableStateOf(t.categoryId) }
    var excluded by rememberSaveable(id) { mutableStateOf(t.excluded) }
    var pickCategory by remember { mutableStateOf(false) }
    var linking by remember { mutableStateOf(false) }
    val transfer = t.isTransfer
    val choices = categories.filter { it.income == !t.outflow }

    // Saving rebuilds the ledger, which takes a moment on years of SMS: show it, and ignore taps until it's done.
    var saving by remember { mutableStateOf(false) }
    fun save(change: (TxnEdit) -> TxnEdit) {
        if (saving) return
        saving = true
        scope.launch { repo.saveEdit(change(repo.edit(id) ?: TxnEdit(id))); nav.popBackStack() }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Transaction") }, navigationIcon = {
            IconButton(onClick = { nav.popBackStack() }) { Icon(Lu.Back, "Back") }
        })
    }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero: shape icon, amount, when and where.
            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (transfer) ShapeIcon(Lu.Transfer,
                        MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, 88.dp, 40.dp)
                    else CategoryIcon(categoryId, 88.dp)
                    Spacer(Modifier.height(16.dp))
                    Amount(t, MaterialTheme.typography.displayMediumEmphasized)
                    Text(listOfNotNull(accounts.firstOrNull { it.a.id == t.accountId }?.a?.name, stamp(t.occurredAt)).joinToString(" · "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp)); TxnBadges(t)
                }
            }

            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Title") }, singleLine = true,
                shape = MaterialTheme.shapes.large, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done))

            Column {
                val n = if (transfer) 1 else 2
                if (!transfer) ListItem(
                    onClick = { pickCategory = true }, modifier = Modifier.padding(bottom = segmentGap),
                    shapes = ListItemDefaults.segmentedShapes(0, n), colors = com.takakoi.app.ui.segColors(),
                    leadingContent = { CategoryIcon(categoryId, 40.dp) },
                    overlineContent = { Text("Category") },
                    trailingContent = { Icon(Lu.Next, null) },
                ) { Text(categories.firstOrNull { it.id == categoryId }?.name ?: "None", style = MaterialTheme.typography.titleMediumEmphasized) }
                ListItem(
                    checked = !excluded, onCheckedChange = { excluded = !it },
                    shapes = ListItemDefaults.segmentedShapes(n - 1, n), colors = com.takakoi.app.ui.segColors(),
                    supportingContent = { Text("Off for refunds and anything that isn't real spending.") },
                    trailingContent = { Switch(!excluded, null) },
                ) { Text("Count in spending and income", style = MaterialTheme.typography.titleMediumEmphasized) }
            }

            Button(onClick = { save { editFor(it, t, title, categoryId, excluded) } }, Modifier.fillMaxWidth().height(56.dp)) {
                if (saving) { LoadingIndicator(Modifier.size(28.dp), color = MaterialTheme.colorScheme.onPrimary); Spacer(Modifier.width(8.dp)) }
                Text(if (saving) "Saving…" else "Save", style = MaterialTheme.typography.titleMediumEmphasized)
            }

            if (transfer) OutlinedButton(onClick = { save { it.copy(unlinked = true, linkWith = null) } },
                Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Lu.Unlink, null); Spacer(Modifier.padding(4.dp)); Text("Not a move between my accounts")
            } else if (t.kind == TxnKind.EXPENSE || t.kind == TxnKind.INCOME) OutlinedButton(onClick = { linking = true }, Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Lu.Link, null); Spacer(Modifier.padding(4.dp)); Text("Mark as move between my accounts")
            }

            t.smsBody?.let {
                Card(Modifier.fillMaxWidth().padding(bottom = 24.dp), shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Original SMS", style = MaterialTheme.typography.titleSmallEmphasized)
                        Spacer(Modifier.height(8.dp))
                        Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    if (pickCategory) ModalBottomSheet(onDismissRequest = { pickCategory = false }) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Category", style = MaterialTheme.typography.headlineSmallEmphasized)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                choices.forEach { c ->
                    FilterChip(selected = categoryId == c.id, onClick = { categoryId = c.id; pickCategory = false },
                        label = { Text(c.name) }, leadingIcon = { CategoryIcon(c.id, 24.dp) })
                }
            }
        }
    }

    if (linking) LinkSheet(t, onDismiss = { linking = false }) { other ->
        linking = false
        save { it.copy(unlinked = false, linkWith = other.id) }
    }
}

@Composable
private fun LinkSheet(t: LedgerTxn, onDismiss: () -> Unit, onPick: (LedgerTxn) -> Unit) {
    val repo = rememberRepo()
    var candidates by remember { mutableStateOf<List<LedgerTxn>>(emptyList()) }
    LaunchedEffect(t.id) { candidates = repo.linkCandidates(t) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text("Which entry is the other side?", style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(horizontal = 24.dp))
        Text("Entries in your other accounts within 7 days, money going the other way.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp, 4.dp, 24.dp, 12.dp))
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            items(candidates.size) { i -> val c = candidates[i]; TxnRow(c, null, c.accountId.substringBefore(':'), i, candidates.size) { onPick(c) } }
        }
    }
}
