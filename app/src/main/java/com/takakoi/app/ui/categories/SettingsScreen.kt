package com.takakoi.app.ui.categories

import com.takakoi.app.ui.Lu
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.takakoi.app.ui.CategoryIcon
import com.takakoi.app.ui.SectionTitle
import com.takakoi.app.ui.screenPad
import com.takakoi.app.ui.segmentGap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.takakoi.app.core.formatTaka
import com.takakoi.app.core.parseTaka
import com.takakoi.app.data.CategoryEntity
import com.takakoi.app.ui.rememberRepo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Lu.Back, "Back") } },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { adding = true }, icon = { Icon(Lu.Plus, null) }, text = { Text("Category") }) },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 112.dp)) {
            listOf(false to "Spending categories", true to "Income categories").forEach { (income, label) ->
                val group = categories.filter { it.income == income }
                item(key = "h$income") { SectionTitle(label) }
                itemsIndexed(group, key = { _, c -> c.id }) { i, c ->
                    ListItem(
                        onClick = { editing = c },
                        modifier = Modifier.padding(horizontal = screenPad).padding(bottom = if (i < group.size - 1) segmentGap else 0.dp),
                        shapes = ListItemDefaults.segmentedShapes(i, group.size), colors = com.takakoi.app.ui.segColors(),
                        leadingContent = { CategoryIcon(c.id) },
                        supportingContent = if (c.isDefault) null else ({ Text("Your category") }),
                        trailingContent = { Icon(Lu.Edit, "Rename", tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    ) { Text(c.name, style = MaterialTheme.typography.titleMediumEmphasized) }
                }
            }
            item(key = "you-title") { SectionTitle("Your own accounts") }
            item(key = "you") { OwnerCard() }
            item(key = "usd-title") { SectionTitle("Currency") }
            item(key = "usd") { UsdRate() }
        }
    }

    editing?.let { c ->
        NameDialog("Rename category", c.name, onDismiss = { editing = null }) { name -> scope.launch { repo.renameCategory(c.id, name) }; editing = null }
    }
    if (adding) AddDialog(onDismiss = { adding = false }) { name, income -> scope.launch { repo.addCategory(name, income) }; adding = false }
}

@Composable
private fun UsdRate() {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val rate by repo.usdRate.collectAsStateWithLifecycle()
    var text by remember(rate) { mutableStateOf(formatTaka(rate).removePrefix("৳").replace(",", "")) }
    val valid = runCatching { parseTaka(text) }.getOrNull()?.takeIf { it > 0 }
    var saving by remember { mutableStateOf(false) } // saving rebuilds the ledger: a moment on years of SMS
    Card(Modifier.fillMaxWidth().padding(horizontal = screenPad), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("USD rate", style = MaterialTheme.typography.titleMedium)
            Text("Used only when a USD charge has no balance SMS to work out its real taka cost. Those entries show “Estimated”.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(text, { text = it }, Modifier.weight(1f), label = { Text("Tk per 1 USD") }, singleLine = true,
                    isError = valid == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                FilledTonalButton(onClick = { valid?.let { scope.launch { saving = true; try { repo.setUsdRate(it) } finally { saving = false } } } },
                    enabled = !saving && valid != null && valid != rate) { Text(if (saving) "Saving…" else "Save") }
            }
        }
    }
}

/** Your own wallet numbers and names, so money you move between your accounts counts as a transfer, not spending. */
@Composable
private fun OwnerCard() {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val owner by repo.owner.collectAsStateWithLifecycle()
    var wallets by remember(owner) { mutableStateOf(owner.walletNumbers.joinToString(", ")) }
    var names by remember(owner) { mutableStateOf(owner.names.joinToString(", ")) }
    fun split(s: String) = s.split(',').map(String::trim).filter(String::isNotEmpty).toSet()
    val next = com.takakoi.app.core.Owner(split(wallets), split(names))
    var saving by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().padding(horizontal = screenPad), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Money sent to these counts as a transfer, not spending.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(wallets, { wallets = it }, Modifier.fillMaxWidth(), label = { Text("Your wallet numbers") },
                supportingText = { Text("Comma separated") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            OutlinedTextField(names, { names = it }, Modifier.fillMaxWidth(), label = { Text("Your names as banks show them") },
                supportingText = { Text("Comma separated") }, singleLine = true)
            FilledTonalButton(onClick = { scope.launch { saving = true; try { repo.setOwner(next) } finally { saving = false } } },
                enabled = !saving && next != owner, modifier = Modifier.align(Alignment.End)) { Text(if (saving) "Saving…" else "Save") }
        }
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddDialog(onDismiss: () -> Unit, onSave: (String, Boolean) -> Unit) {
    var name by remember { mutableStateOf("") }
    var income by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("New category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleButton(checked = !income, onCheckedChange = { income = false }) { Text("Spending") }
                    ToggleButton(checked = income, onCheckedChange = { income = true }) { Text("Income") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, income) }, enabled = name.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
