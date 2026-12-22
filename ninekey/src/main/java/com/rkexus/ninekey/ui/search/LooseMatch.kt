package com.rkexus.ninekey.ui.search

/**
 * Finds [query] in [text] ignoring case, spaces and punctuation, so "nova" finds "N.O.V.A. Legacy",
 * "spiderman" finds "Spider-Man 3" and "temple rush" finds "TempleRush3". Returns the matched
 * characters' range in [text] (for the highlight), or null. A query of only punctuation is looked
 * up as typed.
 */
internal fun looseMatch(text: String, query: String): IntRange? {
    val needle = buildString { query.forEach { if (it.isLetterOrDigit()) append(it.lowercaseChar()) } }
    if (needle.isEmpty()) {
        val plain = query.trim()
        if (plain.isEmpty()) return null
        val at = text.indexOf(plain, ignoreCase = true)
        return if (at < 0) null else at until at + plain.length
    }
    val kept = StringBuilder(text.length)
    val where = IntArray(text.length)
    text.forEachIndexed { i, c ->
        if (c.isLetterOrDigit()) {
            where[kept.length] = i
            kept.append(c.lowercaseChar())
        }
    }
    val at = kept.indexOf(needle)
    return if (at < 0) null else where[at]..where[at + needle.length - 1]
}
