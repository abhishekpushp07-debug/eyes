package studio.app.book3

import android.os.Bundle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.app.ActivityFrames
import studio.app.MINI_ID
import studio.app.RootState
import studio.app.SliceAudio
import studio.app.SlicePlayer
import studio.app.StudioActivity
import studio.app.TestPacks
import studio.app.action
import studio.app.labels
import studio.app.scroll
import studio.app.select
import studio.app.walk.WalkApp
import studio.engine.save.AtomicStore
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.SessionStatus
import studio.engine.world.Carry
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonState
import studio.engine.world.Stats
import studio.kernel.TitleId
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** "The Grey Parcel" has one evening. "Mini" has two. */
internal class ParcelPhone : WalkApp(TitleId("p59"))

internal class MiniPhone : WalkApp(MINI_ID)

/** Every evening of a title lies behind him. Nothing on its page may be dead: he can begin again, and it says so. */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = ParcelPhone::class,
    qualifiers = "w360dp-h568dp-mdpi",
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class PlayAgainTest {
    @get:Rule val frames = ActivityFrames()
    private val app get() = RuntimeEnvironment.getApplication() as WalkApp
    private val manifest by lazy { TestPacks(listOf(app.title)).installed(app.title).manifest }
    private val saved get() = app.ports.files(app.title).read(AtomicStore.MAIN)

    @Test
    fun theButtonSaysThatHePlaysItAgainAndTheStoryBeginsAnew() =
        afterTheEnd { player ->
            assertTrue(AGAIN in player.root.readAloud(), "${player.root.readAloud()}")
            player.select("the button", AGAIN)
            player.beginsAnew()
        }

    @Test
    fun theRowOfTheEveningDoesTheSame() =
        afterTheEnd { player ->
            player.press("the row", player.row("Six Sheets"))
            player.beginsAnew()
        }

    @Test
    fun withWordsTwiceAsLargeNothingIsCut() {
        val before = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(LARGE)
            afterTheEnd { player ->
                BenchWalk(player, "play-again-large").see("the page")
                if (AGAIN !in player.root.readAloud()) player.scroll(DOWN)
                assertTrue(AGAIN in player.root.readAloud(), "${player.root.readAloud()}")
                BenchWalk(player, "play-again-large-below").see("the button")
                player.select("the button", AGAIN)
                player.beginsAnew()
            }
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
    }

    /** The phone was switched off behind the last line. The end stands there again. Back leads to the shelf, and he finds the offer from there. */
    @Test
    fun aPhoneThatWasSwitchedOffAtTheEndMakesTheSameOffer() {
        played()
        SlicePlayer(frames).use { player ->
            player.advanceUntil("catalog") { player.host.startup.value != null }
            player.host.open(app.title)
            player.advanceUntil("the end") { player.ended() }
            val left = Bundle()
            player.owner
                .pause()
                .saveInstanceState(left)
                .stop()
                .destroy()
            player.owner = Robolectric.buildActivity(StudioActivity::class.java).setup(left)
            player.advanceUntil("the end once more") { player.ended() }
            player.back()
            player.advanceUntil("the shelf") { player.host.state.value is RootState.Hub }
            player.opensThePage()
            player.select("the button", AGAIN)
            player.beginsAnew()
        }
    }

    @Test
    @Config(application = MiniPhone::class)
    fun twoEveningsAreNotThrownAwayBeforeHeSaysYes() =
        afterTheEnd { player ->
            val before = assertNotNull(saved)
            for (way in listOf("the button", "the first row", "the second row")) {
                when (way) {
                    "the button" -> player.select(way, AGAIN)
                    "the first row" -> player.press(way, player.row("01"))
                    else -> player.press(way, player.row("02"))
                }
                if (way == "the second row") {
                    val heard = player.root.readAloud()
                    assertTrue(heard.any { NOT_ALONE in it }, "$heard")
                    BenchWalk(player, "play-again-second").see("why not")
                    player.tap("from the first", AGAIN)
                }
                BenchWalk(player, "play-again-asks").see("sure")
                assertTrue(player.root.readAloud().any { "Reset all progress?" in it }, way)
                player.tap("no", "Cancel")
                assertEquals(RootState.Hub(), player.host.state.value, way)
                assertContentEquals(before, saved, way)
            }
            player.select("the button", AGAIN)
            player.tap("yes", "Reset")
            player.beginsAnew()
        }

    private fun played() {
        val told = manifest
        val evenings = told.seasons.flatMap { it.episodes }
        val season = evenings.fold(SeasonState()) { all, _ -> all.record(EpisodeResult(Carry(), Stats())) }
        val save = SaveCodec.encode(SaveFile(told.id, told.version, season))
        app.ports.files(app.title).writeTemp(AtomicStore.MAIN, save)
    }

    /** He opens the page of a title that he has played to its last evening. */
    private fun afterTheEnd(what: (SlicePlayer) -> Unit) {
        played()
        SlicePlayer(frames).use { player ->
            player.advanceUntil("catalog") { player.host.startup.value != null }
            player.opensThePage()
            what(player)
        }
    }

    private fun SlicePlayer.opensThePage() {
        val name = manifest.name
        advanceUntil("library") { nodes().any { name in it.labels() && it.action() != null } }
        select("library", name)
        advanceUntil("the page") { host.detail.value == app.title }
        settle(FEW_FRAMES)
    }

    private fun SlicePlayer.ended() =
        host.state.value is RootState.InTitle && host.title.value != null && state.status == SessionStatus.EPISODE_ENDED

    private fun SlicePlayer.row(word: String) =
        assertNotNull(
            nodes().firstOrNull { node -> word in node.labels() && node.action() != null },
            "The row with $word does nothing: ${nodes().map { it.labels() }}",
        )

    /** The first evening from its first line. The black page of the end is a story that is over. */
    private fun SlicePlayer.beginsAnew() {
        advanceUntil("the story") { host.state.value is RootState.InTitle && host.title.value != null }
        val now = state
        assertEquals(SessionStatus.PLAYING, now.status)
        assertEquals(FIRST, now.episode.episode)
        assertEquals(NOTHING, now.committedInputs)
        reachDecision()
        assertNotNull(state.interaction)
    }

    private companion object {
        const val AGAIN = "Play again"
        const val NOT_ALONE = "can't be played alone"
        const val LARGE = 2f
        const val FIRST = 1
        const val NOTHING = 0
        const val DOWN = 200f
    }
}
