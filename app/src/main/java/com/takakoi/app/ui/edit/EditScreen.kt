package com.takakoi.app.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnEdit
import com.takakoi.app.core.TxnKind
import com.takakoi.app.ui.Amount
import com.takakoi.app.ui.TxnBadges
import com.takakoi.app.ui.TxnRow
import com.takakoi.app.ui.rememberRepo
import com.takakoi.app.ui.stamp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(id: String, nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val entity by remember { repo.txn(id) }.collectAsStateWithLifecycle(null)
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    val t = entity?.t ?: return
    var title by rememberSaveable(id) { mutableStateOf(t.title) }
    var categoryId by rememberSaveable(id) { mutableStateOf(t.categoryId) }
    var excluded by rememberSaveable(id) { mutableStateOf(t.excluded) }
    var pickCategory by remember { mutableStateOf(false) }
    var linking by remember { mutableStateOf(false) }
    val transfer = t.kind == TxnKind.TRANSFER_IN || t.kind == TxnKind.TRANSFER_OUT
    val choices = categories.filter { it.income == !t.outflow }

    suspend fun save(change: (TxnEdit) -> TxnEdit) {
        val base = repo.edit(id) ?: TxnEdit(id)
        repo.saveEdit(change(base))
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Entry") }, navigationIcon = {
            IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        })
    }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Amount(t, MaterialTheme.typography.displaySmall)
            Text(stamp(t.occurredAt), color = MaterialTheme.colorScheme.onSurfaceVariant)
            TxnBadges(t)
            Text("The amount comes from the bank and can't be changed.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)

            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Title") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done))

            if (!transfer) androidx.compose.foundation.layout.Box {
                ListItem(
                    onClick = { pickCategory = true },
                    leadingContent = { Icon(com.takakoi.app.ui.categoryIcon(categoryId), null) },
                    overlineContent = { Text("Category") },
                    content = { Text(categories.firstOrNull { it.id == categoryId }?.name ?: "None") },
                )
                DropdownMenu(pickCategory, { pickCategory = false }) {
                    choices.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { categoryId = c.id; pickCategory = false }) }
                }
            }

            ListItem(
                headlineContent = { Text("Leave out of totals") },
                supportingContent = { Text("For refunds, reversals or anything that isn't real spending or income.") },
                trailingContent = { Switch(excluded, { excluded = it }) },
            )

            Button(onClick = {
                scope.launch {
                    save { com.takakoi.app.ui.editFor(it, t, title, categoryId, excluded) }
                    nav.popBackStack()
                }
            }, Modifier.fillMaxWidth()) { Text("Save") }

            if (transfer) OutlinedButton(onClick = { scope.launch { save { it.copy(unlinked = true, linkWith = null) }; nav.popBackStack() } }, Modifier.fillMaxWidth()) {
                Text("Not a transfer: unlink")
            } else if (t.kind == TxnKind.EXPENSE || t.kind == TxnKind.INCOME) OutlinedButton(onClick = { linking = true }, Modifier.fillMaxWidth()) {
                Text("Link as transfer to another account…")
            }

            t.smsBody?.let {
                Text("Original SMS", style = MaterialTheme.typography.titleSmall)
                Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium).padding(12.dp))
            }
        }
    }

    if (linking) LinkSheet(t, onDismiss = { linking = false }) { other ->
        linking = false
        scope.launch { save { it.copy(unlinked = false, linkWith = other.id) }; nav.popBackStack() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkSheet(t: LedgerTxn, onDismiss: () -> Unit, onPick: (LedgerTxn) -> Unit) {
    val repo = rememberRepo()
    var candidates by remember { mutableStateOf<List<LedgerTxn>>(emptyList()) }
    LaunchedEffect(t.id) { candidates = repo.linkCandidates(t) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text("Pick the other side", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
        Text("Entries within 7 days in your other accounts, money going the other way.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp, 4.dp))
        LazyColumn { items(candidates, key = { it.id }) { c -> TxnRow(c, null, c.accountId.substringBefore(':'), onClick = { onPick(c) }) } }
    }
}
