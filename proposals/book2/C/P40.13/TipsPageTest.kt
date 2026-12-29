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

    @Test fun restoredTapReadsLiveMotionAndCannotCrossAProfileChange() {
        val a = book()
        val b = SkillBook(directory.newFolder(), "a")
        for (source in listOf(a, b)) source.record(Skill.Search, SkillEvent.DoneAssisted)
        var active = a
        var reduce = false
        var reload = false
        val original = TipsPage {
            if (reload) reduce = true
            active
        }
        assertTrue(original.open(a) { Words("A", "G") })
        val old = original.rows.single()
        val next = assertNotNull(original.restore())
        val row = next.rows.single()
        assertNull(next.replay(old) { error("Retired tap") })
        var reads = 0
        reload = true
        assertEquals(Replay.Caption("G"), next.replay(row) {
            reads++
            ReplayPolicy(active, !reduce)
        })
        assertEquals(1, reads)
        assertNull(next.replay(row) {
            active = b
            ReplayPolicy(active, true)
        })
        assertTrue(next.rows.isEmpty())
        assertTrue(next.open(b) { Words("B", "G") })
        val second = next.rows.single()
        assertNull(next.replay(second) {
            assertTrue(next.open(b) { Words("New", "G") })
            ReplayPolicy(active, true)
        })
        assertEquals("New", next.rows.single().words.name)
        assertEquals(Replay.Demonstrate(Sample.TypeInField), next.replay(next.rows.single()) { ReplayPolicy(b, true) })
    }

    @Test fun forgetDuringLiveSettingsReadSuppressesTheOldTip() {
        val source = book()
        val other = book("b")
        val active = TipsPage { source }
        for (motion in listOf(false, true)) {
            source.record(Skill.Search, SkillEvent.DoneAssisted)
            assertTrue(active.open(source) { Words("S", "G") })
            val tap = active.rows.single()
            var enabled = !motion
            val result = active.replay(tap) {
                enabled = !enabled
                other.forgetAll()
                ReplayPolicy(source, enabled)
            }
            assertNull(result, "Forgotten tip during settings read")
            assertTrue(source.known().isEmpty())
            source.record(Skill.Search, SkillEvent.DoneAssisted)
            assertNull(active.replay(tap) { error("Retired tap read settings") })
            assertTrue(active.rows.isEmpty())
            assertTrue(active.open(source) { Words("S", "New") })
            val fresh = active.replay(active.rows.single()) { ReplayPolicy(source, enabled) }
            assertEquals(if (motion) Replay.Demonstrate(Sample.TypeInField) else Replay.Caption("New"), fresh)
        }
    }

    @Test fun replayCannotClearANewTitleOrPlayerPublishedDuringTheHostRead() {
        val a = book()
        val other = directory.newFolder()
        val b = SkillBook(other, "b")
        for (source in listOf(a, b)) {
            source.record(Skill.Search, SkillEvent.Missed)
            source.record(Skill.Search, SkillEvent.DoneUnaided)
        }
        val files = listOf(directory.root, other).map { File(it, "guidance.properties") }
        val before = files.associateWith { it.readBytes() }
        var current = a
        var replace: (() -> Unit)? = null
        val active = TipsPage {
            val update = replace
            replace = null
            update?.invoke()
            current
        }
        assertTrue(active.open(a) { Words("A", "G") })
        for (next in listOf(book("b"), b, book())) {
            val stale = active.rows.single()
            replace = {
                current = next
                assertTrue(active.open(next) { Words("B", "G") })
            }
            assertNull(active.replay(stale, false, true))
            val row = active.rows.single()
            assertEquals("B", row.words.name)
            assertNull(active.replay(stale, true, true))
            assertEquals(Replay.Caption("G"), active.replay(row, true, true))
            assertEquals(Replay.Demonstrate(Sample.TypeInField), active.replay(row, false, true))
        }
        for ((file, bytes) in before) assertContentEquals(bytes, file.readBytes())
    }

    @Test fun restoreAndOpenCannotTakeAReplacementOnTheSameHandle() {
        val source = book()
        source.record(Skill.Proof, SkillEvent.DoneAssisted)
        var replace = false
        lateinit var active: TipsPage
        active = TipsPage {
            if (replace) {
                replace = false
                assertTrue(active.open(source) { Words("New", "G") })
            }
            source
        }
        assertTrue(active.open(source) { Words("Old", "G") })
        val original = active.rows.single()
        replace = true
        assertNull(active.restore())
        assertNull(active.replay(original, false, true))
        val second = active.rows.single()
        replace = true
        assertFalse(active.open(source) { error("Superseded before lookup") })
        assertNull(active.replay(second, true, true))
        assertFalse(active.open(source) {
            replace = true
            Words("Old", "G")
        })
        val latest = active.rows.single()
        assertEquals("New", latest.words.name)
        assertEquals(Replay.Demonstrate(Sample.SwipeCard), active.replay(latest, false, true))
        val restored = assertNotNull(active.restore())
        assertNull(restored.replay(latest, false, true))
        assertEquals(latest.words, restored.rows.single().words)
    }

    @Test fun restoreReissuesOnlyCurrentRowsAndEqualSkillsNeverIdentifyThePlayer() {
        val a = book()
        val b = SkillBook(directory.newFolder(), "a")
        for (source in listOf(a, b)) source.record(Skill.Search, SkillEvent.DoneUnaided)
        var current = a
        var active = TipsPage { current }
        assertTrue(active.open(a) { Words("A", "G") })
        repeat(3) {
            val old = active
            val row = old.rows.single()
            active = checkNotNull(old.restore())
            assertNull(old.restore())
            assertTrue(old.rows.isEmpty())
            assertFalse(old.open(a) { error("Transferred") })
            assertNull(old.replay(row, false, true))
            assertNull(active.replay(row, true, true))
            assertEquals(Replay.Demonstrate(Sample.TypeInField), active.replay(active.rows.single(), false, true))
        }
        val stale = active.rows.single()
        current = b
        assertNull(active.restore())
        assertNull(active.replay(stale, false, true))
        assertTrue(active.rows.isEmpty())
        assertTrue(active.open(b) { Words("B", "G") })
        assertFalse(active.open(a) { error("Foreign player") })
        assertEquals("B", active.rows.single().words.name)
        assertNull(active.replay(stale, true, false))
    }

    @Test fun playerChangeDuringLookupStopsReadingAndEmptyRestoreStaysEmpty() {
        val a = book()
        val b = SkillBook(directory.newFolder(), "a")
        var current: SkillBook? = a
        val active = TipsPage { current }
        a.record(Skill.Search, SkillEvent.DoneUnaided)
        a.record(Skill.Proof, SkillEvent.Missed)
        var calls = 0
        assertFalse(active.open(a) {
            calls++
            current = b
            Words("A", "G")
        })
        assertEquals(1, calls)
        assertTrue(active.rows.isEmpty())
        assertNull(active.restore())
        assertTrue(active.open(b) { error("Unmet") })
        val empty = checkNotNull(active.restore())
        assertTrue(empty.rows.isEmpty())
        current = null
        assertNull(empty.restore())
        assertFalse(empty.open(b) { error("Detached") })
    }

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
