package studio.engine

// Drafting only. This test-source utility never ingests a person's answers or certifies a gate.
data class ChapterEpisode(
    val episode: Int,
    val places: Int? = null,
    val papers: Int? = null,
    val calls: Int? = null,
    val timedMoments: Int? = null,
) {
    init {
        require(episode in 1..6) { "Expected a Chapter I episode" }
        require(listOfNotNull(places, papers, calls, timedMoments).all { it >= 0 }) { "Negative chapter count" }
    }
}

private val episodeQuestions = listOf(
    "Where did you stop?",
    "Where did you lean in?",
    "Which wait felt wrong?",
    "Which answer felt unfair?",
    "Would you have opened the next episode that night?",
)

private val seasonQuestions = listOf(
    "Which moment stayed with you the next day?",
    "When did an earlier choice matter most?",
    "What did you expect the next episode to remember?",
    "Where did the season lose you, if anywhere?",
    "What would you most want the next episode to resolve?",
)

fun blankPlaytestSheet(): String = buildString {
    appendLine("# Playtest sheet 2")
    appendLine()
    appendLine("Play on a phone, one episode a day if you can. Use a private copy.")
    appendLine("After each episode, jot down a moment or a few words. “None” is fine.")
    appendLine()
    for (page in 1..6) {
        if (page > 1) {
            appendLine()
            appendLine("""<div style="page-break-after: always; break-after: page;"></div>""")
            appendLine()
        }
        val season = page == 6
        val title = if (season) "Season" else "Episode ${page + 1}"
        appendLine("## $title · $page of 6")
        appendLine()
        if (season) {
            appendLine("After Episode 6, think back across all six episodes.")
            appendLine()
        }
        val questions = if (season) seasonQuestions else episodeQuestions
        questions.forEachIndexed { i, question ->
            appendLine("**${i + 1}. $question**")
            appendLine()
            appendLine("Answer  ·  ____________________________________________________<br>")
            appendLine("More    ·  ____________________________________________________")
            if (i < questions.lastIndex) appendLine()
        }
    }
}

fun provisionalPhase35Report(sheet: String, episodes: List<ChapterEpisode> = emptyList()): String {
    require(sheet == blankPlaytestSheet()) { "Use the exact blank playtest sheet for this provisional report" }
    val byNumber = episodes.associateBy { it.episode }
    require(byNumber.size == episodes.size) { "Duplicate chapter episode" }
    return buildString {
        appendLine("The owner's playtest sheet is unfilled. The phone playtest of Episodes 2–6 is pending.")
        appendLine()
        appendLine("# Phase 35 · Chapter I · Provisional report")
        appendLine()
        appendLine("[Blank playtest sheet](playtest-sheet-2.md) · Five episode pages and a season page.")
        appendLine()
        appendLine("Unknown means evidence is missing. The build gate and bound-pack simulation remain open.")
        appendLine()
        appendLine("## Decision ledger")
        appendLine()
        appendLine("| Flags set | Read in a later episode | Unread promises | Read but never set |")
        appendLine("| --- | --- | --- | --- |")
        appendLine("| unknown | unknown | unknown | unknown |")
        appendLine()
        appendLine("## Facts by road and interface seasons")
        appendLine()
        appendLine("Each row pairs one Episode 5 road with its Episode 6 opening and full-season twin.")
        appendLine("Road numbers are placeholders until the original runs identify each road.")
        appendLine()
        appendLine("| Road | Group membership at opening | Interface hash | Engine-only hash | Match |")
        appendLine("| --- | --- | --- | --- | --- |")
        for (road in 1..3) appendLine("| Road $road | unknown | unknown | unknown | unknown |")
        appendLine()
        appendLine("## Season campaign on bound packs")
        appendLine()
        appendLine("| Runs | Faults | Dead ends | Branches reached | Unreached branch list | CI seconds |")
        appendLine("| --- | --- | --- | --- | --- | --- |")
        appendLine("| unknown | unknown | unknown | unknown | unknown | unknown |")
        appendLine()
        appendLine("## Save sizes")
        appendLine()
        appendLine("Longest route, before compression. Largest finished episode result in bytes is unknown.")
        appendLine("Whole save in bytes with five finished episodes and one in progress is unknown.")
        appendLine()
        appendLine("## Chapter I")
        appendLine()
        appendLine("| Episode | Bound | Staged | Places | Papers | Calls | Timed moments | People still needed |")
        appendLine("| --- | --- | --- | --- | --- | --- | --- | --- |")
        for (n in 1..6) {
            val row = byNumber[n]
            val counts = listOf(row?.places, row?.papers, row?.calls, row?.timedMoments)
                .joinToString(" | ") { it?.toString() ?: "unknown" }
            val owed = if (n == 1) "Review needs unknown" else "Owner playtest pending, other needs unknown"
            appendLine("| $n | unknown | unknown | $counts | $owed |")
        }
        appendLine()
        appendLine("## Pending device and owner work")
        appendLine()
        appendLine("- Floor and reference phones, five episodes finished. Boot, thread opening, scrolling,")
        appendLine("  evidence board, search and memory at each step are pending. All figures are unknown.")
        appendLine("- Owner to play Episodes 2–6, fill the sheet privately and review the outstanding promises.")
    }
}
