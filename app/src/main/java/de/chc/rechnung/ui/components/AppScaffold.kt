package de.chc.rechnung.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import de.chc.rechnung.ui.navigation.Screen

private data class BottomItem(val screen: Screen, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val bottomItems = listOf(
    BottomItem(Screen.Invoices, "Rechnungen", Icons.Filled.Description),
    BottomItem(Screen.Offers, "Angebote", Icons.Filled.RequestQuote),
    BottomItem(Screen.Orders, "Aufträge", Icons.Filled.LocalShipping),
    BottomItem(Screen.Customers, "Kunden", Icons.Filled.People),
    BottomItem(Screen.Products, "Produkte", Icons.Filled.Inventory2),
    BottomItem(Screen.Templates, "Vordrucke", Icons.Filled.GridView),
    BottomItem(Screen.Settings, "Optionen", Icons.Filled.Settings)
)

@Composable
fun AppScaffoldWithBottomNav(navController: NavHostController, content: @Composable (Modifier) -> Unit) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    fun isSelected(item: BottomItem) = currentDestination?.hierarchy?.any { it.route == item.screen.route } == true
    fun go(item: BottomItem) {
        navController.navigate(item.screen.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    if (isTablet()) {
        // Tablet: navigation rail on the left keeps the full height for content (landscape + keyboard).
        Scaffold { padding ->
            androidx.compose.foundation.layout.Row(Modifier.padding(padding)) {
                NavigationRail {
                    androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                    bottomItems.forEach { item ->
                        NavigationRailItem(
                            selected = isSelected(item),
                            onClick = { go(item) },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { androidx.compose.material3.Text(item.label, maxLines = 1, softWrap = false, style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)) }
                        )
                    }
                }
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { content(Modifier) }
            }
        }
        return
    }
    Scaffold(
        bottomBar = {
            NavigationBar {
                bottomItems.forEach { item ->
                    NavigationBarItem(
                        selected = isSelected(item),
                        onClick = { go(item) },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { androidx.compose.material3.Text(item.label, maxLines = 1, softWrap = false, style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)) }
                    )
                }
            }
        }
    ) { padding ->
        content(Modifier.padding(padding))
    }
}
