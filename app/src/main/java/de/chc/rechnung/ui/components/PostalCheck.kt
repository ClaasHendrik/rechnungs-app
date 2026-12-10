package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.PostalDirectory
import de.chc.rechnung.ui.checks.FieldCheck
import de.chc.rechnung.ui.checks.Weight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * PLZ ↔ Ort check for every address form (build 722, Claas 07.12.2026: "everywhere, entering one address with the
 * match function and another without feels inconsistent").
 *
 * The form keeps a confirmation string ([PostalDirectory.confirmationKey], stored with the record) – it is valid
 * only for exactly the PLZ/Ort it was given for.
 */
object PostalCheck {
    const val ID = "postalCity"

    fun isConfirmed(country: String, postalCode: String, city: String, confirmed: String): Boolean =
        confirmed.isNotEmpty() && confirmed == PostalDirectory.confirmationKey(country, postalCode, city)

    /**
     * The Ort shown is exactly the directory's place for this PLZ (typically filled in automatically): entering the
     * field selects it, so typing replaces it instead of appending ("ElmsteinElmstein" – guide test T03, 722).
     */
    fun selectCityOnFocus(country: String, postalCode: String, city: String): Boolean =
        city.isNotEmpty() && PostalDirectory.places(country, postalCode)?.contains(city) == true

    /** True when nothing needs the user's attention (fits, not checked, or confirmed). */
    fun ok(country: String, postalCode: String, city: String, confirmed: String): Boolean {
        val r = PostalDirectory.check(country, postalCode, city)
        return r is PostalDirectory.Result.Match || r is PostalDirectory.Result.NotChecked || isConfirmed(country, postalCode, city, confirmed)
    }

    /** The confirmation to store: kept only while it still belongs to the address as saved. */
    fun toStore(country: String, postalCode: String, city: String, confirmed: String): String =
        if (isConfirmed(country, postalCode, city, confirmed) && PostalDirectory.check(country, postalCode, city).let {
                it is PostalDirectory.Result.Mismatch || it is PostalDirectory.Result.UnknownPostalCode
            }) confirmed else ""

    /**
     * The rule for the form's check list. Weight MUST: a form is not saved while PLZ and Ort don't fit – the way out
     * is the button „Meine Eingabe ist richtig“ right under the fields, never a silent "Trotzdem speichern".
     */
    fun fieldCheck(country: String, postalCode: String, city: String, confirmed: String, field: String = "PLZ / Ort"): FieldCheck {
        val r = PostalDirectory.check(country, postalCode, city)
        val msg = PostalDirectory.message(r, postalCode) ?: ""
        return FieldCheck(ID, field, "$msg Falls die Adresse stimmt: „Meine Eingabe ist richtig“ antippen.", Weight.MUST, ok(country, postalCode, city, confirmed))
    }
}

/** Loads the bundled directory once (off the main thread) and tells the caller when it is ready. */
@Composable
fun rememberPostalDirectoryReady(): Boolean {
    val context = LocalContext.current.applicationContext
    val ready by produceState(PostalDirectory.isLoaded) {
        if (!PostalDirectory.isLoaded) withContext(Dispatchers.IO) { PostalDirectory.init(context) }
        value = true
    }
    return ready
}

/**
 * Shown right under a PLZ/Ort row:
 *  - Ort empty and PLZ known with one place → the Ort is filled in (never overwrites anything typed).
 *  - Ort empty and several places → buttons to pick one.
 *  - PLZ and Ort don't fit / PLZ unknown → what the directory says, buttons with its places and „Meine Eingabe ist richtig“.
 *  - Confirmed → a quiet note with the option to take the confirmation back.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostalCityHint(
    country: String,
    postalCode: String,
    city: String,
    confirmed: String,
    onCity: (String) -> Unit,
    onConfirmed: (String) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val ready = rememberPostalDirectoryReady()
    if (!ready || !enabled) return
    LaunchedEffect(postalCode, country) {
        PostalDirectory.autoFill(country, postalCode, city)?.let(onCity)
    }
    val result = PostalDirectory.check(country, postalCode, city)
    val isConfirmed = PostalCheck.isConfirmed(country, postalCode, city, confirmed)
    val places = PostalDirectory.suggestions(country, postalCode)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when {
            city.isBlank() && places.size > 1 -> {
                Text("Orte zu PLZ ${postalCode.trim()}:", style = MaterialTheme.typography.bodySmall)
                PlaceChips(places, onCity)
            }
            (result is PostalDirectory.Result.Mismatch || result is PostalDirectory.Result.UnknownPostalCode) && isConfirmed -> {
                Text("✓ Von Ihnen als richtig bestätigt (das PLZ-Verzeichnis kennt diese Kombination nicht).", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { onConfirmed("") }) { Text("Bestätigung zurücknehmen") }
            }
            result is PostalDirectory.Result.Mismatch || result is PostalDirectory.Result.UnknownPostalCode -> {
                Text(
                    PostalDirectory.message(result, postalCode).orEmpty(),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall
                )
                if (result is PostalDirectory.Result.Mismatch) {
                    Text("Ort übernehmen:", style = MaterialTheme.typography.bodySmall)
                    PlaceChips(result.places.take(6), onCity)
                }
                OutlinedButton(
                    onClick = { onConfirmed(PostalDirectory.confirmationKey(country, postalCode, city)) },
                    modifier = Modifier.padding(top = 2.dp).actionButton()
                ) { Text("Meine Eingabe ist richtig") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceChips(places: List<String>, onCity: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        places.forEach { p -> SuggestionChip(onClick = { onCity(p) }, label = { Text(p) }) }
    }
}
