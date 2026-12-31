package studio.surfaces

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.kernel.AssetId
import studio.kernel.StoryDate
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.Sitting

/**
 * A question of the small hearing. With a [move] it takes a paper, or proofs of so many [voices], and [note] holds the words it
 * stands on. One that [closes] stays open beside what is asked after it, until the question with that number.
 */
internal class HearingQuestion(
    val def: InteractionDef,
    val move: Sitting.MoveKind? = null,
    val note: JsonObject = JsonObject(emptyMap()),
    val voices: Int = 1,
    val closes: Int? = null,
)

internal val gateBook = AssetId("gatebook")
internal val ticket = AssetId("ticket")
internal const val GATE_BOOK = "Gate book"
internal const val TICKET = "Weighbridge ticket"

private const val SECOND = 2
private const val TWO_VOICES = 2

/** The second line of the gate book, and the claim it answers. */
internal val vanLine = Target.Line(gateBook, SECOND)
internal val atHome = ClaimId("home")
internal const val AT_HOME = "I was at home."

private val pages =
    mapOf(
        gateBook to (GATE_BOOK to listOf("20:41, in, one handcart", "21:12, in, one van", "21:30, gate locked")),
        ticket to (TICKET to listOf("One van, 21:12, gross 2,140 kg.")),
    )

internal val hearingPages: Map<String, JsonObject> =
    pages.entries.associate { (id, page) ->
        "doc.${id.value}" to
            buildJsonObject {
                put("template", "note")
                putJsonArray("pages") { add(page.second.joinToString("\n")) }
            }
    }

internal fun hearingFiles(header: PackHeader): FileDirectory {
    val origin = FileOrigin(header.season, header.episode)
    val files =
        pages.map { (id, page) ->
            val details = FileDetails(FOLDER, page.first, checkNotNull(StoryDate.parse("1 Mar 2028").getOrNull()))
            FileDef(id, details, FileContent.Document(id.value, origin, page.second.size), FileVisibility.Always)
        }
    return FileDirectory(listOf(FileFolder(FOLDER, "Papers")), files)
}

/** Asks for a paper against one of the [claims]. Each of the [papers] is an answer the writer has foreseen, with this [result]. */
internal fun paperQuestion(
    vararg papers: Target,
    claims: Map<ClaimId, String> = mapOf(atHome to AT_HOME),
    result: ChoiceResult = ChoiceResult.RIGHT,
): HearingQuestion {
    val options =
        claims.keys.flatMap { claim ->
            papers.map { OptionDef("$claim $it", result = result, targets = listOf(Target.Against(claim, it))) }
        }
    val note =
        buildJsonObject {
            putJsonArray("claim") {
                for ((claim, words) in claims) {
                    addJsonObject {
                        put("id", claim.value)
                        put("from", "message(nell, 10:03, \"$words\")")
                    }
                }
            }
        }
    val def = InteractionDef(Presentation.TOOL, "exhibit", Resolution.COMMIT, "What do you say to that?", null, options)
    return HearingQuestion(def, Sitting.MoveKind.EXHIBIT, note)
}

/** Asks for two proofs, or [voices] of them, that are not of one voice. What is not [RIGHT][result] may be tried [again]. */
internal fun chainQuestion(
    vararg pairs: Set<Target>,
    voices: Int = TWO_VOICES,
    result: ChoiceResult = ChoiceResult.RIGHT,
): HearingQuestion {
    val asked = paperQuestion(*pairs.map(::SetOf).toTypedArray(), result = result)
    val resolve = if (result == ChoiceResult.RIGHT) Resolution.COMMIT else Resolution.RETRY
    val def = with(asked.def) { InteractionDef(present, "chain", resolve, prompt, null, options) }
    return HearingQuestion(def, Sitting.MoveKind.CHAIN, asked.note, voices)
}

private const val FOLDER = "papers"
