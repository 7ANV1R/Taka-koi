@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.takakoi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnKind
import com.takakoi.app.core.formatTaka
import java.time.YearMonth

/** An icon inside one of the M3 Expressive shapes. */
@Composable
fun ShapeIcon(icon: ImageVector, shape: RoundedPolygon, container: Color, tint: Color, size: Dp = 44.dp, iconSize: Dp = 22.dp) {
    Box(Modifier.size(size).background(container, shape.toShape()), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Each category keeps one shape everywhere, so it reads at a glance. */
fun categoryShape(id: String?): RoundedPolygon = when (id) {
    "food" -> MaterialShapes.Cookie6Sided
    "groceries" -> MaterialShapes.Clover4Leaf
    "transport" -> MaterialShapes.Pill
    "mobile" -> MaterialShapes.Square
    "bills" -> MaterialShapes.Sunny
    "shopping" -> MaterialShapes.Bun
    "health" -> MaterialShapes.Heart
    "subscriptions" -> MaterialShapes.Gem
    "cash" -> MaterialShapes.Cookie4Sided
    "loan" -> MaterialShapes.Arch
    "fee" -> MaterialShapes.Pentagon
    "send" -> MaterialShapes.Slanted
    "salary" -> MaterialShapes.Cookie9Sided
    "received" -> MaterialShapes.Flower
    "refund" -> MaterialShapes.Clover8Leaf
    "savings" -> MaterialShapes.Puffy
    else -> MaterialShapes.Circle
}

private val isDark @Composable get() = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/**
 * Chart identity colours, fixed per category (colour follows the entity, never its rank).
 * Validated 8-slot categorical palette, light and dark steps; the rest fold to neutral "Other".
 */
@Composable
fun categoryColor(id: String?): Color {
    val slot = when (id) { "cash" -> 0; "loan" -> 1; "send" -> 2; "food" -> 3; "shopping" -> 4; "mobile" -> 5; "bills" -> 6; "groceries" -> 7; else -> -1 }
    val light = listOf(0xFF257DE0, 0xFFF47230, 0xFF00B894, 0xFFF2A600, 0xFFEE7FAC, 0xFF008A17, 0xFF6A4CE2, 0xFFEC4647)
    val dark = listOf(0xFF338CED, 0xFFE76624, 0xFF00A888, 0xFFD28E05, 0xFFE24D8B, 0xFF0AAC23, 0xFF9887EF, 0xFFEB6263)
    if (slot < 0) return if (isDark) Color(0xFF8E918F) else Color(0xFF8A8D8B)
    return Color((if (isDark) dark else light)[slot])
}

@Composable
fun CategoryIcon(id: String?, size: Dp = 44.dp) {
    val c = categoryColor(id)
    ShapeIcon(categoryIcon(id), categoryShape(id), c.copy(alpha = if (isDark) 0.26f else 0.16f), c, size, size / 2)
}

/** Space between items of one segmented group, and around groups. */
val segmentGap = 2.dp
val screenPad = 16.dp

/** One entry inside a segmented group: the group's outer corners are big, inner ones small. */
@Composable
fun TxnRow(t: LedgerTxn, categoryName: String?, accountName: String?, index: Int, count: Int, onClick: () -> Unit) {
    val transfer = t.kind == TxnKind.TRANSFER_IN || t.kind == TxnKind.TRANSFER_OUT
    ListItem(
        onClick = onClick,
        modifier = Modifier.padding(horizontal = screenPad).padding(bottom = if (index < count - 1) segmentGap else 0.dp)
            .semantics { contentDescription = "${t.title}, ${formatTaka(t.amount)}" },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = com.takakoi.app.ui.segColors(),
        leadingContent = {
            if (transfer) ShapeIcon(Icons.AutoMirrored.Rounded.CompareArrows, MaterialShapes.Cookie7Sided,
                MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
            else CategoryIcon(t.categoryId)
        },
        supportingContent = {
            Column {
                Text(listOfNotNull(if (transfer) "Transfer" else categoryName, accountName, timeLabel(t.occurredAt)).joinToString(" · "),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (t.kind == TxnKind.FEE || t.estimated || t.reversed || t.excluded || t.originalCurrency != null) {
                    Spacer(Modifier.height(4.dp)); TxnBadges(t)
                }
            }
        },
        trailingContent = { Amount(t) },
    ) { Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMediumEmphasized) }
}

/** Month pill: tonal arrows around the month name. */
@Composable
fun MonthSwitcher(month: YearMonth, onChange: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth().padding(horizontal = screenPad), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = { onChange(month.minusMonths(1)) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous month") }
            Text(month.label(), style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            FilledTonalIconButton(onClick = { onChange(month.plusMonths(1)) }, enabled = month < YearMonth.now()) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next month")
            }
        }
    }
}

/** Connected button group: one choice from a few. */
@Composable
fun <T> ConnectedChoice(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = screenPad), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { i, (value, label) ->
            ToggleButton(
                checked = value == selected, onCheckedChange = { onSelect(value) }, modifier = Modifier.weight(1f),
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) { Text(label, maxLines = 1) }
        }
    }
}

/** Section title between groups. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = screenPad + 4.dp, end = screenPad, top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** Big money figure, sign written out (meaning never by colour alone). */
@Composable
fun BigMoney(amount: Long, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.displayMediumEmphasized, color: Color = Color.Unspecified, signed: Boolean = false) {
    val text = if (signed) (if (amount < 0) "−" else "+") + formatTaka(kotlin.math.abs(amount)) else formatTaka(amount).replace("-", "−")
    Text(text, style = style.merge(tabular), color = color, maxLines = 1)
}

/** Segmented items sit on a visible tonal container in both light and dark. */
@Composable
fun segColors() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
