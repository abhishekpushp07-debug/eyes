package studio.script.compiler

import studio.kernel.PlaceId
import studio.kernel.Slug
import studio.script.compiler.ast.Item
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.Narration
import kotlin.test.Test
import kotlin.test.assertEquals

internal class NarrationTest {
    @Test
    fun countsAllNarrationAndRegistersEachPlaceOnlyOnce() {
        val fixture = AstFixture.load()
        val grammar = EventGrammar(fixture.source.manifest)
        val events = fixture.items.filterIsInstance<Item.Event>().map { grammar.classify(it.text) }
        val prose = events.filter { it.kind == EventKinds.NARRATION }
        val narration = Narration()
        assertEquals(LINES, prose.size)
        assertEquals(BEATS, prose.sumOf { narration.read(it).beats.size })
        val scenes = events.filter { it.kind == EventKinds.LOCATION }
        val names = scenes.map { it.fields.getValue("place") }
        assertEquals(PLACES, names.size)
        val ids = names.map { PlaceId(Slug.of(it)) }
        assertEquals(ids, scenes.map { narration.read(it).place })
        scenes.forEach { narration.read(it) }
        assertEquals(ids.zip(names).toMap(), narration.places)
        assertEquals(PLACES, narration.places.size)
        val scene = grammar.classify("You are at Home · first · \"second · third\"")
        assertEquals(listOf("first", "\"second · third\""), narration.read(scene).beats)
    }

    private companion object {
        const val PLACES = 7
        const val LINES = 59
        const val BEATS = 160
    }
}
