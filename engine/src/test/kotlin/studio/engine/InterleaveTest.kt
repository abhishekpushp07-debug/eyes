package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.director.Nudge
import studio.engine.director.PacingMath
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.director.attention
import studio.engine.director.banners
import studio.engine.director.notice
import studio.engine.director.nudgeMs
import studio.engine.director.restore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.rebuild
import studio.engine.session.restoring
import studio.engine.session.wording
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class InterleaveTest {
    private val fixture = sample()
    private val title = fixture.first
    private val a = OpContext.InThread(ThreadId("a"))
    private val b =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val c = OpContext.InThread(ThreadId("c"))

    @Test
    fun theSameOutstandingChatSurvivesWanderingAndNudgesOnce() {
        val sender =
            title.cast.contacts
                .first { it.kind == ContactKind.PERSON }
                .id
        val ops = listOf(Op.Enter(b), Op.Say(sender, Body.Text("Ping")), Op.Lock("End", true))
        val pack = EpisodePack(fixture.second.header, ops)
        val step = CheckedVm.run(pack, World.start(title, pack))
        val live = VirtualDirector({ s, clock -> RevealLoop(s, title, pack, clock, locked = false) }, { it.state })
        live.use { time ->
            val loop = time.director
            loop.focus(a)
            loop.onStep(step)
            val timing = PacingMath(title.manifest.pacing, title.cast)
            val line = Item.Bubble(ONE, null, sender, Body.Text("Ping"))
            time.advance(timing.gapBefore(line, null) + timing.typingFor(line))
            val waiting = loop.state.value
            assertEquals(DirectorMode.WAITING_FOCUS, waiting.mode)
            assertEquals(b, waiting.notices.single().context)
            assertTrue(waiting.typing.isEmpty())
            assertEquals(null, waiting.nudge)
            val delay = title.manifest.pacing.nudgeMs
            loop.focus(c)
            time.advance(delay / HALF)
            loop.focus(a)
            time.advance(delay - delay / HALF)
            assertEquals(Nudge(b), loop.state.value.nudge)
            time.advance(delay)
            assertEquals(NONE, loop.state.value.revealed)
            assertEquals(waiting.notices, loop.state.value.notices)
            val nudges =
                time.timeline().zipWithNext().count { (left, right) ->
                    left.state.nudge == null && right.state.nudge != null
                }
            assertEquals(ONE, nudges)
            loop.focus(b)
            time.advance(ZERO)
            assertEquals(ONE, loop.state.value.revealed)
        }
    }

    @Test
    fun equalBannerTextHasStableOccurrenceAndSourceIdentity() {
        val fields = mapOf("list" to "Desk: repeat · Desk: repeat")
        val pill = Item.Pill(ONE, null, SysEvent("banners", fields))
        val batch = title.banners(b, pill)
        assertEquals(listOf(NONE, ONE), batch.map { it.part })
        assertTrue(batch.all { it.seq == ONE })
        assertTrue(batch.first() != batch.last())
        assertTrue(batch.first() != title.banners(b, pill.copy(seq = ONE.inc())).first())
    }

    @Test
    fun bannersFormOneBatchEvenWhenPartsIncludeCommas() {
        val fields = mapOf("list" to "Desk: one, two · Room: three")
        val pill = Item.Pill(ONE, null, SysEvent("banners", fields))
        val attention = title.attention(b, pill, a)
        assertFalse(attention.waitForFocus)
        assertFalse(attention.notify)
        val batch = title.banners(b, pill)
        assertEquals(listOf("Desk: one, two", "Room: three"), batch.map { it.preview })
        assertTrue(title.banners(b, pill.copy(event = SysEvent("reminder"))).isEmpty())
    }

    @Test
    fun savingAMixedBurstKeepsLegacyWireKindsAndRebuildsBothParts() {
        val list = "\"Unaddressed detail\" \"${b.id.value}: Addressed detail\""
        val event = SysEvent("banners", mapOf("list" to list))
        val pack = EpisodePack(fixture.second.header, listOf(Op.Enter(b), Op.Sys(event), Op.Lock("End", true)))
        val step = CheckedVm.run(pack, World.start(title, pack))
        val item =
            step.emits
                .filterIsInstance<Emit.ItemAdded>()
                .single()
                .item
        val notices = title.banners(b, item).toPersistentList()
        val snapshot = DirectorSnapshot(revealed = item.seq, notices = notices)
        val current =
            CurrentEpisode(
                step.world.episode,
                pack.header.contentHash,
                pack.header.structureHash,
                director = snapshot,
            )
        val file = SaveFile(title.manifest.id, title.manifest.version, current = current)

        val (passive, addressed) = notices
        assertEquals(NoticeKind.BURST, passive.kind)
        assertEquals(b, addressed.context)
        val legacy = snapshot.copy(notices = persistentListOf(passive.copy(kind = NoticeKind.SYSTEM), addressed))
        val bytes = SaveCodec.encode(file)
        assertContentEquals(SaveCodec.encode(file.copy(current = current.copy(director = legacy))), bytes)

        val decoded = assertNotNull(SaveCodec.decode(bytes).getOrNull())
        val saved = assertNotNull(decoded.current?.director?.notices)
        assertEquals(legacy.notices.map { it.copy(preview = "") }, saved.toList())
        val restored = assertNotNull(rebuild(title, pack, decoded, current.seed).getOrNull()?.point)
        assertEquals(notices, restored.notices)
    }

    @Test
    fun passiveRowsCannotAdvanceRestorePastAnEarlierBannerBatch() {
        val header = fixture.second.header
        val thread = title.cast.threads.first()
        val app = OpContext.InApp(thread.host)
        val batch = SysEvent("banners", mapOf("list" to "Desk: first · · ${b.id.value}: last"))
        val pending =
            listOf(
                SysEvent("reminder", mapOf("label" to "Return")),
                SysEvent("app.notice", mapOf("text" to "Alert")),
                SysEvent("banners", mapOf("list" to "${b.id.value}: next")),
            )
        for (event in pending) {
            val ops = listOf(Op.Enter(b), Op.Sys(batch), Op.Enter(app), Op.Sys(event), Op.Lock("End", true))
            val pack = EpisodePack(header, ops)
            val step = CheckedVm.run(pack, World.start(title, pack))
            val (first, next) = step.emits.filterIsInstance<Emit.ItemAdded>()
            val shown = title.banners(b, first.item)
            assertEquals(listOf(NONE, ONE.inc()), shown.map { it.part })
            val early =
                if (event.kind == "banners") title.banners(app, next.item).single() else title.notice(app, next.item)
            val saved = (shown + early).map { it.copy(preview = "") }.toPersistentList()
            val point = DirectorSnapshot(revealed = ONE, completedEmits = step.emits.indexOf(next), notices = saved)
            val current = CurrentEpisode(step.world.episode, header.contentHash, header.structureHash, director = point)
            val file = SaveFile(title.manifest.id, title.manifest.version, current = current)
            val decoded = assertNotNull(SaveCodec.decode(SaveCodec.encode(file)).getOrNull())
            for (source in listOf(file, decoded)) {
                val boot = assertNotNull(rebuild(title, pack, source, current.seed).getOrNull())
                val screen = assertNotNull(boot.point).restore()
                val view = RevealedWorld(boot.step.world, screen.revealed, pack)
                val state = SessionState(view, screen, SessionStatus.PLAYING).restoring(boot, null)
                assertEquals(shown, screen.notices, event.kind)
                assertEquals(ONE, state.restoredThrough, event.kind)
                assertEquals(first.item, view.items(b).last(), event.kind)
                assertTrue(view.items(app).isEmpty(), event.kind)
            }
        }
    }

    @Test
    fun restoringABurstReplacesItsLegacyChatAttributionByOccurrence() {
        val event = SysEvent("banners", mapOf("list" to "\"Unaddressed detail\""))
        val pack = EpisodePack(fixture.second.header, listOf(Op.Enter(b), Op.Sys(event), Op.Lock("End", true)))
        val step = CheckedVm.run(pack, World.start(title, pack))
        val seq =
            step.emits
                .filterIsInstance<Emit.ItemAdded>()
                .single()
                .item.seq
        val saved = Notice(b, null, "", NoticeKind.SYSTEM, seq)
        val snapshot = DirectorSnapshot(revealed = seq, notices = persistentListOf(saved))
        val restored = snapshot.wording(title, pack, step).notices.single()

        assertEquals(NoticeKind.BURST, restored.kind)
        assertEquals(
            OpContext.InApp(
                title.cast.threads
                    .first()
                    .host,
            ),
            restored.context,
        )
        assertEquals("Unaddressed detail", restored.preview)

        // A fully revealed cursor must still find earlier parts at the last representable occurrence.
        val last = step.copy(world = step.world.copy(seq = Int.MAX_VALUE))
        val complete = snapshot.copy(revealed = Int.MAX_VALUE)
        assertEquals(restored, complete.wording(title, pack, last).notices.single())
    }

    @Test
    fun quotedBannersIgnoreConnectingWordsAndKeepInternalSeparators() {
        val text = """before "Desk: one, two · three" then "Room: four" after"""
        val event = SysEvent("banners", mapOf("list" to text))
        val batch = title.banners(b, Item.Pill(ONE, null, event))
        assertEquals(listOf("Desk: one, two · three", "Room: four"), batch.map { it.preview })
    }

    private companion object {
        const val ZERO = 0L
        const val NONE = 0
        const val ONE = 1
        const val HALF = 2L
    }
}
