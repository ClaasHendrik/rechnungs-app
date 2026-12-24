package de.chc.rechnung.ui.components

/**
 * The reason of a failure in words the user can read, or null: only a message this app wrote itself (a German
 * sentence) is shown. Messages of the system or a library are technical English („open failed: ENOENT …“).
 */
fun ownReason(e: Throwable?): String? {
    e ?: return null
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
