package studio.script.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.script.cli.story.Aside
import studio.script.compiler.check.RuleResult
import studio.script.compiler.report.Need
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import studio.script.compiler.report.unsaid
import studio.script.compiler.report.words

/** For the writer. It starts with what to do and prints fixed sentences, chapters and lines, never a word of the story. */
internal fun intakePage(
    intake: Intake,
    aside: Aside,
): String =
    buildString {
        appendLine("# What to do").appendLine().appendLine(headline(intake))
        aside.words()?.let { appendLine().appendLine("Left aside and not read: $it. $ONLY_THERE") }
        findings("Lines I cannot read", intake.unread)
        if (intake.unread.isNotEmpty() && intake.doubtful.isNotEmpty()) {
            appendLine().appendLine("Mend those first. Some of the next places may be right once they can be read.")
        }
        findings("Places that need a look", intake.doubtful)
        table(
            "Nobody has built these yet",
            "What",
            intake.fresh().map { (need, thing) ->
                need.strange(thing) to
                    need.spot()
            },
        )
        if (intake.fresh().any { it.first.kind == NeedKind.PROMPT }) appendLine().appendLine(TOOL_WORDS)
        findings("Questions for you", intake.questions)
        table("Your own rules that do not hold", "Rule", intake.brokenRules.map { it.name() to it.place() })
        table(
            "These wait, and play as plain text until their phase",
            "What",
            intake.waiting().map { (need, phase) -> "${need.known()} (phase $phase)" to need.spot() },
        )
        val (unsaid, playing) = intake.playing().partition { it.unsaid }
        table(UNSAID, "What", unsaid.map { it.known() to it.spot() })
        table("These play", "What", playing.map { it.known() to (it.episode to NONE) })
        chapters(intake.chapters)
    }

internal fun headline(intake: Intake): String {
    if (intake.chapters.isEmpty()) return "There is no chapter in this folder. The first one belongs in e01/e01.txt."
    val parts =
        listOfNotNull(
            tell(intake.unread.size, "line I cannot read", "lines I cannot read"),
            tell(intake.doubtful.size, "place needs a look", "places need a look"),
            tell(
                intake.fresh().distinctBy { it.second }.size,
                "thing nobody has built",
                "things nobody has built",
            ),
            tell(intake.questions.size, "question for you", "questions for you"),
            tell(intake.brokenRules.size, "of your own rules does not hold", "of your own rules do not hold"),
            tell(intake.waiting().distinctBy { (need) -> need.kind to need.name }.size, "thing waits", "things wait"),
        )
    return if (parts.isEmpty()) "Everything plays." else parts.joinToString(" ") + " The rest plays."
}

private const val ONLY_THERE = "Chapter 2 is read from e02/e02.txt and from nowhere else, and so on for the others."

/** "2 files and 1 folder", or null when nothing was left aside. */
internal fun Aside.words(): String? =
    listOfNotNull(tell(files, "file", "files"), tell(folders, "folder", "folders"))
        .joinToString(" and ") { it.removeSuffix(".") }
        .ifEmpty { null }

internal fun tell(
    count: Int,
    one: String,
    several: String,
): String? = if (count == NONE) null else "$count ${if (count == SINGLE) one else several}."

/** What nobody knows, each thing with a number in place of its name, for the name is a word of the story. */
internal fun Intake.fresh(): List<Pair<Need, Int>> {
    val new = needs.filter { it.state == NeedState.New }
    val things = new.map { it.kind to it.name }.distinct()
    return new.map { it to things.indexOf(it.kind to it.name).inc() }
}

private fun Intake.playing() = needs.filter { it.state == NeedState.Ready }

internal fun Intake.waiting() =
    needs.mapNotNull { need ->
        (need.state as? NeedState.Planned)?.let {
            need to it.phase
        }
    }

/** A row, its chapter and its line. */
internal fun Need.spot() = episode to ref.line

internal fun Need.strange(thing: Int) = "Thing $thing: a ${kind.name.lowercase()} of a kind nobody knows"

internal fun Need.known() = words ?: "${kind.name.lowercase()} `$name`"

internal fun RuleResult.name(): String {
    val kind = id.substringBefore('.')
    return id.takeIf { kind in ruleKinds && ruleTail.matches(id.removePrefix(kind)) } ?: "rule"
}

internal fun RuleResult.place() = (episode ?: NONE) to NONE

private fun StringBuilder.findings(
    title: String,
    findings: List<Finding>,
) = table(
    title,
    "What to do",
    findings.map {
        "${adviceOn(it.code)} `${knownCode(it.code)}`" to (it.chapter to it.line)
    },
)

internal fun StringBuilder.table(
    title: String,
    head: String,
    rows: List<Pair<String, Pair<Int, Int>>>,
) {
    if (rows.isEmpty()) return
    appendLine().appendLine("## $title").appendLine()
    appendLine("| $head | Times | Chapter and lines |").appendLine("| --- | ---: | --- |")
    for ((what, places) in rows.groupBy({ it.first }, { it.second })) {
        appendLine("| $what | ${places.size} | ${where(places)} |")
    }
}

private fun where(places: List<Pair<Int, Int>>): String =
    places.groupBy({ it.first }, { it.second }).entries.joinToString("; ") { (chapter, lines) ->
        val known = lines.filter { it != NONE }.distinct().sorted()
        val name = if (chapter == NONE) "all" else "$chapter"
        if (known.isEmpty()) name else "$name: ${known.joinToString()}"
    }

internal fun StringBuilder.chapters(chapters: List<LooseChapter>) {
    if (chapters.isEmpty()) return
    appendLine().appendLine("## The chapters").appendLine()
    appendLine("| Chapter | ${numbers(chapters.first().counts).keys.joinToString(" | ")} |")
    appendLine("| ---: | ${numbers(chapters.first().counts).keys.joinToString(" | ") { "---:" }} |")
    for (chapter in chapters) {
        appendLine(
            "| ${chapter.number} | ${numbers(chapter.counts).values.joinToString(" | ")} |",
        )
    }
}

private fun numbers(counts: LooseCounts): Map<String, Int> =
    with(counts) {
        mapOf(
            "Lines" to lines,
            "Messages" to messages,
            "Questions" to questions,
            "Answers" to answers,
            "Phone pieces" to pieces,
            "Pictures" to pictures,
            "Voice notes" to voiceNotes,
            "Films" to films,
            "Notes" to notes,
        )
    }

/** The same for a program: every single place, under the same six heads. */
internal fun intakeJson(
    intake: Intake,
    aside: Aside,
): String {
    val result =
        buildJsonObject {
            put("headline", headline(intake))
            put("aside", aside.json())
            put("unread", JsonArray(intake.unread.map { it.json() }))
            put("doubtful", JsonArray(intake.doubtful.map { it.json() }))
            put("new", JsonArray(intake.fresh().map { (need, thing) -> need.json("thing" to thing) }))
            put("questions", JsonArray(intake.questions.map { it.json() }))
            put("brokenRules", JsonArray(intake.brokenRules.map { it.json() }))
            put("waiting", JsonArray(intake.waiting().map { (need, phase) -> need.json("phase" to phase) }))
            put("playing", JsonArray(intake.playing().map { it.json() }))
            put("chapters", JsonArray(intake.chapters.map { it.json() }))
        }
    return pageJson.encodeToString(JsonObject.serializer(), result) + "\n"
}

internal fun Aside.json() =
    buildJsonObject {
        put("files", files)
        put("folders", folders)
    }

private fun Finding.json() =
    buildJsonObject {
        put("code", knownCode(code))
        put("chapter", chapter)
        put("line", line)
    }

internal fun Need.json(number: Pair<String, Int>? = null) =
    buildJsonObject {
        put("kind", kind.name)
        if (state != NeedState.New) put("name", name)
        number?.let { (what, value) -> put(what, value) }
        put("chapter", episode)
        put("line", ref.line)
    }

private fun RuleResult.json() =
    buildJsonObject {
        put("rule", name())
        put("chapter", episode)
    }

private fun LooseChapter.json() =
    buildJsonObject {
        put("chapter", number)
        for ((name, count) in numbers(counts)) put(name.lowercase().replace(' ', '_'), count)
    }

private const val TOOL_WORDS =
    "Is one of the prompts a tool the phone has? Then name its word in RULES.md, as in `Tools: FIND search, CLOCK clock`."
internal const val UNSAID = "These play as plain text until a binding says how, see docs/bindings/needs.md"
private const val NONE = 0
private const val SINGLE = 1
internal val pageJson = Json { prettyPrint = true }
private val ruleKinds =
    setOf("clue", "guard", "rules", "require-message", "require-text", "min-per-episode", "min-average", "count-cards")
private val ruleTail = Regex("""|\.(?:[0-9]+|input|proof|ledger)""")
