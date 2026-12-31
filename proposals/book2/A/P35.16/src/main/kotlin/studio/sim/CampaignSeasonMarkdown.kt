package studio.sim

/** Draft body for docs/book2/campaign-season.md. Only the run owner can establish provenance. */
internal fun SeasonCampaign.Report.campaignSeasonMarkdown(): String = buildString {
    appendLine("# Season campaign · supplied observations")
    appendLine()
    appendLine("Unverified input. This draft cannot establish a real CI run or distinguish synthetic data.")
    appendLine()
    appendLine("Elapsed time: $elapsedNs ns")
    appendLine()
    appendLine("## Episode 5 road shares")
    appendLine()
    appendLine("~~~text")
    for ((road, count) in roads.toSortedMap()) {
        appendLine("${quoted(road)} = $count/${SeasonCampaign.RUNS}")
    }
    appendLine("~~~")
    for ((index, episode) in episodes.withIndex()) {
        appendLine()
        appendLine("## Episode ${index + 1}")
        appendLine()
        appendLine("~~~text")
        appendLine("Pack: ${quoted(episode.pack)}")
        appendLine("Distinct carries: ${episode.distinct}")
        appendLine("Top 20 carries (ID = count)")
        for ((id, count) in episode.common) appendLine("${quoted(id)} = $count")
        appendLine()
        appendLine("Unreached branches (ID -> condition)")
        if (episode.unreached.isEmpty()) appendLine("None")
        for ((id, condition) in episode.unreached.toSortedMap()) {
            appendLine("${quoted(id)} -> ${quoted(condition)}")
        }
        appendLine("~~~")
    }
}

// Quoted fields occupy one line. A literal \n stays distinct from LF.
private fun quoted(value: String): String = buildString {
    append('"')
    for (c in value) {
        when (c) {
            '"', '\\' -> append('\\').append(c)
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c.isISOControl() || c.isSurrogate() || c.category == CharCategory.FORMAT ||
                (c != ' ' && c.isWhitespace())
            ) {
                append("\\u").append(c.code.toString(16).padStart(4, '0'))
            } else {
                append(c)
            }
        }
    }
    append('"')
}
