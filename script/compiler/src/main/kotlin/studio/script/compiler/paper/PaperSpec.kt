package studio.script.compiler.paper

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.invalid
import studio.script.model.story.PaperSheet

/** The names of this phase in [ProblemCode]. Until that list carries them a problem says so in its message only. */
internal enum class PaperIssue {
    BIND_PAPER_UNKNOWN,
    BIND_PAPER_INVALID,
    STORY_PAPER_FALSE_FIT,
    STORY_PAPER_NO_GROUND,
    ;

    val code: ProblemCode get() = ProblemCode.entries.firstOrNull { it.name == name } ?: ProblemCode.BIND_INVALID

    fun at(
        ref: SourceRef,
        message: String,
    ): Problem = invalid(ref, message, code)
}

/** One `[[paper]]` block, read and sound in itself. */
internal data class PaperRecord(
    val file: AssetId,
    val sheet: PaperSheet,
    val ref: SourceRef,
)

/**
 * Table "papers" from the `[[paper]]` blocks of an episode. The writer's form is the sheet's own form with shorter names:
 * a size is `[210, 297]`, a place is `[x, y, width, height]`, and a list is named for one of its things.
 */
internal object PaperSpec {
    fun read(
        blocks: List<BindingBlock>,
        files: Set<AssetId>,
    ): Outcome<Map<AssetId, PaperSheet>> {
        val read = blocks.map { record(it, files) }
        val records = read.mapNotNull { it.getOrNull() }
        // The sheets are held against each other only when each of them is sound, so that one mistake is told once.
        val problems = read.flatMap { it.problemsOrEmpty() }.ifEmpty { PaperChecks.problems(records) }
        return if (problems.isEmpty()) Outcome.Ok(records.associate { it.file to it.sheet }) else Outcome.Err(problems)
    }

    fun table(sheets: Map<AssetId, PaperSheet>): JsonObject =
        JsonObject(
            sheets.entries.associate { (file, sheet) ->
                file.value to Json.encodeToJsonElement(PaperSheet.serializer(), sheet)
            },
        )

    private fun record(
        block: BindingBlock,
        files: Set<AssetId>,
    ): Outcome<PaperRecord> {
        val name = block[FILE].orEmpty()
        val file =
            AssetId.of(name).getOrNull()?.takeIf { it in files }
                ?: return failed(
                    PaperIssue.BIND_PAPER_UNKNOWN,
                    block,
                    "No file \"$name\" in this episode to lay a paper on",
                )
        val sheet =
            try {
                Json.decodeFromJsonElement(PaperSheet.serializer(), full(JsonObject(block.data - FILE)))
            } catch (error: IllegalArgumentException) {
                val reason =
                    error.message
                        .orEmpty()
                        .lineSequence()
                        .first()
                return failed(PaperIssue.BIND_PAPER_INVALID, block, "Paper $file: $reason")
            }
        val fault = sheet.fault() ?: return Outcome.Ok(PaperRecord(file, sheet, block.ref))
        return failed(PaperIssue.BIND_PAPER_INVALID, block, "Paper $file: check its ${WORDS.getValue(fault)}")
    }

    private fun failed(
        issue: PaperIssue,
        block: BindingBlock,
        message: String,
    ): Outcome.Err = Outcome.Err(listOf(issue.at(block.ref, message)))

    private fun full(element: JsonElement): JsonElement =
        when (element) {
            is JsonObject -> {
                JsonObject(
                    element.entries.associate { (key, value) ->
                        (LONG[key] ?: key) to
                            full(key, value)
                    },
                )
            }

            is JsonArray -> {
                JsonArray(element.map(::full))
            }

            else -> {
                element
            }
        }

    private fun full(
        key: String,
        value: JsonElement,
    ): JsonElement =
        when (key) {
            "size" -> named(key, value, SIZE)
            "place" -> named(key, value, PLACE)
            "places" -> JsonArray((value as? JsonArray).orEmpty().map { named(key, it, PLACE) })
            "layer" -> JsonObject(mapOf(LAYERS to full(value)))
            else -> full(value)
        }

    private fun named(
        key: String,
        value: JsonElement,
        names: List<String>,
    ): JsonElement {
        require(value is JsonArray && value.size == names.size) { "$key needs [${names.joinToString()}], not $value" }
        return JsonObject(names.zip(value).toMap())
    }

    private const val FILE = "file"
    private const val LAYERS = "layers"
    private val SIZE = listOf("width", "height")
    private val PLACE = listOf("x", "y", "width", "height")
    private val LONG = mapOf("feature" to "features", "light" to "relief", "dent" to "dents", "layer" to LAYERS)
    private val WORDS =
        mapOf(
            PaperSheet.Part.SIZE to "size: 20 to 1200 millimetres",
            PaperSheet.Part.FEATURES to
                "[[paper.feature]]: ids once each, every word filled in, places inside the sheet",
            PaperSheet.Part.MACHINE to "[paper.machine]",
            PaperSheet.Part.RELIEF to "[paper.light]: dent ids once each, places inside the sheet",
            PaperSheet.Part.LAYERS to "[[paper.layer]]: ids once each, places inside the sheet, from below clear",
            PaperSheet.Part.TORN to "[paper.torn]: 8 to 64 teeth between -0.25 and 0.25",
            PaperSheet.Part.FOLDS to "[paper.folds]: rising parts of the sheet between 0 and 1",
        )
}
