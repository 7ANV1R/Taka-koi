@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.takakoi.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.lerp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.takakoi.app.core.AccountKind
import com.takakoi.app.ui.account.AccountScreen
import com.takakoi.app.ui.categories.SettingsScreen
import com.takakoi.app.ui.edit.EditScreen
import com.takakoi.app.ui.home.HomeScreen
import com.takakoi.app.ui.insights.InsightsScreen
import com.takakoi.app.ui.txns.TxnsScreen
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
/** month is "2026-12"; both filters optional (Insights opens Activity pre-filtered). */
@Serializable data class TxnsRoute(val categoryId: String? = null, val month: String? = null)
@Serializable object CardRoute
@Serializable object InsightsRoute
@Serializable object SettingsRoute
@Serializable data class AccountRoute(val id: String)
@Serializable data class EditRoute(val id: String)

private fun NavDestination?.isTab() = this != null &&
    (hasRoute<HomeRoute>() || hasRoute<TxnsRoute>() || hasRoute<CardRoute>() || hasRoute<InsightsRoute>())

/** Room a screen leaves at the bottom of its list so the floating bar never covers the last row. */
val LocalBarSpace = compositionLocalOf { 0.dp }

/** Switch tabs the standard way: one copy of each tab, state kept when you come back. */
fun NavHostController.goTab(route: Any) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true; restoreState = true
}

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val repo = rememberRepo()
    val accounts by remember { repo.accounts() }.collectAsStateWithLifecycle(emptyList())
    val hasCard = accounts.any { it.a.kind == AccountKind.CREDIT_CARD }
    val dest = nav.currentBackStackEntryAsState().value?.destination
    val motion = MaterialTheme.motionScheme
    val move = motion.defaultSpatialSpec<IntOffset>()
    val grow = motion.defaultSpatialSpec<Float>()
    val fade = motion.defaultEffectsSpec<Float>()
    val fadeFast = motion.fastEffectsSpec<Float>()

    // Tabs fade through (no direction between peers); pages slide along the x axis (going deeper, coming back).
    fun AnimatedContentTransitionScope<NavBackStackEntry>.peers() = initialState.destination.isTab() && targetState.destination.isTab()

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalBarSpace provides if (dest.isTab()) 96.dp else 0.dp) {
            NavHost(
                nav, startDestination = HomeRoute, modifier = Modifier.fillMaxSize(),
                enterTransition = { if (peers()) fadeIn(fade) + scaleIn(grow, 0.96f) else slideInHorizontally(move) { it / 4 } + fadeIn(fade) },
                exitTransition = { if (peers()) fadeOut(fadeFast) else slideOutHorizontally(move) { -it / 8 } + fadeOut(fadeFast) },
                popEnterTransition = { if (peers()) fadeIn(fade) + scaleIn(grow, 0.96f) else slideInHorizontally(move) { -it / 8 } + fadeIn(fade) },
                popExitTransition = { if (peers()) fadeOut(fadeFast) else slideOutHorizontally(move) { it / 4 } + fadeOut(fadeFast) },
            ) {
                composable<HomeRoute> { HomeScreen(nav) }
                composable<TxnsRoute> { val r = it.toRoute<TxnsRoute>(); TxnsScreen(nav, r.categoryId, r.month) }
                composable<CardRoute> { AccountScreen(null, nav) }
                composable<InsightsRoute> { InsightsScreen(nav) }
                composable<SettingsRoute> { SettingsScreen(nav) }
                composable<AccountRoute> { AccountScreen(it.toRoute<AccountRoute>().id, nav) }
                composable<EditRoute> { EditScreen(it.toRoute<EditRoute>().id, nav) }
            }
        }
        // Content fades out under the floating bar, so rows don't show through around it. Compose can't blur what's
        // behind a view without a library, and a soft fade to the background reads cleaner anyway.
        AnimatedVisibility(dest.isTab(), Modifier.align(Alignment.BottomCenter), enter = fadeIn(fade), exit = fadeOut(fadeFast)) {
            val bg = MaterialTheme.colorScheme.surface
            Box(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(0f to bg.copy(alpha = 0f), 0.45f to bg.copy(alpha = 0.85f), 1f to bg))
                    .navigationBarsPadding().height(104.dp),
            )
        }
        AnimatedVisibility(
            dest.isTab(), Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(move) { it } + fadeIn(fade), exit = slideOutVertically(move) { it } + fadeOut(fadeFast),
        ) {
            FloatingNav {
                Tab(Lu.House, "Home", dest?.hasRoute<HomeRoute>() == true) { nav.goTab(HomeRoute) }
                Tab(Lu.Receipt, "Activity", dest?.hasRoute<TxnsRoute>() == true) { nav.goTab(TxnsRoute()) }
                if (hasCard) Tab(Lu.Card, "Card", dest?.hasRoute<CardRoute>() == true) { nav.goTab(CardRoute) }
                Tab(Lu.Chart, "Insights", dest?.hasRoute<InsightsRoute>() == true) { nav.goTab(InsightsRoute) }
            }
        }
    }
}

/**
 * A floating pill: the selected tab is a wide labelled pill, the rest are icons. Widths are fixed per state and every
 * tab springs with the same spec, so what one tab gains the other loses on every frame: the bar never changes width.
 */
@Composable
private fun FloatingNav(content: @Composable () -> Unit) {
    Surface(
        Modifier.navigationBarsPadding().padding(bottom = 12.dp), shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 8.dp,
    ) { Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) { content() } }
}

@Composable
private fun Tab(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    // One spring drives width, colour and label together, so the pill fills as it grows instead of colouring first.
    val p by animateFloatAsState(if (selected) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "tab")
    val f = p.coerceIn(0f, 1f)
    Row(
        Modifier.width(lerp(56.dp, 124.dp, p)).height(52.dp).clip(CircleShape)
            .background(lerp(Color.Transparent, c.primary, f))
            .selectable(selected, role = Role.Tab, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        val fg = lerp(c.onSurfaceVariant, c.onPrimary, f)
        Icon(icon, if (selected) null else label, tint = fg, modifier = Modifier.size(22.dp))
        if (f > 0.4f) Text(
            label, color = fg.copy(alpha = (f - 0.4f) / 0.6f), style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** Bottom padding for a tab's scrolling list: clear of the floating bar plus a little air. */
@Composable
fun barPadding(extra: Dp = 24.dp): Dp = LocalBarSpace.current + extra
