package com.takakoi.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.takakoi.app.ui.account.AccountScreen
import com.takakoi.app.ui.categories.CategoriesScreen
import com.takakoi.app.ui.edit.EditScreen
import com.takakoi.app.ui.home.HomeScreen
import com.takakoi.app.ui.txns.TxnsScreen
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object TxnsRoute
@Serializable object CategoriesRoute
@Serializable data class AccountRoute(val id: String)
@Serializable data class EditRoute(val id: String)

@Composable
fun AppNav() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = HomeRoute) {
        composable<HomeRoute> { HomeScreen(nav) }
        composable<TxnsRoute> { TxnsScreen(nav) }
        composable<CategoriesRoute> { CategoriesScreen(nav) }
        composable<AccountRoute> { AccountScreen(it.toRoute<AccountRoute>().id, nav) }
        composable<EditRoute> { EditScreen(it.toRoute<EditRoute>().id, nav) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppNavBar(nav: NavHostController) {
    val dest = nav.currentBackStackEntryAsState().value?.destination
    fun go(route: Any) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true; restoreState = true
    }
    ShortNavigationBar {
        ShortNavigationBarItem(selected = dest?.hasRoute<HomeRoute>() == true, onClick = { go(HomeRoute) },
            icon = { Icon(Icons.Rounded.Home, null) }, label = { Text("Home") })
        ShortNavigationBarItem(selected = dest?.hasRoute<TxnsRoute>() == true, onClick = { go(TxnsRoute) },
            icon = { Icon(Icons.AutoMirrored.Rounded.ReceiptLong, null) }, label = { Text("Activity") })
        ShortNavigationBarItem(selected = dest?.hasRoute<CategoriesRoute>() == true, onClick = { go(CategoriesRoute) },
            icon = { Icon(Icons.Rounded.Category, null) }, label = { Text("Categories") })
    }
}
