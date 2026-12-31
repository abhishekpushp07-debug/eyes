package studio.script.compiler

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.Test
import studio.kernel.AssetId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.Pointed
import studio.script.compiler.bind.PointedAt
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Every line of every title, found again by as few of its words as can be. A failure names the line, never its words. */
class ShortWordsTest {
    private fun episodes(): List<Triple<TitleSource, SeasonTree, SeasonEpisode>> =
        titleFolders().mapNotNull { ManifestReader.read(it).getOrNull() }.flatMap { source ->
            source.manifest.seasons.flatMap { season ->
                val tree = bindSeason(source, season, false)
                tree.episodes.filter { it.ast != null }.map { Triple(source, tree, it) }
            }
        }

    @Test
    fun theWordsLeadBackToTheLineAndOneWordLessDoesNot() {
        val found =
            episodes().sumOf { (source, tree, episode) ->
                val anchors = Anchors(tree, episode)
                val hand = PointedAt(source, tree, episode.number)
                val lines =
                    episode.ast?.items.orEmpty().filter {
                        it is Item.Message || it is Item.Choice ||
                            it is Item.Pin
                    }
                lines.count { item ->
                    val place = "${source.titleDir.fileName} ${item.ref.file} ${item.ref.line}"
                    val words = hand.words(item.ref).getOrNull()
                    if (words == null) {
                        val chat = item !is Item.Message || tree.resolved.contexts[item.ref] is Context.InThread
                        val twin = lines.any { it != item && it.words() == item.words() }
                        assertTrue(!chat || twin, "$place stands in a chat and has no twin")
                    } else {
                        assertTrue(anchors.at(words, item.ref).getOrNull() == item, place)
                        assertTrue(anchors.needEveryWord(words, item), place)
                    }
                    words != null
                }
            }
        assertTrue(found > MANY, "$found lines")
    }

    /** One word less is nobody's, unless it is the whole of another line. Then that one is meant, and never this one. */
    private fun Anchors.needEveryWord(
        words: String,
        item: Item,
    ): Boolean {
        if (' ' !in words.substringAfter('"', words)) return true
        val less = words.removeSuffix("\")").substringBeforeLast(' ')
        val message = item is Item.Message
        val other = at(if (message) "$less\")" else less, item.ref).getOrNull() ?: return true
        return other != item && other.words() == if (message) less.substringAfter('"') else less
    }

    private fun Item.words(): String =
        when (this) {
            is Item.Message -> text
            is Item.Choice -> prompt
            is Item.Pin -> id.value
            else -> ref.toString()
        }

    /** Every option of every question in the big title takes an answer into an empty file, also where questions read alike. */
    @Test
    fun everyOptionIsFoundAgainByTheRowsTheHandWrites() {
        val (source, tree, episode) = episodes().single { (source) -> source.titleDir.endsWith("big") }
        val hand = PointedAt(source, tree, episode.number)
        val anchors = Anchors(tree, episode)
        val questions =
            episode.ast
                ?.items
                .orEmpty()
                .filterIsInstance<Item.Choice>()
        val clip = AssetId("clip")
        val options = questions.flatMap { it.options }
        val written =
            options.foldIndexed("") { index, text, option ->
                val stroke = hand.answer(text, option.ref, Pointed.Film(clip, index * APART)).getOrNull()
                assertNotNull(stroke, "line ${option.ref.line}").on(text).getOrNull().orEmpty()
            }
        val rows =
            (
                dataOf(
                    written,
                )["choice"] as JsonArray
            ).map { BindingBlock(it as JsonObject, questions.first().ref) }
        assertEquals(questions, rows.map { anchors.choice(it).getOrNull() })
        assertEquals(questions.map { it.options.size }, rows.map { it.children("option").size })
        assertTrue(rows.any { "nth" in it.data })
    }

    private companion object {
        const val MANY = 1000
        const val APART = 10
    }
}
