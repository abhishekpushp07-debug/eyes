package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.proofAnchor
import studio.engine.world.Item
import studio.engine.world.ProofAnchor
import studio.engine.world.World
import studio.engine.world.grant
import studio.engine.world.resolveAnchor
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Anchor
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// The fixture uses explicit sequence, time, duration and operation values.
@Suppress("MagicNumber")
internal class SeedProofAnchorTest {
    private val mini = sample()
    private val base = mini.second
    private val cast = mini.first.cast
    private val player = cast.contacts.single { it.kind == ContactKind.ME }.id
    private val group = cast.threads.first { it.kind == ThreadKind.GROUP }
    private val direct = cast.threads.first { it.kind == ThreadKind.CHAT }
    private val sender = direct.members.single { it != player }
    private val quoted = Anchor.ByText(group.id, "SHARED cue")
    private val last = Anchor.LastFromContact(group.id)
    private val seedAnchor = ProofAnchor(group.id, -4, sender)
    private val history =
        SeedHistory(
            listOf(
                SeedEntry(-4L, group.id, StoryInstant(1L), sender, "Shared cue"),
                SeedEntry(-3L, group.id, StoryInstant(2L), player, "Shared cue"),
                SeedEntry(-2L, group.id, StoryInstant(3L), player, "Solo"),
                SeedEntry(-1L, direct.id, StoryInstant(4L), sender, "Shared cue"),
            ),
        )
    private val title = mini.first.copy(cast = Cast(cast.contacts, cast.threads.map(::existing)), seeds = history)

    private fun existing(thread: ThreadDef): ThreadDef =
        if (thread.id == group.id || thread.id == direct.id) {
            ThreadDef(thread.id, thread.written, thread.kind, thread.title, thread.host, thread.members, true)
        } else {
            thread
        }

    @Test
    fun playerQuotesAreSearchableButCannotAnswerAProof() {
        val world = World.start(title, base)
        assertEquals(-3, world.resolveAnchor(quoted)?.seq)
        assertEquals(seedAnchor, world.proofAnchor(quoted))
        assertEquals(-4, world.resolveAnchor(last)?.seq)
        assertEquals(seedAnchor, world.proofAnchor(last))
        val playerOnly = Anchor.ByText(group.id, "solo")
        assertEquals(-2, world.resolveAnchor(playerOnly)?.seq)
        assertNull(world.proofAnchor(playerOnly))
        assertEquals(-1, world.proofAnchor(Anchor.ByText(direct.id, "shared cue"))?.seq)
    }

    @Test
    fun aMissingDirectQuoteHasOnlyAContactAndAnEmptyQuoteCannotBind() {
        val world = World.start(title, base)
        val missing = Anchor.ByText(direct.id, "missing")
        assertNull(world.resolveAnchor(missing))
        assertEquals(ProofAnchor(direct.id, null, sender), world.proofAnchor(missing))
        val invalid = Anchor.ByText(direct.id, " ... ")
        assertNull(world.resolveAnchor(invalid))
        assertNull(world.proofAnchor(invalid))
        assertNull(world.proofAnchor(null))
        val entered = world.copy(context = OpContext.InThread(group.id))
        assertEquals(seedAnchor, entered.proofAnchor(null))
    }

    @Test
    fun aGroupWithOneOtherMemberRequiresAMatchingIncomingQuote() {
        val members = listOf(player, sender)
        val pair = ThreadDef(group.id, group.written, group.kind, group.title, group.host, members, preexisting = true)
        val threads = title.cast.threads.map { if (it.id == pair.id) pair else it }
        val world = World.start(title.copy(cast = Cast(cast.contacts, threads)), base)
        assertEquals(members.toSet(), world.threads.getValue(pair.id).members)
        assertNull(world.proofAnchor(Anchor.ByText(pair.id, "missing")))
        assertEquals(seedAnchor, world.proofAnchor(quoted))
    }

    @Test
    fun voiceSearchUsesTheSameCaptionDurationAndTranscriptAtTheRevealBoundary() {
        val media = Body.Media("voice", seconds = 65, caption = "Shared cue", transcript = "Transcribed phrase")
        val ops = listOf(Op.Enter(OpContext.InThread(group.id)), Op.Say(sender, media), Op.Lock("End", true))
        val pack = EpisodePack(base.header, ops)
        val world = CheckedVm.run(pack, World.start(title, pack)).world
        assertEquals(-3, world.resolveAnchor(quoted, revealedThrough = 0)?.seq)
        for (fragment in listOf("voice note 1:05", "shared cue", "transcribed phrase")) {
            val anchor = Anchor.ByText(group.id, fragment)
            assertEquals(1, world.resolveAnchor(anchor)?.seq)
            assertEquals(ProofAnchor(group.id, 1, sender), world.proofAnchor(anchor))
        }
        assertNull(world.resolveAnchor(Anchor.ByText(group.id, "transcribed phrase"), revealedThrough = 0))
    }

    @Test
    fun aWrongPinBrushOffDoesNotRetargetTheStoredSeedAnchor() {
        val right = OptionDef("Show", pins = listOf(base.pins.first().id))
        val def = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Proof", last, listOf(right))
        val ops = listOf(Op.Enter(OpContext.InThread(group.id)), Op.Ask(0), Op.Lock("End", true))
        val pack = EpisodePack(base.header, ops, listOf(def), pins = base.pins)
        val start = World.start(title, pack)
        val wrong = base.pins.last().id
        val held = start.inventory.grant(wrong, start.seq)
        val opened = CheckedVm.run(pack, start.copy(inventory = held))
        assertEquals(Block.NeedsChoice(0), opened.block)
        assertEquals(
            seedAnchor,
            opened.world.pending
                .attempt(0)
                .anchor,
        )
        val missed = validStep(pack, opened.world, Input.Present(0, wrong))
        val reply =
            assertIs<Item.Bubble>(
                missed.emits
                    .filterIsInstance<Emit.ItemAdded>()
                    .single()
                    .item,
            )
        assertEquals(sender, reply.from)
        assertTrue(reply.seq > 0)
        assertEquals(reply.seq, missed.world.resolveAnchor(last)?.seq)
        assertEquals(-4, missed.world.resolveAnchor(last, revealedThrough = 0)?.seq)
        assertEquals(
            seedAnchor,
            assertNotNull(
                missed.world.pending
                    .attempt(0)
                    .anchor,
            ),
        )
    }
}
