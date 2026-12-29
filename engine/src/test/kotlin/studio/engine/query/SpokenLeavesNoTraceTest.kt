package studio.engine.query

import studio.engine.sample
import studio.engine.search.PhoneSearch
import studio.engine.search.shownText
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** The same sentence, once sent and once said at a door. The sent one shows that every place is really looked into. */
internal class SpokenLeavesNoTraceTest {
    private enum class Place { SCENE, CONVERSATION, COMPOSER, LIST, NOTICE, SEARCH_HERE, SEARCH_ALL, WATCHER, OWN_PIN }

    private val fixture = sample("p53")
    private val threads =
        fixture.first.cast.threads
            .map { it.id }
    private val key = fixture.second.interactions.indexOfLast { it.options.size > TWO_WAYS }

    /** The writer's words are the same in every way, so they are found where a line and a scene agree. */
    private val words =
        fixture.second.ops.run {
            val told = filterIsInstance<Op.Narrate>().flatMap { it.beats }
            filterIsInstance<Op.Say>().mapNotNull { (it.body as? Body.Text)?.shownText() }.first { line ->
                told.any {
                    line in
                        it
                }
            }
        }

    @Test
    fun whatWasSaidStandsInTheSceneAndNowhereElse() {
        val ways =
            fixture.second.interactions[key]
                .options.indices
                .map(::played)
        val sent = Place.entries.toSet() - Place.SCENE - Place.NOTICE
        assertEquals(listOf(sent, sent, setOf(Place.SCENE)), ways)
    }

    private fun played(way: Int): Set<Place> {
        val found = mutableSetOf<Place>()
        KeyStory().play(mapOf(key to way)) {
            val search = PhoneSearch(director, fixture.first)
            observe(director.selectors.conversationRows) { rows ->
                if (rows.any { words in it.row.preview }) found.add(Place.LIST)
            }
            observe(director.state) { found.addAll(it.places() + search.places()) }
        }
        return found
    }

    private fun PhoneSearch.places(): List<Place> =
        listOfNotNull(
            Place.SEARCH_ALL.takeIf { query(words).isNotEmpty() },
            Place.SEARCH_HERE.takeIf { threads.any { query(words, thread = it).isNotEmpty() } },
        )

    private fun SessionState.places(): List<Place> {
        val rows =
            threads.flatMap { id ->
                view.items(OpContext.InThread(id)).filter { words in it.text() }.map {
                    id to
                        it
                }
            }
        val everything = Watching(this, listOf(rule(threads = threads)))
        return listOfNotNull(
            Place.SCENE.takeIf { view.items(OpContext.InScene).any { words in it.text() } },
            Place.CONVERSATION.takeIf { rows.isNotEmpty() },
            Place.OWN_PIN.takeIf { rows.any { (_, item) -> item is Item.Bubble } },
            Place.WATCHER.takeIf { rows.any { (thread, item) -> everything.windows(thread).any { it.read(item) } } },
            Place.COMPOSER.takeIf { words in "${director.ready?.text} ${director.composing?.text}" },
            Place.NOTICE.takeIf { director.notices.any { words in it.preview } },
        )
    }

    private fun Item.text(): String =
        when (this) {
            is Item.Bubble -> body.shownText()
            is Item.Narration -> beats.joinToString(" ")
            else -> toString()
        }

    private companion object {
        const val TWO_WAYS = 2
    }
}
