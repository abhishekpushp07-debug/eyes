/** Structural coverage only. A reviewer checks the actual steps and proof requirements. */
internal fun validateBookLivePlan(books: List<List<LedgerEligibility.Definition>>, markdown: String) {
    val missing = books.asSequence().flatten().filter { "LIVE" in it.kinds }.mapTo(mutableSetOf()) { it.id }
    if (missing.isEmpty()) return

    val heading = Regex("""## (P[0-9]{2}\.[0-9]{2}) — \S.*""")
    var current: String? = null
    var body = false
    fun finish() {
        val id = current ?: return
        require(body) { "$id: empty LIVE instructions" }
        require(missing.remove(id)) { "$id: duplicate LIVE instructions" }
    }

    val required = missing.toSet()
    for (line in markdown.lineSequence()) {
        val text = line.trim()
        require(!text.startsWith("```") && !text.startsWith("~~~") && "<" !in text && !text.startsWith("[")) {
            "${missing.firstOrNull() ?: current}: use plain LIVE instructions"
        }
        if (text.startsWith('#')) {
            finish()
            current = heading.matchEntire(line.trimEnd())?.groupValues?.get(1)?.takeIf { it in required }
            body = false
        } else if (text.any(Char::isLetterOrDigit)) {
            body = true
        }
    }
    finish()
    require(missing.isEmpty()) { "${missing.joinToString()}: missing LIVE instructions" }
}
