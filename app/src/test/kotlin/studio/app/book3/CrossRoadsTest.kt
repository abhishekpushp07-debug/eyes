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
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.Disturbance
import studio.app.InterruptionApp
import studio.app.RootState
import studio.app.SliceAudio
import studio.app.SlicePlayer
import studio.app.disturb
import studio.app.labels
import studio.engine.session.PackSource
import studio.engine.session.SessionNotice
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
import kotlin.test.assertNotEquals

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

    /** The same papers lie at the same question in his second game. What he made of them in the first one is not there (law 9). */
    @Test
    fun aGameBegunAnewHasAnEmptyBoardBecauseTheLibraryForgetsTheOldOne() =
        atTheBoard { player ->
            val blank = player.board()
            for ((road, go) in anew) {
                player.choose(SECOND)
                player.put(FIRST_PLACE, SLIP)
                assertNotEquals(blank, player.board())
                go(player)
                player.toTheBoard()
                assertEquals(blank, player.board(), road)
            }
        }

    /** The app was ended with his board open, and a corrected story came meanwhile. He has to begin again, and nobody asked the library. */
    @Test
    fun aGameThatACorrectedStoryBeginsAnewHasAnEmptyBoard() =
        atTheBoard { player ->
            val blank = player.board()
            player.choose(SECOND)
            player.put(FIRST_PLACE, SLIP)
            (RuntimeEnvironment.getApplication() as CrossApp).corrected = true
            player.disturb(Disturbance.RECREATE) {}
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, player.state.notice)
            player.toTheBoard()
            assertEquals(blank, player.board())
        }

    private fun atTheBoard(game: (SlicePlayer) -> Unit) =
        SlicePlayer(frames).use { player ->
            player.toTheBoard()
            game(player)
        }

    private fun SlicePlayer.toTheBoard() {
        // Ended in the middle of a story, the app opens that story and not the library.
        if (host.state.value !is RootState.InTitle) openParcel()
        reachDecision()
        openTable(SECOND)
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

        /** Every road in the app on which he begins this evening once more, also with the end of the app before it and after it. */
        private val anew: Map<String, (SlicePlayer) -> Unit> =
            mapOf(
                "The episode once more" to {
                    it.leave()
                    it.inTheLibrary { restart(Rebound.PARCEL) }
                },
                "The whole story once more" to {
                    it.leave()
                    it.inTheLibrary { reset(Rebound.PARCEL) }
                },
                "The app is ended with the board open, and then once more" to {
                    it.disturb(Disturbance.RECREATE) {}
                    it.leave()
                    it.inTheLibrary { restart(Rebound.PARCEL) }
                },
                "Once more, and the app is ended before he comes to the question" to {
                    it.leave()
                    it.inTheLibrary { restart(Rebound.PARCEL) }
                    it.openParcel()
                    it.disturb(Disturbance.RECREATE) {}
                },
            )
    }
}

/** The first question of "The Grey Parcel" asks which two papers speak against which sentence. */
internal class CrossApp : InterruptionApp() {
    /** From now on the phone has the story as its writer has corrected it. */
    var corrected = false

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
        val edition = if (corrected) header.copy(contentHash = CORRECTED, structureHash = CORRECTED) else header
        return EpisodePack(edition, ops, all, pages, pins, places, assets, direction + fields, infoPages, tables)
    }

    private companion object {
        const val ONE = 1
        const val CORRECTED = "corrected"
    }
}
