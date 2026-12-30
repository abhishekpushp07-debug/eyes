package studio.script.cli.story

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.kernel.SourceRef
import studio.script.cli.DiffKind
import studio.script.cli.UNSAID
import studio.script.cli.adviceOn
import studio.script.cli.chapters
import studio.script.cli.fresh
import studio.script.cli.json
import studio.script.cli.known
import studio.script.cli.knownCode
import studio.script.cli.name
import studio.script.cli.pageJson
import studio.script.cli.place
import studio.script.cli.spot
import studio.script.cli.strange
import studio.script.cli.table
import studio.script.cli.tell
import studio.script.cli.waiting

private const val STUCK =
    "It has moved in, but a robot that played it did not come to its end. Look first at what you have answered: " +
        "whatever is meant may still leave the player without a way on. If it is not that, the mistake is the studio's."
private const val UNFAIR =
    "It has moved in, but on some road the player cannot answer a question he comes to. Settle that first."
private const val TRIED = "This was only a try: nothing has changed, and playing it to its end was not tried."

/**
 * Who has to do what before the story can be played, and whether it can be played already. For the writer, the one who makes
 * the pictures and the studio, in this order. It holds codes, places and counts and no word of the story.
 */
internal class MovePage(
    private val moved: Moved,
    private val dry: Boolean = false,
    /** It has moved in, and still a robot could not play it to its end. */
    private val stuck: Boolean = false,
) {
    private val intake = moved.fits?.intake
    private val noticed = moved.fits?.noticed.orEmpty()
    private val made =
        moved.fits
            ?.toMake
            .orEmpty()
            .map { it.kind to it.place.spot() }
    private val waits =
        intake?.waiting().orEmpty().map { (need, phase) -> "${need.known()} (phase $phase)" to need.spot() } +
            intake?.fresh().orEmpty().map { (need, thing) -> need.strange(thing) to need.spot() }

    private val unbound =
        moved.fits
            ?.unbound
            .orEmpty()
            .map { it.known() to it.spot() }

    val headline: String
        get() {
            val first =
                when {
                    moved.refused -> "It cannot be played tonight. Nothing has moved in and nothing has changed."
                    dry && moved.unfair -> "On some road the player cannot answer a question he comes to. $TRIED"
                    dry -> "The chapters fit. $TRIED"
                    moved.unfair -> UNFAIR
                    stuck -> STUCK
                    else -> "It can be played tonight."
                }
            val counts =
                listOfNotNull(
                    tell(moved.faults.size, "line to mend", "lines to mend"),
                    tell(moved.questions.size, "question for the writer", "questions for the writer"),
                    tell(made.size, "picture or sound to make", "pictures and sounds to make"),
                    tell(
                        (waits + unbound).map { it.first }.distinct().size,
                        "thing plays as plain text",
                        "things play as plain text",
                    ),
                )
            return (listOf(first) + counts).joinToString(" ")
        }

    /** Which chapters came and what stayed behind, so that nobody finds out later. Null when the folder was not read to its end. */
    val found: String?
        get() {
            val read = moved.found.chapters ?: return null
            val chapters = read.singleOrNull()?.let { "chapter $it" } ?: "chapters ${read.joinToString()}"
            val aside =
                listOf(
                    tell(moved.found.aside.files, "file", "files"),
                    tell(moved.found.aside.folders, "folder", "folders"),
                )
            val left = aside.filterNotNull().joinToString(" and ") { it.removeSuffix(".") }
            val first = if (read.isEmpty()) "No chapter was read." else "Read from the folder: $chapters."
            return if (left.isEmpty()) first else "$first Left aside and not played: $left."
        }

    fun text(): String =
        buildString {
            appendLine(headline)
            found?.let { appendLine().appendLine(it) }
            table(
                "Lines to mend first",
                "What to do",
                moved.faults.map {
                    "${adviceOn(it.code)} `${knownCode(it.code)}`" to
                        it.ref.spot()
                },
            )
            questions()
            table(
                "What the studio wonders about",
                "What",
                noticed.map { adviceOn(it.code) to it.ref.spot() },
            )
            versions()
            table("Pictures and sounds to make", "What", made)
            table(UNSAID, "What", unbound)
            table("These wait for a phase and play as plain text until then", "What", waits)
            table(
                "Your own rules that do not hold",
                "Rule",
                intake?.brokenRules.orEmpty().map { it.name() to it.place() },
            )
            chapters(intake?.chapters.orEmpty())
        }

    private fun StringBuilder.versions() {
        val versions = moved.found.versions.values
        if (versions.isEmpty()) return
        appendLine().appendLine("## Chapters that were written anew").appendLine()
        for (version in versions) {
            val lines = "${version.name.known()}: ${version.fresh.size} lines are new, ${version.gone.size} are gone."
            appendLine("- $lines ${version.players()}")
        }
    }

    private fun NewVersion.players() =
        when (saves) {
            null -> "What it does to a game in the middle of it is known when it compiles."
            DiffKind.SAME, DiffKind.TEXT -> "Whoever is in the middle of it plays on from the same place."
            DiffKind.STRUCTURE -> "Whoever is in the middle of it starts it again and keeps what he found before."
            DiffKind.BREAKING -> "Whoever has played it may miss something later. Look at this before it goes out."
        }

    private fun StringBuilder.questions() {
        if (moved.questions.isEmpty()) return
        appendLine().appendLine("## Questions for the writer").appendLine()
        appendLine("How to answer: docs/questions.md. Nobody has to, unless it says that this one stops the evening.")
        for (question in moved.questions) {
            val ask = question.ask
            val also =
                question.doubt.also
                    ?.let { ", see also ${it.shown()}" }
                    .orEmpty()
            appendLine().appendLine("**${question.doubt.ref.shown()}**$also · mark `${question.id}`").appendLine()
            appendLine(ask.words).appendLine()
            for (choice in ask.choices) appendLine("- $choice")
            appendLine().appendLine(
                if (question.stops) "This stops the evening." else "If nobody answers: ${ask.otherwise}",
            )
        }
    }

    /** The same for a program. */
    fun json(): String {
        val page =
            buildJsonObject {
                put("headline", headline)
                put("playable", if (dry) null else !moved.refused && !moved.unfair && !stuck)
                moved.found.run {
                    put("read", JsonArray(chapters.orEmpty().map(::JsonPrimitive)))
                    put("aside", aside.json())
                }
                put("mend", JsonArray(moved.faults.map { it.json() }))
                put("questions", JsonArray(moved.questions.map { it.json() }))
                put("wonders", JsonArray(noticed.map { it.json() }))
                put(
                    "versions",
                    JsonArray(
                        moved.found.versions.values
                            .map { it.json() },
                    ),
                )
                put("make", moved.fits.made())
                put("wait", JsonArray(intake?.waiting().orEmpty().map { (need, phase) -> need.json("phase" to phase) }))
                put("unbound", moved.fits.open())
                put("new", JsonArray(intake?.fresh().orEmpty().map { (need, thing) -> need.json("thing" to thing) }))
            }
        return pageJson.encodeToString(JsonObject.serializer(), page) + "\n"
    }

    private fun Fits?.made(): JsonArray {
        val needs = this?.toMake.orEmpty()
        return JsonArray(needs.map { buildJsonObject { put("kind", it.kind).also { _ -> place(it.place) } } })
    }

    private fun Fits?.open(): JsonArray {
        val needs = this?.unbound.orEmpty()
        return JsonArray(needs.map { it.json() })
    }

    private fun Aside.json() =
        buildJsonObject {
            put("files", files)
            put("folders", folders)
        }

    private fun Doubt.json(more: JsonObjectBuilder.() -> Unit = {}): JsonObject =
        buildJsonObject {
            put("code", knownCode(code))
            place(ref)
            also?.let { other -> put("also", buildJsonObject { place(other) }) }
            more()
        }

    private fun NewVersion.json() =
        buildJsonObject {
            put("chapter", name.known())
            put("new", fresh.size)
            put("gone", gone.size)
            put("saves", saves?.name)
        }

    private fun Question.json() =
        doubt.json {
            put("id", id)
            put("stops", stops)
        }

    /** Of what kept the chapters out nothing plays as it stands, whatever its question says of other evenings. */
    private val Question.stops: Boolean get() = moved.refused || ask.stops

    private fun JsonObjectBuilder.place(ref: SourceRef) {
        put("file", ref.file.known())
        put("line", ref.line)
    }

    private fun SourceRef.shown() = "${file.known()}, line $line"

    /** Chapter and line. What stands in no chapter belongs to all of them. */
    private fun SourceRef.spot(): Pair<Int, Int> {
        val number =
            moved.found.called[file.substringAfterLast('/')] ?: chapter
                .find(file)
                ?.groupValues
                ?.last()
                ?.toInt()
        return (number ?: EVERY) to line
    }

    /** A file is named only when its name is one of the studio's own. A chapter that she has named herself has its number. */
    private fun String.known(): String {
        val name = substringAfterLast('/')
        return when {
            own.matches(name) || name in places || name.startsWith("the file called ") ||
                name.startsWith("the folder called ") -> name

            else -> moved.found.called[name]?.let { "chapter $it" } ?: "title"
        }
    }

    private companion object {
        const val EVERY = 0
        val chapter = Regex("""\be([0-9]+)\.""")
        val own = Regex("""e[0-9]+\.(?:txt|story|bind\.toml)""")
        val places =
            setOf(
                "title.toml",
                "cast.toml",
                "phones.toml",
                "SHA256SUMS",
                "the folder",
                "a file without a number in its name",
            )
    }
}
