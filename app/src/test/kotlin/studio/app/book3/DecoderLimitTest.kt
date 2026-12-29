package studio.app.book3

import android.media.MediaCodec
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.labels
import studio.app.titleLexicon
import studio.kernel.TitleId
import studio.script.model.Words
import studio.script.model.words.P62Words
import studio.testkit.Fixtures
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.test.fail

/** Every screen with a film or a layered recording through its real wiring. The limits stand in docs/book3/screens.toml. */
@Suppress("MagicNumber") // Counts, and single frames.
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = FilmApp::class,
    qualifiers = "w360dp-h640dp-mdpi",
    shadows = [CountedCodec::class, LayeredSound::class],
)
internal class DecoderLimitTest {
    @get:Rule val frames = ActivityFrames()

    /** How a player comes to a screen of screens.toml that opens a decoder. */
    private val pages = mapOf<String, SlicePlayer.() -> Unit>("bench" to { bench() }, "reels" to { reel() })

    @Test
    fun noScreenOpensMoreThanItMayAndEachGivesAllBack() =
        SlicePlayer(frames).use { player ->
            for ((screen, open) in pages) {
                player.show(screen, open)
                player.back()
                player.nothingIsKept("after it was left")
                player.show(screen, open)
                player.owner.pause().stop()
                // A recording is decoded once, to its end, also behind another app. A film has to stop at once.
                LayeredSound.over = true
                player.nothingIsKept("in the background")
                player.owner.start().resume()
                val limit = limits.single { it.id == screen }.decoders
                assertTrue(CountedDecoders.mostFilms(screen) <= limit, "$screen opened more than $limit")
                player.host.exit()
            }
        }

    /** The back of the phone takes away the reel and nothing else. He must not have to look for the feed again. */
    @Test
    fun theBackOfThePhoneLeadsFromTheReelToTheFeed() =
        SlicePlayer(frames).use { player ->
            player.show("reels", pages.getValue("reels"))
            player.back()
            val posts = listOf(FilmTitle.FIRST, FilmTitle.SECOND)
            assertEquals(posts, posts.filter { post -> player.nodes().any { row -> row.labels().any { post in it } } })
        }

    /** Somebody opens a decoder beside the wiring and forgets it. */
    @Test
    fun aPlayerThatIsNotGivenBackIsNamedWithItsScreen() =
        SlicePlayer(frames).use { player ->
            player.show("reels", pages.getValue("reels"))
            val forgotten = MediaCodec.createByCodecName(CountedDecoders.FILM)
            player.back()
            val said = assertFailsWith<AssertionError> { player.nothingIsKept("after it was left") }.message
            assertEquals("Still open after it was left: 1 of reels", said)
            forgotten.release()
            player.nothingIsKept("at the end")
        }

    @Test
    fun everyScreenOfTheListIsOpenedHereOrHasNoPageInTheAppYet() {
        assertEquals(limits.map { it.id }.toSet(), pages.keys + STILL + waiting.keys)
        assertEquals(setOf(0), limits.filter { it.id in STILL }.map { it.decoders }.toSet())
        for ((screen, hooks) in waiting) {
            val phase = limits.single { it.id == screen }.phase
            assertEquals(hooks, hooksOf(phase), "Phase $phase brings something new. If it is $screen, open it here")
        }
    }

    private fun SlicePlayer.show(
        screen: String,
        open: SlicePlayer.() -> Unit,
    ) {
        val before = CountedDecoders.asked(screen)
        CountedDecoders.screen = screen
        LayeredSound.over = false
        open()
        advanceUntil("a decoder for $screen") {
            showWindows()
            CountedDecoders.asked(screen) > before
        }
    }

    /** The bench of a real fixture, on its first question. The second time its introduction is over. */
    private fun SlicePlayer.bench() {
        enter(TitleId("p62"))
        reachDecision()
        settle(OPENING)
        val tool =
            title.manifest.vocab.tools.entries
                .single { it.value == "bench" }
                .key
        val introduced = nodes().none { tool in it.labels() }
        tap("bench", if (introduced) checkNotNull(state.interaction).prompt else tool)
        settle(OPENING)
        tap("play", titleLexicon(title.lexicon, Words.of(title.manifest.locale)).text(P62Words.PLAY))
    }

    private fun SlicePlayer.back() {
        activity.onBackPressedDispatcher.onBackPressed()
        settle(OPENING)
    }

    private fun SlicePlayer.nothingIsKept(after: String) {
        repeat(PATIENCE) {
            if (CountedDecoders.kept().isEmpty()) return
            Thread.sleep(1)
            settle(1)
        }
        val kept = CountedDecoders.kept().groupingBy { it }.eachCount()
        fail("Still open $after: ${kept.entries.joinToString { (screen, count) -> "$count of $screen" }}")
    }

    private class Limit(
        val id: String,
        val phase: Int,
        val decoders: Int,
    )

    private val limits =
        Fixtures.read("docs/book3/screens.toml").split("[[screen]]").drop(1).map { text ->
            val rows =
                text.lines().filter { " = " in it }.associate {
                    it.substringBefore(" = ") to
                        it.substringAfter(" = ")
                }
            Limit(rows.getValue("id").trim('"'), rows.getValue("phase").toInt(), rows.getValue("decoders").toInt())
        }

    /** What these phases hang into the phone today, without the screens that are still to come. */
    private val waiting =
        mapOf(
            "film" to emptySet(),
            "opening" to emptySet(),
            "call" to setOf("Around", "Outside"),
            "live" to setOf("Around", "Outside"),
            "place" to emptySet(),
        )

    private fun hooksOf(phase: Int): Set<String> {
        val wiring = Fixtures.repoRoot().resolve("app/src/main/kotlin/studio/app/book3/P${phase}Wiring.kt")
        if (!wiring.exists()) return emptySet()
        return Regex("""override fun (apps|tools|Around|Outside)\(""")
            .findAll(wiring.readText())
            .map {
                it.groupValues[1]
            }.toSet()
    }

    private companion object {
        /** Pages of words and pictures. */
        val STILL = setOf("picture", "paper", "social")
        const val PATIENCE = 2_000
    }
}
