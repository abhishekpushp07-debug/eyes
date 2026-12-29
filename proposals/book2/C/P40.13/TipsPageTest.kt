package studio.ui.phone

import java.io.File
import kotlin.test.*
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind
import studio.script.model.of
import studio.ui.phone.guide.*
import studio.ui.phone.guide.TipsPage.*

class TipsPageTest {
    @get:Rule val directory = TemporaryFolder()
    private val page = TipsPage()
    private fun book(title: String = "a") = SkillBook(directory.root, title)

    @Test fun publicRowsAndReplayRequireTheCurrentOpeningAfterReset() {
        val source = book()
        source.record(Skill.Compare, SkillEvent.DoneUnaided)
        assertTrue(page.open(book("b")) { Words("C", "G") })
        val row = page.rows.single()
        assertEquals(Words("C", "G"), row.words)
        assertEquals(Replay.Demonstrate(Sample.DragDivider), page.replay(row, false, true))
        page.retire()
        source.forgetAll()
        source.record(Skill.Compare, SkillEvent.DoneUnaided)
        assertTrue(page.open(book("b")) { Words("C", "G") })
        assertNull(page.replay(row, false, true))
        assertEquals(Replay.Caption("G"), page.replay(page.rows.single(), true, true))
    }

    @Test fun syntheticRouteResolvesOnlyOnePrimaryPerVisit() {
        val known = mutableSetOf<Skill>()
        val source = book()
        source.begin(Skill.Clock)
        assertTrue(page.open(source) { error("unmet") })
        assertTrue(page.rows.isEmpty())
        val labels = mapOf(Skill.Choose to "A", Skill.Search to "B", Skill.Compare to "C")
        val route = listOf(
            Interaction(Kind.Reply),
            Interaction(Kind.Proof, setOf(Form.LogRow)),
            Interaction(Kind.Proof, setOf(Form.Pin, Form.Pair)),
            Interaction(Kind.Reply)
        )
        for (question in route) {
            val skill = Skill.of(question).first()
            source.record(skill, SkillEvent.DoneUnaided)
            known += skill
            val lookups = mutableListOf<Skill>()
            assertTrue(page.open(book()) {
                assertTrue(it in known)
                lookups.add(it)
                Words(labels.getValue(it), "G")
            })
            assertEquals(known, lookups.toSet())
            assertEquals(known.size, lookups.size)
            assertEquals(known.associateWith(labels::getValue), page.rows.associate { it.skill to it.words.name })
            assertEquals(known.size, page.rows.size)
        }
        assertEquals(labels.keys, known)
    }

    @Test fun inheritedSkillsAndExplicitReplayLeaveStorageUntouched() {
        val source = book()
        source.record(Skill.Proof, SkillEvent.Demonstrated)
        source.record(Skill.Clock, SkillEvent.Missed)
        source.record(Skill.Search, SkillEvent.DoneAssisted)
        val file = File(directory.root, "guidance.properties")
        val before = file.readBytes()
        assertTrue(page.open(source) { Words(it.name, "G") })
        assertEquals(3, page.rows.size)
        val previous = page.rows.first()
        assertTrue(page.open(book("b")) { Words("P", "Swipe") })
        val row = page.rows.single()
        assertEquals(Skill.Proof, row.skill)
        assertNull(page.replay(previous, false, true))
        repeat(2) { assertEquals(Replay.Demonstrate(Sample.SwipeCard), page.replay(row, false, true)) }
        assertEquals(Replay.Caption("Swipe"), page.replay(row, true, true))
        assertEquals(Replay.Caption("Swipe"), page.replay(row, false, false))
        assertContentEquals(before, file.readBytes())
        page.retire()
        source.forgetAll()
        assertNull(page.replay(row, false, true))
        assertTrue(page.open(book()) { error("forgotten") })
        assertTrue(page.rows.isEmpty())
    }

    @Test fun replacementRetiresRowsBeforeLookupAndCannotReviveStaleActions() {
        val source = book()
        Skill.entries.forEach { source.record(it, SkillEvent.DoneUnaided) }
        assertTrue(page.open(source) { Words(it.name, "G") })
        assertEquals(17, page.rows.size)
        for (row in page.rows) assertIs<Replay.Demonstrate>(page.replay(row, false, true))
        val old = page.rows.first()
        assertFalse(page.open(source) {
            assertNull(page.replay(old, false, true))
            assertTrue(page.open(source) { Words("New", "G") })
            Words("Old", "G")
        })
        assertEquals("New", page.rows.first().words.name)
        assertFalse(page.open(source) { Words(" ", "G") })
        assertTrue(page.rows.isEmpty())
        assertNull(page.replay(old, false, true))
    }

    @Test fun anotherTitleCanForgetBeforeReplayOrDuringLookup() {
        val a = book()
        val b = book("b")
        a.record(Skill.Proof, SkillEvent.DoneUnaided)
        a.record(Skill.Search, SkillEvent.Missed)
        assertTrue(page.open(a) { Words(it.name, "G") })
        val stale = page.rows.first()
        b.forgetAll()
        assertNull(page.replay(stale, true, true))
        assertTrue(page.rows.isEmpty())
        a.record(Skill.Proof, SkillEvent.DoneUnaided)
        a.record(Skill.Search, SkillEvent.Missed)
        assertNull(page.replay(stale, false, true))
        val lookedUp = mutableListOf<Skill>()
        assertFalse(page.open(a) {
            lookedUp.add(it)
            b.forgetAll()
            Words(it.name, "G")
        })
        assertEquals(listOf(Skill.Proof), lookedUp)
        assertTrue(page.rows.isEmpty())
    }

    @Test fun resetAndReplacementInsideLookupKeepOnlyTheNewRow() {
        val a = book()
        val b = book("b")
        a.record(Skill.Proof, SkillEvent.Demonstrated)
        assertFalse(page.open(a) {
            a.forgetAll()
            b.record(Skill.Search, SkillEvent.Missed)
            assertTrue(page.open(b) { Words("New", "G") })
            Words("Old", "G")
        })
        val current = page.rows.single()
        assertEquals("New", current.words.name)
        assertEquals(Replay.Demonstrate(Sample.TypeInField), page.replay(current, false, true))
        a.forgetAll()
        assertTrue(page.rows.isEmpty())
        assertNull(page.replay(current, false, true))
    }

    @Test fun unreadableHistoryDoesNotRevealPriorTipsOrOverwriteTheBook() {
        val a = book()
        a.record(Skill.Proof, SkillEvent.Demonstrated)
        assertTrue(page.open(a) { Words("P", "G") })
        val stale = page.rows.single()
        val file = File(directory.root, "guidance.properties")
        val malformed = "key=\\u00zz"
        file.writeText(malformed)
        assertNull(page.replay(stale, false, true))
        assertFalse(page.open(a) { error("Unverified") })
        assertTrue(page.rows.isEmpty())
        assertEquals(malformed, file.readText())
    }
}
