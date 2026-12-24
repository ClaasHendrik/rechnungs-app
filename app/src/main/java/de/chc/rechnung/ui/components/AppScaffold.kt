package de.chc.rechnung.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import de.chc.rechnung.ui.navigation.Screen

private data class BottomItem(val screen: Screen, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

/**
 * 743 (menu B, Claas 17.12.2026): five areas, the same on phone (bottom bar) and tablet (rail). Fixed for all
 * industries; 762: the fifth tab is „Mehr“ again (was „Betrieb“; Material: at most five bar items). Rules: docs/ui-rules.md (1, 2, 15).
 */
private val bottomItems = listOf(
    BottomItem(Screen.Home, "Start", Icons.Filled.Home),
    BottomItem(Screen.Verkauf, "Rechnungen", Icons.Filled.Description),
    BottomItem(Screen.Customers, "Kunden", Icons.Filled.People),
    BottomItem(Screen.Geld, "Geld", Icons.Filled.Euro),
    BottomItem(Screen.Betrieb, "Mehr", Icons.Filled.MoreHoriz)
)

/** Bottom bar / rail icon. */
@Composable
private fun NavIcon(item: BottomItem) {
    // 724 (decision C, Claas 10.12.2026): the small module-colour dots were removed. Testers read
    // them as "unread" badges (the common meaning of a dot on a nav icon), which they were not.
    Icon(item.icon, contentDescription = item.label)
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
    fun go(item: BottomItem) = de.chc.rechnung.ui.navigation.TabNavigation.select(navController, item.screen.route, bottomItems.map { it.screen.route })
    // 745 (option C): moving on inside an area drops the „Zurück zu“ offer for it.
    val currentRoute = currentDestination?.route
    LaunchedEffect(currentRoute, activeTab) {
        if (activeTab != null && currentRoute != null && currentRoute != activeTab) de.chc.rechnung.ui.navigation.TabNavigation.forget(activeTab)
    }
    val resumeLabel = activeTab?.takeIf { it == currentRoute }?.let { de.chc.rechnung.ui.navigation.TabNavigation.resumeLabel(it) }
    val resumeBar: @Composable () -> Unit = {
        if (resumeLabel != null && activeTab != null) ResumeBar(resumeLabel) { de.chc.rechnung.ui.navigation.TabNavigation.resume(navController, activeTab) }
    }
    if (isTablet()) {
        // Tablet: navigation rail on the left keeps the full height for content (landscape + keyboard).
        Scaffold { padding ->
            androidx.compose.foundation.layout.Row(Modifier.padding(padding)) {
                NavigationRail(containerColor = navContainer(androidx.compose.material3.NavigationRailDefaults.ContainerColor), modifier = Modifier.navRule(top = false)) {
                    androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                    bottomItems.forEach { item ->
                        NavigationRailItem(
                            colors = railItemColors(),
                            selected = isSelected(item),
                            onClick = { go(item) },
                            icon = { NavIndicator(isSelected(item), rail = true) { NavIcon(item) } },
                            // "Artikel & Leistungen" wraps onto two lines; the others fit on one.
                            label = { NavLabel { androidx.compose.material3.Text(item.label, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)) } }
                        )
                    }
                }
                androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { content(Modifier) }
                    resumeBar()
                }
            }
        }
        return
    }
    // Phone: the same five areas in the bottom bar.
    Scaffold(
        bottomBar = {
          androidx.compose.foundation.layout.Column {
            resumeBar()
            NavigationBar(containerColor = navContainer(androidx.compose.material3.NavigationBarDefaults.containerColor), modifier = Modifier.navRule(top = true)) {
                bottomItems.forEach { item ->
                    NavigationBarItem(
                        colors = barItemColors(),
                        selected = isSelected(item),
                        onClick = { go(item) },
                        icon = { NavIndicator(isSelected(item), rail = false) { NavIcon(item) } },
                        label = { NavLabel { FitText(item.label, style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), wrap = false) } }
                    )
                }
            }
          }
        }
    ) { padding ->
        content(Modifier.padding(padding))
    }
}

/** 745 (option C): „Zurück zu: <Seite>“ – one tap back to the pages the user left in this area. */
@Composable
private fun ResumeBar(label: String, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        color = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        androidx.compose.foundation.layout.Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            androidx.compose.material3.Icon(Icons.Filled.History, contentDescription = null)
            androidx.compose.material3.Text("Zurück zu: $label", modifier = Modifier.weight(1f), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            androidx.compose.material3.Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}

/* 747 (full style look): bottom bar / rail colours and the line along its edge; Material's defaults for Nordlicht II. */
@Composable
private fun navContainer(default: androidx.compose.ui.graphics.Color) = de.chc.rechnung.ui.theme.LocalLookExtras.current.navColor ?: default

@Composable
private fun Modifier.navRule(top: Boolean): Modifier {
    val c = de.chc.rechnung.ui.theme.LocalLookExtras.current.navRule ?: return this
    val w = (de.chc.rechnung.ui.theme.LocalStyleSpec.current.outline.takeIf { it > 0.dp } ?: 1.dp)
    return this.then(Modifier.drawWithContent {
        drawContent()
        val px = w.toPx()
        if (top) drawRect(c, size = androidx.compose.ui.geometry.Size(size.width, px))
        else drawRect(c, topLeft = androidx.compose.ui.geometry.Offset(size.width - px, 0f), size = androidx.compose.ui.geometry.Size(px, size.height))
    })
}

@Composable
private fun barItemColors(): androidx.compose.material3.NavigationBarItemColors {
    val x = de.chc.rechnung.ui.theme.LocalLookExtras.current
    if (x.navIndicator == null && x.navActiveContent == null && x.navContent == null) return androidx.compose.material3.NavigationBarItemDefaults.colors()
    val d = androidx.compose.material3.NavigationBarItemDefaults.colors()
    return androidx.compose.material3.NavigationBarItemDefaults.colors(
        indicatorColor = if (ownIndicator(x)) androidx.compose.ui.graphics.Color.Transparent else x.navIndicator ?: d.selectedIndicatorColor,
        selectedIconColor = x.navActiveContent ?: d.selectedIconColor,
        selectedTextColor = x.navContent ?: d.selectedTextColor,
        unselectedIconColor = x.navContent ?: d.unselectedIconColor,
        unselectedTextColor = x.navContent ?: d.unselectedTextColor
    )
}

@Composable
private fun railItemColors(): androidx.compose.material3.NavigationRailItemColors {
    val x = de.chc.rechnung.ui.theme.LocalLookExtras.current
    if (x.navIndicator == null && x.navActiveContent == null && x.navContent == null) return androidx.compose.material3.NavigationRailItemDefaults.colors()
    val d = androidx.compose.material3.NavigationRailItemDefaults.colors()
    return androidx.compose.material3.NavigationRailItemDefaults.colors(
        indicatorColor = if (ownIndicator(x)) androidx.compose.ui.graphics.Color.Transparent else x.navIndicator ?: d.selectedIndicatorColor,
        selectedIconColor = x.navActiveContent ?: d.selectedIconColor,
        selectedTextColor = x.navContent ?: d.selectedTextColor,
        unselectedIconColor = x.navContent ?: d.unselectedIconColor,
        unselectedTextColor = x.navContent ?: d.unselectedTextColor
    )
}

/* 751 (style gap audit A13): the style's own active pill – gradient (Anstoß), ring only (Noir, Neon), square corners
 * (Werk 17). Material's indicator is a plain colour, so it is switched off and the pill is drawn behind the icon in
 * Material's indicator size (bar 64 × 32 dp, rail 56 × 32 dp). Nordlicht II and styles without these slots: unchanged. */
private fun ownIndicator(x: de.chc.rechnung.ui.theme.LookExtras) = x.navIndicatorBrush != null || x.navIndicatorRing != null || x.navIndicatorRadius != null

@Composable
private fun NavIndicator(selected: Boolean, rail: Boolean, icon: @Composable () -> Unit) {
    val x = de.chc.rechnung.ui.theme.LocalLookExtras.current
    if (!selected || !ownIndicator(x)) { icon(); return }
    val brush = x.navIndicatorBrush ?: androidx.compose.ui.graphics.SolidColor(x.navIndicator ?: androidx.compose.ui.graphics.Color.Transparent)
    val ring = x.navIndicatorRing
    val radius = x.navIndicatorRadius ?: 16.dp
    androidx.compose.foundation.layout.Box(Modifier.drawBehind {
        val w = (if (rail) 56.dp else 64.dp).toPx(); val h = 32.dp.toPx(); val r = androidx.compose.ui.geometry.CornerRadius(radius.toPx())
        val tl = androidx.compose.ui.geometry.Offset((size.width - w) / 2f, (size.height - h) / 2f)
        val sz = androidx.compose.ui.geometry.Size(w, h)
        val g = x.glow
        if (x.glowNav && g != null) for (i in 5 downTo 1) {
            val gw = 8.dp.toPx() * i / 5
            drawRoundRect(g.copy(alpha = g.alpha * 0.16f), tl, sz, r, style = androidx.compose.ui.graphics.drawscope.Stroke(gw * 2))
        }
        drawRoundRect(brush, tl, sz, r)
        if (ring != null) {
            val sw = ring.first.toPx()
            drawRoundRect(ring.second, androidx.compose.ui.geometry.Offset(tl.x + sw / 2, tl.y + sw / 2), androidx.compose.ui.geometry.Size(w - sw, h - sw),
                androidx.compose.ui.geometry.CornerRadius((radius.toPx() - sw / 2).coerceAtLeast(0f)), style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
        }
    }) { icon() }
}
