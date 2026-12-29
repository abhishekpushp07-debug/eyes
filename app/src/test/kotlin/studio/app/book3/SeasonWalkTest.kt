package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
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
import studio.app.FrameApp
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.TestPacks
import studio.app.act
import studio.app.finishEpisode
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.SeasonState
import studio.kernel.Outcome
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.CanonicalJson
import studio.script.model.TitleManifest
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.script.model.story.EndingTable
import studio.testkit.Fixtures
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private val HARBOUR = TitleId("p75")

/** The small season to each of its three endings, once in full and once as the weakest phone shows it. */
@Suppress("MagicNumber") // The answers of three walks.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = HarbourApp::class, qualifiers = "w360dp-h640dp-mdpi")
internal class SeasonWalkTest {
    @get:Rule val frames = ActivityFrames()
    private val app get() = RuntimeEnvironment.getApplication() as HarbourApp
    private val store get() = app.graph.store(HARBOUR)

    @Test fun homeByTheBell() = bothForms("home", listOf(0, 0))

    @Test fun homeByTheHammer() = bothForms("hammer", listOf(1, 0))

    @Test fun theBoatWasFound() = bothForms("adrift", listOf(0, 1))

    private fun bothForms(
        ending: String,
        answers: List<Int>,
    ) {
        for (dark in listOf(true, false)) {
            app.dark = dark
            assertEquals(walk(ending, answers, plain = false), walk(ending, answers, plain = true), "dark $dark")
        }
    }

    /** What the save holds of it: the journal of every question, and in the end each episode without its seconds. */
    private fun walk(
        ending: String,
        answers: List<Int>,
        plain: Boolean,
    ): List<String> =
        SlicePlayer(frames, startedPlain(plain)).use { player ->
            store.clear()
            player.enter(HARBOUR)
            val journals =
                answers.mapIndexed { at, option ->
                    val journal = player.answer(at.inc(), option)
                    player.toTheEnd()
                    player.finishEpisode()
                    player.tap("next", "Continue")
                    journal
                }
            player.waitFor(answers.size.inc())
            player.progress = player.pictureOfTheLastWord("season-$ending-${if (plain) "plain" else "full"}")
            player.toTheEnd()
            val season = assertNotNull(store.load().getOrNull()).season
            assertEquals(answers.size.inc(), season.results.size)
            assertEquals(ending, season.ending())
            assertNull(player.progress, "The last word was never seen")
            journals + season.results.map { "${it.copy(playSeconds = 0)}" }
        }

    private fun SlicePlayer.waitFor(episode: Int) =
        advanceUntil("episode $episode") {
            val open = host.state.value is RootState.InTitle && host.title.value != null
            open && state.episode.episode == episode && state.status == SessionStatus.PLAYING
        }

    private fun SlicePlayer.answer(
        episode: Int,
        option: Int,
    ): String {
        waitFor(episode)
        reachDecision()
        settle(OPENING)
        val pack = runBlocking { app.library.episode(EpisodeKey(HARBOUR, SeasonId("s1"), episode)) }.getOrNull()
        act(assertNotNull(pack), Input.Choose(0, option))
        advanceUntil("the answer") { savedJournal()?.inputs?.isNotEmpty() == true }
        return CanonicalJson.encode(Journal.serializer(), assertNotNull(savedJournal())).decodeToString()
    }

    private fun savedJournal(): Journal? =
        store
            .load()
            .getOrNull()
            ?.current
            ?.journal

    private fun SlicePlayer.toTheEnd() {
        reachDecision()
        settle(OPENING)
        assertEquals(SessionStatus.EPISODE_ENDED, state.status)
    }

    /** The table lies beside the script until the compiler puts it into the pack (P73.02). */
    private fun SeasonState.ending(): String? {
        val table =
            Json.decodeFromString(
                EndingTable.serializer(),
                Fixtures.read("titles/_fixtures/p75/book/endings.json"),
            )
        val settled =
            results.flatMapIndexed { at, result ->
                result.attempts.mapNotNull { asked ->
                    asked.settled?.let { EndingTable.Settled(at.inc(), asked.index, it) }
                }
            }
        return table.of(results[table.after.dec()].flags, settled.toSet())?.id?.value
    }

    /** The epilogue is one message, and after it every road ends on the same lock screen. */
    private fun SlicePlayer.pictureOfTheLastWord(name: String): () -> Unit =
        {
            val here = state.director.focus
            if (here is OpContext.InThread && state.view.items(here).any { it is Item.Bubble }) {
                progress = null
                settle(OPENING)
                val picture = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(picture))
                Shot.capture(name, ShotConfig.PhoneSmall.copy(dark = app.dark)) { Image(picture.asImageBitmap(), null) }
            }
        }
}

internal class HarbourApp : FrameApp() {
    /** Whether the title gives its phone a dark face or a light one. */
    var dark = true
    val library by lazy { TestPacks(listOf(HARBOUR)) }

    override fun source(): PackSource =
        object : PackSource by library {
            override suspend fun title(id: TitleId): Outcome<TitlePack> = library.title(id).map { it.withFace() }
        }

    private fun TitlePack.withFace(): TitlePack {
        val whole = Json.parseToJsonElement(CanonicalJson.encode(TitleManifest.serializer(), manifest).decodeToString())
        val phone = whole.jsonObject["phone"]?.jsonObject.orEmpty() + ("dark" to JsonPrimitive(dark))
        val changed = JsonObject(whole.jsonObject + ("phone" to JsonObject(phone)))
        return copy(manifest = Json.decodeFromJsonElement(TitleManifest.serializer(), changed))
    }
}
