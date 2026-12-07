package de.chc.rechnung.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.background
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/** Entries shown directly in the phone bottom bar; the rest sits behind "Mehr". */
private const val PHONE_PRIMARY_COUNT = 4

private val bottomItems = listOf(
    BottomItem(Screen.Home, "Home", Icons.Filled.Home),
    BottomItem(Screen.Invoices, "Rechnungen", Icons.Filled.Description),
    BottomItem(Screen.Offers, "Angebote", Icons.Filled.RequestQuote),
    BottomItem(Screen.Orders, "Aufträge", Icons.Filled.LocalShipping),
    BottomItem(Screen.Customers, "Kunden", Icons.Filled.People),
    BottomItem(Screen.Products, "Artikel & Leistungen", Icons.Filled.Inventory2),
    BottomItem(Screen.Templates, "Vordrucke", Icons.Filled.GridView),
    BottomItem(Screen.Settings, "Optionen", Icons.Filled.Settings)
)

/** Module colour as a small, muted marker next to the icon (Nordlicht II, Claas: "present but very muted"). */
@Composable
private fun NavIcon(item: BottomItem) {
    val p = de.chc.rechnung.ui.theme.AppColors.current
    val marker = when (item.screen) {
        Screen.Invoices, Screen.Customers -> p.moduleInvoices
        Screen.Offers -> p.moduleOffers
        Screen.Orders -> p.moduleOrders
        else -> null
    }
    androidx.compose.foundation.layout.Box {
        Icon(item.icon, contentDescription = item.label)
        if (marker != null) androidx.compose.foundation.layout.Box(
            Modifier.align(androidx.compose.ui.Alignment.TopEnd).offset(x = 5.dp, y = (-2).dp).size(6.dp)
                .background(marker.copy(alpha = 0.75f), androidx.compose.foundation.shape.CircleShape)
        )
    }
}

/** Navigation labels keep their size (the bar has fixed slots; larger labels get cut off); the icons carry the meaning. */
@Composable
private fun NavLabel(content: @Composable () -> Unit) {
    val d = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, minOf(d.fontScale, 1.0f))
    ) { content() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffoldWithBottomNav(navController: NavHostController, content: @Composable (Modifier) -> Unit) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    // Rules: [de.chc.rechnung.ui.navigation.TabNavigation] (721: Home is home, re-tap returns to the tab's start page).
    // backStackEntry is read so the highlight follows every navigation, also on sub-screens of a tab.
    @Suppress("UNUSED_VARIABLE") val redraw = currentDestination
    val activeTab = de.chc.rechnung.ui.navigation.TabNavigation.currentTab(navController, bottomItems.map { it.screen.route })
    fun isSelected(item: BottomItem) = item.screen.route == activeTab
    fun go(item: BottomItem) = de.chc.rechnung.ui.navigation.TabNavigation.select(navController, item.screen.route)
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
                            icon = { NavIcon(item) },
                            // "Artikel & Leistungen" wraps onto two lines; the others fit on one.
                            label = { NavLabel { androidx.compose.material3.Text(item.label, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)) } }
                        )
                    }
                }
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { content(Modifier) }
            }
        }
        return
    }
    // Phone: four main entries plus "Mehr" (Material guideline: at most five bar items).
    // 0.7.2: with Home added, the phone bar keeps Home, Rechnungen, Kunden, Aufträge; the rest sits under "Mehr".
    val phoneOrder = listOf(Screen.Home, Screen.Invoices, Screen.Customers, Screen.Orders)
    val primary = phoneOrder.mapNotNull { s -> bottomItems.firstOrNull { it.screen == s } }.take(PHONE_PRIMARY_COUNT)
    val overflow = bottomItems.filter { it !in primary }
    var showMore by remember { mutableStateOf(false) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                primary.forEach { item ->
                    NavigationBarItem(
                        selected = isSelected(item),
                        onClick = { go(item) },
                        icon = { NavIcon(item) },
                        label = { NavLabel { androidx.compose.material3.Text(item.label, maxLines = 1, softWrap = false, style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp, fontSize = 10.sp)) } }
                    )
                }
                NavigationBarItem(
                    selected = overflow.any { isSelected(it) },
                    onClick = { showMore = true },
                    icon = { Icon(Icons.Filled.MoreHoriz, contentDescription = "Mehr") },
                    label = { NavLabel { androidx.compose.material3.Text("Mehr", maxLines = 1, softWrap = false, style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)) } }
                )
            }
        }
    ) { padding ->
        content(Modifier.padding(padding))
    }
    if (showMore) {
        ModalBottomSheet(onDismissRequest = { showMore = false }) {
            overflow.forEach { item ->
                ListItem(
                    headlineContent = { androidx.compose.material3.Text(item.label) },
                    leadingContent = { Icon(item.icon, contentDescription = null) },
                    colors = if (isSelected(item)) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors(),
                    modifier = Modifier.clickable { showMore = false; go(item) }
                )
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(24.dp))
        }
    }
}
