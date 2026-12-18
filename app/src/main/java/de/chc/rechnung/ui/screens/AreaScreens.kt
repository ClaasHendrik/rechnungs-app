package de.chc.rechnung.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import de.chc.rechnung.ui.components.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/*
 * 743 (menu B, Claas 17.12.2026, docs/ui-rules.md): the area pages of level 0 – Verkauf, Geld, Betrieb. Each is a
 * sectioned list (never a second bottom bar) that opens the existing screens. Planned modules are not listed until
 * they are released; switched-off modules (e.g. Zeiten & Projekte) are left out by the caller.
 */

/** One entry of an area page. */
data class AreaEntry(val title: String, val subtitle: String, val icon: ImageVector? = null, val onClick: () -> Unit)

/** A titled group of entries; a null title shows the entries without a heading. */
data class AreaSection(val title: String?, val entries: List<AreaEntry>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AreaScreen(title: String, intro: String, sections: List<AreaSection>) {
    Scaffold(topBar = { TopAppBar(title = { Text(title) }) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 760.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(intro, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                sections.filter { it.entries.isNotEmpty() }.forEach { section ->
                    section.title?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    section.entries.forEach { AreaCard(it) }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun AreaCard(entry: AreaEntry) {
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth().clickable(onClick = entry.onClick)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            entry.icon?.let { Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
            Column(Modifier.weight(1f)) {
                Text(entry.title, fontWeight = FontWeight.Bold)
                Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}
