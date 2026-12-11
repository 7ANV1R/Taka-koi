@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.takakoi.app.ui

import com.takakoi.app.core.compactTaka
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ripple
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnKind
import com.takakoi.app.core.formatTaka
import java.time.YearMonth

/** An icon in a tonal circle. Lists stay calm; expressive shapes are kept for hero moments only. */
@Composable
fun ShapeIcon(icon: ImageVector, container: Color, tint: Color, size: Dp = 44.dp, iconSize: Dp = 22.dp) {
    Box(Modifier.size(size).background(container, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(iconSize))
    }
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
    ShapeIcon(categoryIcon(id), c.copy(alpha = if (isDark) 0.26f else 0.16f), c, size, size / 2)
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
            if (transfer) ShapeIcon(Lu.Transfer,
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
            FilledTonalIconButton(onClick = { onChange(month.minusMonths(1)) }) { Icon(Lu.Prev, "Previous month") }
            Text(month.label(), style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            FilledTonalIconButton(onClick = { onChange(month.plusMonths(1)) }, enabled = month < YearMonth.now()) {
                Icon(Lu.Next, "Next month")
            }
        }
    }
}

/**
 * One choice out of a few, as a track with a single pill that slides to the choice on a spring. The pill and the
 * label colours move together, so nothing switches before the shape gets there.
 */
@Composable
fun <T> ConnectedChoice(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val idx = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val pos by animateFloatAsState(idx.toFloat(), MaterialTheme.motionScheme.defaultSpatialSpec(), label = "choice")
    Box(modifier.fillMaxWidth().padding(horizontal = screenPad).height(48.dp).clip(CircleShape).background(c.surfaceContainerHigh)) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(1f / options.size)
                .graphicsLayer { translationX = pos * size.width }
                .padding(4.dp).background(c.primary, CircleShape),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, (value, label) ->
                // How much of the pill sits under this label right now.
                val under = (1f - kotlin.math.abs(pos - i)).coerceIn(0f, 1f)
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                        .selectable(i == idx, role = Role.RadioButton, onClick = { onSelect(value) }),
                    contentAlignment = Alignment.Center,
                ) {
                    FitText(label, MaterialTheme.typography.labelLarge, androidx.compose.ui.graphics.lerp(c.onSurfaceVariant, c.onPrimary, under),
                        Modifier.padding(horizontal = 4.dp))
                }
            }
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
    val sign = if (signed) (if (amount < 0) "−" else "+") else if (amount < 0) "−" else ""
    MoneyText(amount, style, color, before = sign)
}

/**
 * Money on one line that never cuts off. If it doesn't fit it first shrinks a little, then drops the paisa,
 * then says it short (৳39.5K, ৳12.5L, ৳1.2Cr). [before] is put in front as is ("−", "Spent −"); the sign of [poisha] is ignored.
 */
@Composable
fun MoneyText(poisha: Long, style: androidx.compose.ui.text.TextStyle, color: Color = Color.Unspecified, modifier: Modifier = Modifier, before: String = "") {
    val abs = kotlin.math.abs(poisha)
    var level by remember(abs, before, style) { mutableIntStateOf(0) }
    val text = before + when (level) {
        0 -> formatTaka(abs)
        1 -> formatTaka((abs + 50) / 100 * 100)
        else -> compactTaka(abs)
    }
    Text(
        text, modifier, color = color, style = style.merge(tabular), maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.8f, maxFontSize = style.fontSize),
        onTextLayout = { if (it.hasVisualOverflow && level < 2) level++ },
    )
}

/** One line that shrinks to fit instead of wrapping or cutting: money on a narrow phone or with large text. */
@Composable
fun FitText(text: String, style: androidx.compose.ui.text.TextStyle, color: Color = Color.Unspecified, modifier: Modifier = Modifier) =
    Text(text, modifier, color = color, style = style, maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize))

/** Segmented items sit on a visible tonal container in both light and dark. */
@Composable
fun segColors() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)

/** Where a button sits in a connected group: outer sides fully round, sides that touch a neighbour stay tight. */
enum class Seat { ALONE, FIRST, MIDDLE, LAST }

@Composable
private fun seatShape(seat: Seat, inner: Dp, outer: Dp = 22.dp): Shape {
    val start = if (seat == Seat.ALONE || seat == Seat.FIRST) outer else inner
    val end = if (seat == Seat.ALONE || seat == Seat.LAST) outer else inner
    return RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)
}

/** Top-bar actions as one connected group, like M3 Expressive button groups. */
@Composable
fun BarGroup(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically, content = content)

/** One button of a [BarGroup]. Pressed, it widens on a spring; the sides touching a neighbour soften a little, never fully round. */
@Composable
fun BarButton(icon: ImageVector, label: String, seat: Seat, badge: Int = 0, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val w by animateDpAsState(if (pressed) 58.dp else 48.dp, motion.fastSpatialSpec(), label = "press width")
    val inner by animateDpAsState(if (pressed) 12.dp else 8.dp, motion.fastSpatialSpec(), label = "press corner")
    val bg by animateColorAsState(if (pressed) c.secondaryContainer else c.surfaceContainerHighest, motion.fastEffectsSpec(), label = "press colour")
    Box(
        Modifier.width(w).height(44.dp).clip(seatShape(seat, inner)).background(bg)
            .clickable(src, ripple(), role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BadgedBox(badge = { if (badge > 0) Badge { Text("$badge") } }) { Icon(icon, label, Modifier.size(20.dp)) }
    }
}

/**
 * The first button of a [BarGroup] that grows leftwards into a search field on a spring (and back on close).
 * The field takes focus once open.
 */
@Composable
fun ExpandingSearch(open: Boolean, query: String, onQuery: (String) -> Unit, onOpen: () -> Unit, hint: String, reserve: Dp = 50.dp) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val p by animateFloatAsState(if (open) 1f else 0f, motion.defaultSpatialSpec(), label = "search")
    val f = p.coerceIn(0f, 1f)
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(open) { if (open) focus.requestFocus() else focusManager.clearFocus() }
    Row(
        // Open, it takes all the room the row gives it, less [reserve] for the buttons after it. No screen-size guessing.
        Modifier.layout { m, c ->
            val closed = 48.dp.roundToPx()
            val full = (c.maxWidth - reserve.roundToPx()).coerceAtLeast(closed)
            val w = (closed + (full - closed) * p).toInt().coerceIn(closed, full)
            val pl = m.measure(c.copy(minWidth = w, maxWidth = w))
            layout(w, pl.height) { pl.place(0, 0) }
        }.height(44.dp)
            .clip(seatShape(Seat.FIRST, 8.dp)).background(c.surfaceContainerHighest)
            .clickable(enabled = !open, role = Role.Button, onClickLabel = "Search", onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Lu.Search, if (open) null else "Search", Modifier.padding(start = 14.dp).size(20.dp))
        if (open || f > 0.02f) {
            BasicTextField(
                query, onQuery, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
                cursorBrush = SolidColor(c.primary),
                modifier = Modifier.weight(1f).padding(start = 10.dp).graphicsLayer { alpha = f }.focusRequester(focus),
                decorationBox = { inner -> Box { if (query.isEmpty()) Text(hint, color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge, maxLines = 1); inner() } },
            )
            if (query.isNotEmpty()) Icon(Lu.Close, "Clear", Modifier.clip(CircleShape).clickable { onQuery("") }.padding(12.dp).size(18.dp))
        }
    }
}
