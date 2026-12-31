package studio.apps.casefile

import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.MomentKind
import studio.script.model.words.P72Words
import studio.ui.kit.icons.Icons
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class CasePagesTest {
    private val file = PagesSample.file
    private val search = CaseSearch(file)
    private val tag = file.exhibits.first()

    private fun found(words: String) = search.find(words).map { it.words }

    @Test
    fun `a word is found in an exhibit, in an answer and in a promise`() {
        assertEquals(listOf(tag.title), found("scratched"))
        assertEquals(listOf(PagesSample.fact.answer.said), found("opened ROOM"))
        assertEquals(listOf("Ask about the lamp."), found("LAMP about"))
        assertTrue(found("nowhere").isEmpty())
    }

    @Test
    fun `a number finds its exhibit and nothing typed shows everything, the newest paper first`() {
        assertEquals(
            PagesSample.SHEET,
            search
                .find("2")
                .first()
                .leads.number,
        )
        val all = search.find(" ")
        assertEquals(PagesSample.PHOTO, all.first().leads.number)
        assertEquals(all.size, all.distinctBy { it.key }.size)
        assertEquals(listOf(null), all.takeLast(file.open.size).map { it.kind }.distinct())
    }

    @Test
    fun `what he found and what held have a page, what he decided leads to its day`() {
        val lines = file.days.flatMap { it.moments }
        val sheet = lines.first { it.kind == MomentKind.FOUND }
        assertEquals(PagesSample.SHEET, (file.leaf(sheet) as Leaf.Paper).let(file::paper)?.number)
        assertEquals(
            PagesSample.fact,
            (file.leaf(lines.first { it.kind == MomentKind.PROVED }) as Leaf.Held).let(file::fact),
        )
        val said = lines.first { it.kind == MomentKind.DECIDED }
        assertNull(file.leaf(said))
        val lead = search.find(said.words).first().leads
        assertNull(lead.leaf)
        assertTrue(
            file.days
                .first { it.date == lead.day }
                .moments
                .any { it.words == said.words },
        )
    }

    @Test
    fun `of two answers that held the one opens that he touched`() {
        val answer = PagesSample.fact.answer
        val later =
            PagesSample.fact.copy(
                answer = answer.copy(interaction = answer.interaction.inc(), said = "Tarn had one too."),
            )
        val both = file.copy(proved = persistentListOf(PagesSample.fact, later))
        val leaf =
            CaseSearch(both)
                .find("tarn too")
                .single()
                .leads.leaf
        assertEquals(later, both.fact(leaf as Leaf.Held))
    }

    @Test
    fun `pages lie on each other, and back goes through them to the place he left`() {
        val state = CaseFileState()
        state.show(file)
        state.turn(Leaf.Search)
        state.turn(tag.leaf)
        state.turn(PagesSample.fact.leaf)
        state.back()
        assertEquals(tag.leaf, state.leaf.value)

        // A chapter is played again, and the paper on top is not there yet.
        state.show(CaseFile())
        assertEquals(Leaf.Search, state.leaf.value)
        state.back()
        assertNull(state.leaf.value)
    }

    /** The paper names the fact and the fact names the paper. He may go round and round, and the way out stays short. */
    @Test
    fun `a page that already lies below is not laid twice`() {
        val state = CaseFileState()
        state.show(file)
        for (leaf in listOf(Leaf.Search, tag.leaf, PagesSample.fact.leaf, tag.leaf)) state.turn(leaf)
        assertEquals(tag.leaf, state.leaf.value)
        state.back()
        assertEquals(Leaf.Search, state.leaf.value)
        state.back()
        assertNull(state.leaf.value)
    }

    @Test
    fun `proved things carry a clip and sealed ones a closed envelope, and no two kinds look or sound the same`() {
        val kinds = MomentKind.entries
        assertEquals(Icons.Attach, MomentKind.PROVED.mark)
        assertEquals(listOf("Sealed", "Opened"), listOf(MomentKind.SEALED, MomentKind.OPENED).map { it.mark.name })
        assertEquals(P72Words.SEALED, MomentKind.SEALED.word)
        assertEquals(kinds.size, kinds.map { it.mark }.distinct().size)
        assertEquals(kinds.size, kinds.map { it.word }.distinct().size)
    }

    @Test
    fun `a line of the search opens its day`() {
        val state = CaseFileState()
        state.show(file)
        state.choose(EveningSample.olm)
        state.turn(Leaf.Search)
        val day = file.days.first()
        state.day(day.date)
        assertNull(state.leaf.value)
        assertNull(state.page.value.face)
        assertEquals(Place(day.date.format(), EveningSample.NONE), state.place())
        assertTrue(
            state.page.value.sheets
                .first { it.day == day }
                .unfolded,
        )
    }
}
