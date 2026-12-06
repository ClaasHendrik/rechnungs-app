package de.chc.kontor.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** White card with hairline border (Nordlicht II "surface-raised"). */
@Composable
fun Card(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(K.colors.card, RoundedCornerShape(12.dp))
            .border(1.dp, K.colors.hairline, RoundedCornerShape(12.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** Label / value row in detail views. */
@Composable
fun Field(label: String, value: String, mono: Boolean = false) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, Modifier.width(150.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium.let { if (mono) it.copy(fontFamily = DmMono) else it })
    }
}

/** Status: icon + word + colour, never colour alone (tablet rule, 0.8.2). */
enum class Status(val label: String) {
    PAID("Bezahlt"), OPEN("Offen"), OVERDUE("Überfällig"), DRAFT("Entwurf"), CANCELLED("Storniert"), STORNO("Stornorechnung"),
    IMPORTED("Importiert"), ACCEPTED("Angenommen"), REJECTED("Abgelehnt"), EXPIRED("Abgelaufen"), CONFIRMED("Bestätigt"),
    ON_THE_WAY("Unterwegs"), DELIVERED("Geliefert"), INFO("Info"),
}

@Composable
fun StatusLabel(s: Status, text: String = s.label) {
    val c = K.colors
    val (color, icon) = when (s) {
        Status.PAID, Status.ACCEPTED, Status.DELIVERED -> c.success to Icons.Outlined.CheckCircle
        Status.OVERDUE, Status.REJECTED -> c.danger to Icons.Outlined.ErrorOutline
        Status.OPEN, Status.CONFIRMED -> c.warning to Icons.Outlined.Schedule
        Status.DRAFT -> c.subtle to Icons.Outlined.EditNote
        Status.CANCELLED, Status.STORNO, Status.EXPIRED -> c.subtle to Icons.Outlined.HighlightOff
        Status.ON_THE_WAY -> c.info to Icons.Outlined.LocalShipping
        Status.IMPORTED -> c.subtle to Icons.Outlined.Description
        Status.INFO -> c.info to Icons.Outlined.Info
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

/** A row in a master list; selected rows get the muted coral tint like the tablet. */
@Composable
fun ListRow(selected: Boolean, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), content = content,
    )
}

@Composable
fun RowScope.TwoLines(title: String, subtitle: String, weight: Float = 1f) {
    Column(Modifier.weight(weight)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Amount(text: String, modifier: Modifier = Modifier, bold: Boolean = false) =
    Text(text, modifier.widthIn(min = 90.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyLarge, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, focus: FocusRequester? = null, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth().let { if (focus != null) it.focusRequester(focus) else it },
        placeholder = { Text(placeholder) }, singleLine = true, leadingIcon = { Icon(Icons.Outlined.Search, null) },
        shape = RoundedCornerShape(10.dp),
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun <T> Chips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    // Wraps onto a second line instead of squashing the last chip on narrow windows.
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (o in options) FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) })
    }
}

/** List | detail side by side, like the tablet in landscape. */
@Composable
fun MasterDetail(
    list: @Composable ColumnScope.() -> Unit,
    detail: @Composable ColumnScope.() -> Unit,
    listWidthFraction: Float = 0.42f,
) {
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxHeight().weight(listWidthFraction).padding(end = 12.dp), content = list)
        Box(Modifier.fillMaxHeight().width(1.dp).background(K.colors.hairline))
        Column(Modifier.fillMaxHeight().weight(1f - listWidthFraction).padding(start = 16.dp), content = detail)
    }
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun Dot(color: Color) = Box(Modifier.size(8.dp).background(color.copy(alpha = 0.75f), CircleShape))

@Composable
fun Divider() = HorizontalDivider(color = K.colors.hairline)

@Composable
fun SectionHeader(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))

/** Help text under a screen title ("Help in plain words on every screen", spec 4.4). */
@Composable
fun HelpLine(text: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Info, null, tint = K.colors.info, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

fun LazyListScope.spacer(h: Int = 8) = item { Spacer(Modifier.height(h.dp)) }

@Composable
fun LazyList(modifier: Modifier = Modifier, listState: androidx.compose.foundation.lazy.LazyListState? = null, content: LazyListScope.() -> Unit) =
    LazyColumn(modifier.fillMaxWidth(), state = listState ?: androidx.compose.foundation.lazy.rememberLazyListState(), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)

/** A8: screen help (PC wording) – shown unless switched off in the "Ansicht" menu. */
@Composable
fun ScreenHelp(state: AppState, text: String) { if (state.showHelp) HelpLine(text) }

/**
 * A8: registers the visible list for ↑/↓ and keeps the selected row in view. Returns the list state for [LazyList].
 * [offset] = number of non-row items before the rows (headers).
 */
@Composable
fun rememberNavList(state: AppState, ids: List<Long>, selected: Long?, offset: Int = 0, select: (Long) -> Unit): androidx.compose.foundation.lazy.LazyListState {
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    state.listNav = AppState.ListNav(ids, selected, select)
    androidx.compose.runtime.LaunchedEffect(selected) {
        val i = ids.indexOf(selected)
        if (i >= 0) {
            val visible = ls.layoutInfo.visibleItemsInfo.map { it.index }
            if ((i + offset) !in visible) ls.animateScrollToItem((i + offset - 2).coerceAtLeast(0))
        }
    }
    return ls
}
