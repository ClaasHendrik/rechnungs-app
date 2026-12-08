package de.chc.kontor.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.loadSvgPainter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/** Form fields and branding shared by Büro and Verwaltung. */

@Composable
fun TextIn(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth(),
           error: String? = null, warning: String? = null, singleLine: Boolean = true) {
    OutlinedTextField(value, onChange, modifier, label = { Text(label) }, singleLine = singleLine, isError = error != null,
        minLines = if (singleLine) 1 else 2,
        supportingText = (error ?: warning)?.let { t -> { Text(t, color = if (error != null) MaterialTheme.colorScheme.error else K.colors.warning) } })
}

@Composable
fun Pick(label: String, options: List<Pair<String, String>>, value: String, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        OutlinedButton({ open = true }, Modifier.fillMaxWidth()) { Text(options.firstOrNull { it.first == value }?.second ?: value, Modifier.weight(1f)) }
        DropdownMenu(open, { open = false }) {
            options.forEach { (k, l) -> DropdownMenuItem(text = { Text(l) }, onClick = { onPick(k); open = false }) }
        }
    }
}

@Composable
fun KontorLockup(height: Int = 56) {
    val painter = remember {
        val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("logos/kontor-lockup-light.svg")
        stream?.use { loadSvgPainter(it, Density(1f)) }
    }
    if (painter != null) Image(painter, "Kontor", Modifier.height(height.dp))
    else Text("Kontor", style = MaterialTheme.typography.headlineLarge)
}

