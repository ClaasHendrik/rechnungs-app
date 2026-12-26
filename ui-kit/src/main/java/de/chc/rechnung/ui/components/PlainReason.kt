package de.chc.rechnung.ui.components

import androidx.compose.foundation.verticalScroll

/**
 * A refusal written for the user (a whole German sentence). Its text is always shown, whatever is in it – a
 * placeholder like „{Objekt}“ or a customer's name must not hide the reason.
 */
open class Refusal(message: String) : IllegalStateException(message)

/**
 * A refusal because the record can't be changed by this form any more (deleted or finished meanwhile). Its input is not offered
 * when the form is opened again, so nobody may promise that ([OneSave]).
 */
interface NotOfferedAgain

/** Why something was not saved, over the page: a whole sentence that must be read (a toast is cut off after two lines). The page and its input stay. */
@androidx.compose.runtime.Composable
fun NotSavedDialog(text: String, onClose: () -> Unit) = androidx.compose.material3.AlertDialog(
    onDismissRequest = onClose,
    title = { androidx.compose.material3.Text("Nicht gespeichert") },
    text = { androidx.compose.material3.Text(text, androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) },
    confirmButton = { androidx.compose.material3.TextButton(onClick = onClose) { androidx.compose.material3.Text("OK") } }
)

/**
 * The reason of a failure in words the user can read, or null: only a message this app wrote itself (a German
 * sentence) is shown. Messages of the system or a library are technical English („open failed: ENOENT …“).
 */
fun ownReason(e: Throwable?): String? {
    e ?: return null
    if (e is Refusal) return e.message
    // An app exception, or one of the two that require()/check()/error() throw with our texts.
    val type = e.javaClass.name
    val ours = e is IllegalArgumentException || e is IllegalStateException ||
        listOf("java.", "javax.", "android.", "kotlin", "org.").none { type.startsWith(it) }
    val m = e.message?.trim().orEmpty()
    val sentence = ours && m.length in 1..300 && m.last() in ".!?“\")" && m != "Failed requirement." &&
        !m.startsWith("For input string") && !TECHNICAL.containsMatchIn(m)
    return m.takeIf { sentence }
}

/** „[label]: our reason“, otherwise [fallback] – a whole sentence that says what happened and what to do. */
fun failureText(e: Throwable?, label: String, fallback: String): String = ownReason(e)?.let { "$label: $it" } ?: fallback

private val TECHNICAL = Regex("Exception|Error|java\\.|kotlin\\.|android\\.|org\\.json|\\bnull\\b|\\$|\\{|\\}")
