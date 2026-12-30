package studio.app.book3

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.InterruptionApp
import studio.app.SliceAudio
import studio.app.SlicePlayer
import studio.app.labels
import studio.engine.session.PackSource
import studio.kernel.AssetId
import studio.script.model.TitleManifest
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import kotlin.test.assertEquals

/** The board of cross-examination on every road the phone has: the sentence he chose and what lies in each place (kill-1 of AUDIT-6). */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = CrossApp::class,
    qualifiers = "w360dp-h740dp-mdpi",
)
internal class CrossRoadsTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun whereverHeGoesTheSentenceAndHisPapersLieThereWhenHeComesBack() =
        atTheBoard { player ->
            player.choose(SECOND)
            player.put(FIRST_PLACE, SLIP)
            player.put(LAST_PLACE, COUNTER)
            val laid = player.board()
            assertEquals(listOf(SECOND), laid.filter { it.startsWith(CHOSEN) }.map { it.removePrefix(CHOSEN) }, "$laid")
            for ((road, go) in toolRoads) {
                go(player)
                player.openTable(SECOND)
                assertEquals(laid, player.board(), road)
            }
        }

    /** One place is empty, and it is still that one. */
    @Test
    fun halfABoardComesBackAsHalfABoard() =
        atTheBoard { player ->
            player.put(LAST_PLACE, COUNTER)
            val laid = player.board()
            for ((road, go) in toolRoads) {
                go(player)
                player.openTable(SECOND)
                assertEquals(laid, player.board(), road)
            }
        }

    /** He was wrong once and has laid it anew since. What he sees again is what he laid last, not what was wrong. */
    @Test
    fun afterAWrongAnswerTheNewOrderComesBackAndNotTheOldOne() =
        atTheBoard { player ->
            player.choose(SECOND)
            player.put(FIRST_PLACE, SLIP)
            player.put(LAST_PLACE, COUNTER)
            val before = player.state.committedInputs
            player.say(CONFIRM)
            player.goOn("the same question") {
                player.state.run { interaction?.index == THE_QUESTION && committedInputs > before }
            }
            player.openTable(SECOND)
            player.choose(FIRST)
            player.put(FIRST_PLACE, SHIFT)
            val laid = player.board()
            for ((road, go) in toolRoads) {
                go(player)
                player.openTable(SECOND)
                assertEquals(laid, player.board(), road)
            }
        }

    private fun atTheBoard(game: (SlicePlayer) -> Unit) =
        SlicePlayer(frames).use { player ->
            player.openParcel()
            player.reachDecision()
            player.openTable(SECOND)
            game(player)
        }

    /** Sentences and places in their order, with a star before the sentence he chose. */
    private fun SlicePlayer.board(): List<String> =
        nodes().flatMap { node ->
            val star = if (node.config.getOrNull(SemanticsProperties.Selected) == true) CHOSEN else ""
            node.labels().filter(NUMBERED::matches).map { star + it }
        }

    private fun SlicePlayer.choose(sentence: String) = say(sentence)

    private fun SlicePlayer.put(
        place: Int,
        paper: String,
    ) {
        val places = board().filterNot { it.endsWith(GONE) || it.endsWith(FILED) }
        say(places[place])
        // The phone comes up, so that he can fetch something there. What he holds already lies in a list behind the bar.
        openTable(paper)
        tap("the paper", paper)
        settle(FEW_FRAMES)
    }

    internal companion object {
        const val GONE = "The grey parcel is gone."
        const val FILED = "I put all the paper we have into your files."
        const val FIRST = "1. $GONE"
        const val SECOND = "2. $FILED"
        const val CHOSEN = "* "
        const val THE_QUESTION = 0
        const val COUNTER = "Note on the counter"
        const val SLIP = "Shelf slip"
        const val SHIFT = "Note from the day shift"
        const val CONFIRM = "Confirm"
        const val FIRST_PLACE = 0
        const val LAST_PLACE = 1
        val NUMBERED = Regex("""\d+\. .+""")
    }
}

/** The first question of "The Grey Parcel" asks which two papers speak against which sentence. */
internal class CrossApp : InterruptionApp() {
    override fun source(): PackSource = Rebound(super.source(), { it.worded() }) { it.argued() }

    /** The button bears the word that the title has for the tool. */
    private fun TitlePack.worded(): TitlePack {
        val form = TitleManifest.serializer()
        val whole = Json.encodeToJsonElement(form, manifest).jsonObject
        val vocab = whole.getValue("vocab").jsonObject
        val tools = JsonObject(vocab.getValue("tools").jsonObject + ("CROSS" to JsonPrimitive("cross")))
        val changed = JsonObject(whole + ("vocab" to JsonObject(vocab + ("tools" to tools))))
        return copy(manifest = Json.decodeFromJsonElement(form, changed))
    }

    private fun EpisodePack.argued(): EpisodePack {
        fun against(
            claim: String,
            vararg papers: String,
        ) = listOf(Target.Against(ClaimId(claim), Target.Sequence(papers.map { Target.File(AssetId(it)) })))

        val options =
            listOf(
                OptionDef("It was signed for", targets = against("gone", "note-a", "slip")),
                OptionDef("It never came", result = ChoiceResult.WRONG, targets = against("filed", "slip", "note-a")),
            )
        val asks =
            interactions.first().run {
                InteractionDef(
                    Presentation.TOOL,
                    "cross",
                    Resolution.RETRY,
                    "CROSS · What speaks against it?",
                    anchor,
                    options,
                    closesAt,
                )
            }
        val claims =
            listOf("gone" to CrossRoadsTest.GONE, "filed" to CrossRoadsTest.FILED).map { (id, words) ->
                JsonObject(
                    mapOf("id" to JsonPrimitive(id), "from" to JsonPrimitive("message(wren, 22:41, \"$words\")")),
                )
            }
        val fields = "choice.${Rebound.ASK}" to JsonObject(mapOf("claim" to JsonArray(claims)))
        val all = listOf(asks) + interactions.drop(ONE)
        return EpisodePack(header, ops, all, pages, pins, places, assets, direction + fields, infoPages, tables)
    }

    private companion object {
        const val ONE = 1
    }
}
