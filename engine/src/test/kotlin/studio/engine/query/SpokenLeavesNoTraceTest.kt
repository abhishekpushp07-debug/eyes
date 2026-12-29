package studio.engine.query

import studio.engine.sample
import studio.engine.search.PhoneSearch
import studio.engine.search.shownText
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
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

    /** The same evening, with the question as the sheet of ways that the player sees. */
    private val asked = fixture.second.interactions[key]
    private val evening =
        fixture.second.run {
            val chat =
                ops
                    .take(
                        ops.indexOf(Op.Ask(key)),
                    ).filterIsInstance<Op.Enter>()
                    .last()
                    .context as OpContext.InThread
            val text =
                fixture.first.cast.threads
                    .first { it.kind == ThreadKind.SMS }
            val face =
                text.members.first {
                    it !=
                        fixture.first.cast.contacts
                            .first { one -> one.kind == ContactKind.ME }
                            .id
                }
            val ways = listOf(Target.Thread(chat.id), Target.Thread(text.id), ContactTarget(face))
            val options =
                asked.options.zip(ways) { way, target ->
                    OptionDef(way.label, targets = listOf(target), flags = way.flags, outcome = way.outcome)
                }
            val sheet =
                InteractionDef(Presentation.TOOL, "channel", asked.resolve, asked.prompt, asked.anchor, options)
            val questions = interactions.map { if (it == asked) sheet else it }
            EpisodePack(header, ops, questions, pages, pins, places, assets, direction, infoPages, tables)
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

    /** The name of a way is for her alone. In the conversation it would tell every reader where the words went. */
    @Test
    fun noWayLeavesItsNameBehind() {
        for (way in asked.options.indices) {
            KeyStory(evening).play(mapOf(key to way)) {
                observe(director.state) { frame ->
                    val shown =
                        frame.view.items(OpContext.InScene) +
                            threads.flatMap { frame.view.items(OpContext.InThread(it)) }
                    val label = asked.options[way].label
                    assertEquals(emptyList(), shown.filter { label in it.text() }, "way $way")
                }
            }
        }
    }

    private fun played(way: Int): Set<Place> {
        val found = mutableSetOf<Place>()
        KeyStory(evening).play(mapOf(key to way)) {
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
