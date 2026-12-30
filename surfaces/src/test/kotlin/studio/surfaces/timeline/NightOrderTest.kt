package studio.surfaces.timeline

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The night has one order, down the threads and down the list, in whatever language he reads it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h1600dp-mdpi")
internal class NightOrderTest {
    private val story = LineStory()

    @AfterTest
    fun close() = story.close()

    /** A message, a call and a row of a book on one thread, and the clock of that book makes the last two change places. */
    @Test
    fun theLineAndTheListHaveOneOrderInEveryLanguage() {
        with(LineStory) { story.keep(SEEN, RANG, TOLD) }
        story.keepCall()
        story.keepRow()
        for ((turned, order) in listOf(emptySet<String>() to PRINTED, setOf("book") to RIGHT)) {
            val nights =
                LANGUAGES.map { language ->
                    val book = NightBook(story.frame.playback).also { it.lay(story.board(), Words.of(language)) }
                    val night = checkNotNull(book.view).night
                    val line = line(NightView(night, turned), language)
                    assertEquals(line, list(NightView(night, turned), language), language)
                    line
                }
            assertEquals(LANGUAGES.size, nights.toSet().size)
            for (night in nights) assertEquals(order, night.map { thread -> thread.map(::times) })
        }
    }

    /** What his finger finds on each thread from the top down, in the words it is answered with. */
    private fun line(
        view: NightView,
        language: String,
    ): List<List<String>> {
        var threads = emptyList<List<String>>()
        TouchedBoard(view, still = true, language).play {
            threads = view.chosen.indices.map { found(it).flatMap { spot -> view.night.says(spot) }.distinct() }
        }
        return threads
    }

    /** What he hears under each name, from the top down. */
    private fun list(
        view: NightView,
        language: String,
    ): List<List<String>> {
        val heard = mutableListOf<MutableList<String>>()
        Glass(still = true, language).show({ nightList(view, Modifier.fillMaxSize()) }) {
            for (node in nodes(merged = true).sortedBy { it.boundsInRoot.top }) {
                if (SemanticsProperties.Heading in node.config) heard.add(mutableListOf())
                if (SemanticsProperties.Selected in node.config) heard.last().add(node.names.first())
            }
        }
        return heard
    }

    private fun times(said: String) = Regex("""\d\d:\d\d""").findAll(said).joinToString(" ") { it.value }

    private companion object {
        val LANGUAGES = listOf("hi-Latn", "hi", "en")
        val HERS = listOf("21:10")
        val KITS = listOf("22:00")
        val PRINTED = listOf(HERS, listOf("21:15", "21:15 21:26", "21:26", "21:26 21:32", "21:32"), KITS)
        val RIGHT = listOf(HERS, listOf("21:15", "21:15 21:25", "21:32 21:25", "21:26"), KITS)
    }
}

private fun Night.says(touched: Touched): List<String> =
    when (touched) {
        Touched.Empty -> emptyList()
        is Touched.Silence -> listOf(speech.silence(touched.quiet.gap, touched.quiet.isSure))
        is Touched.Knotted -> touched.things.map { slip(it).said }
        is Touched.Both -> error("Nothing here says two things")
    }
