package com.takakoi.app.ui.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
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
import com.takakoi.app.ui.AppNavBar
import com.takakoi.app.ui.categoryIcon
import com.takakoi.app.ui.rememberRepo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val categories by remember { repo.categories() }.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var adding by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Categories") }) },
        bottomBar = { AppNavBar(nav) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { adding = true }, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Add") }) },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 96.dp)) {
            listOf(false to "Spending", true to "Income").forEach { (income, label) ->
                item(key = "h$income") { Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(20.dp, 16.dp, 20.dp, 4.dp)) }
                items(categories.filter { it.income == income }, key = { it.id }) { c ->
                    ListItem(onClick = { editing = c }, leadingContent = { Icon(categoryIcon(c.id), null) }, content = { Text(c.name) })
                }
            }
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
    Card(Modifier.fillMaxWidth().padding(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("USD rate", style = MaterialTheme.typography.titleMedium)
            Text("Used only when a USD charge has no balance SMS to work out its real taka cost. Those entries show “Estimated”.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(text, { text = it }, Modifier.weight(1f), label = { Text("Tk per 1 USD") }, singleLine = true,
                    isError = valid == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                FilledTonalButton(onClick = { valid?.let { scope.launch { repo.setUsdRate(it) } } }, enabled = valid != null && valid != rate) { Text("Save") }
            }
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
