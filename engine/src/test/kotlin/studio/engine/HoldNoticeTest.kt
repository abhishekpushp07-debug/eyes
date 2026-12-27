package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.DirectorState
import studio.engine.director.Notice
import studio.engine.director.PacingMath
import studio.engine.director.RevealLoop
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.rebuild
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.AttentionMode
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class HoldNoticeTest {
    private val fixture = sample()
    private val title = fixture.first
    private val chat =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val sender = title.cast.contacts.first { it.kind == ContactKind.PERSON && it.typing.indicator }
    private val follow by lazy { Delivery(title, Op.Say(sender.id, Body.Text("Ready"))) }
    private val free by lazy {
        val manifest =
            title.manifest.run {
                TitleManifest(
                    id,
                    name,
                    version,
                    engineApi,
                    seasons = seasons,
                    pacing = pacing,
                    attention = AttentionMode.FREE,
                )
            }
        Delivery(title.copy(manifest = manifest), Op.Sys(SysEvent("draft.deleted", mapOf("text" to "Almost"))))
    }

    @Test
    fun aNumberedReplyCannotSkipTheRemainingHold() = follow.verifyHeld(follow.numbered)

    @Test
    fun aLegacyReplyCannotSkipTheRemainingHold() = follow.verifyHeld(follow.legacy)

    @Test
    fun droppingANumberedReplyCannotPromoteItsLegacyCopy() = follow.verifyHeld(follow.numbered, follow.legacy)

    @Test
    fun aNumberedDraftCannotSkipTheRemainingHold() = free.verifyHeld(free.numbered)

    @Test
    fun anUntouchedReplyHoldKeepsItsDeadline() = follow.verifyHeld()

    @Test
    fun anUntouchedDraftHoldKeepsItsDeadline() = free.verifyHeld()

    @Test
    fun anAlreadyPostedReplyStaysPosted() = follow.verifyPosted()

    @Test
    fun anAlreadyPostedDraftStaysPosted() = free.verifyPosted()

    private inner class Delivery(
        val pack: TitlePack,
        action: Op,
    ) {
        private val direction = mapOf("stage.1" to buildJsonObject { put("hold", SECONDS) })
        private val ops = listOf(Op.Enter(chat), action, Op.Lock("End", true))
        private val episode = EpisodePack(fixture.second.header, ops, direction = direction).withHashes()
        private val start = World.start(pack, episode)
        private val step = CheckedVm.run(episode, start)
        private val item =
            step.emits
                .filterIsInstance<Emit.ItemAdded>()
                .single()
                .item
        private val timing = PacingMath(pack.manifest.pacing, pack.cast)
        private val delay = timing.gapBefore(item, null) + if (item is Item.Bubble) timing.typingFor(item) else NOW
        private val posted = capture(HOLD_MS + delay)
        val numbered = posted.notices.single().copy(preview = "")
        val legacy = numbered.copy(seq = null)

        private fun playback(point: DirectorSnapshot? = null) =
            VirtualDirector(
                { scope, clock -> RevealLoop(scope, pack, episode, clock, locked = false, restored = point) },
                { it.state },
            )

        private fun capture(at: Long) =
            playback().use { time ->
                time.director.onStep(step)
                time.advance(at)
                time.director.snapshot()
            }

        fun verifyHeld(vararg injected: Notice) {
            val held = capture(ELAPSED_MS)
            assertEquals(ELAPSED_MS, held.elapsedHoldMs)
            assertEquals(emptyList(), held.notices)
            verify(if (injected.isEmpty()) held else held.copy(notices = persistentListOf(*injected)))
        }

        fun verifyPosted() {
            assertEquals(NOW, posted.elapsedHoldMs)
            verify(posted)
        }

        private fun verify(point: DirectorSnapshot) {
            assertEquals(point.revealed.inc(), numbered.seq)
            val header = episode.header
            val current = CurrentEpisode(start.episode, header.contentHash, header.structureHash, director = point)
            val file = SaveFile(pack.manifest.id, pack.manifest.version, current = current)
            val decoded = assertNotNull(SaveCodec.decode(SaveCodec.encode(file)).getOrNull())
            val waiting = point.elapsedHoldMs > NOW
            val prior = point.notices.filter { it.seq == null }
            val delivered = prior + posted.notices
            val draft = pack.manifest.attention == AttentionMode.FREE
            val mode = if (draft) null else DirectorMode.WAITING_FOCUS
            val expected =
                buildList {
                    add(Frame(DirectorMode.IDLE, if (waiting) prior else delivered))
                    if (waiting) {
                        add(Frame(DirectorMode.HOLDING, prior))
                        add(Frame(DirectorMode.HOLDING, prior))
                        add(Frame(DirectorMode.REVEALING, prior))
                        add(Frame(DirectorMode.REVEALING, prior))
                    }
                    add(Frame(mode, delivered, draft))
                }
            val actual = listOf(file, decoded).map { recover(it, waiting) }
            assertEquals(listOf(expected, expected), actual, "Direct and decoded recovery")
        }

        private fun recover(
            file: SaveFile,
            waiting: Boolean,
        ): List<Frame> {
            val boot = assertNotNull(rebuild(pack, episode, file, assertNotNull(file.current).seed).getOrNull())
            assertNull(boot.notice)
            return playback(assertNotNull(boot.point)).use { time ->
                val state = time.director.state
                buildList {
                    add(state.value.frame())
                    time.director.onStep(boot.step)
                    time.advance(NOW)
                    if (waiting) {
                        add(state.value.frame())
                        time.advance((HOLD_MS - ELAPSED_MS).dec())
                        add(state.value.frame())
                        time.advance(TICK)
                        add(state.value.frame())
                        time.advance(delay.dec())
                        add(state.value.frame())
                        time.advance(TICK)
                    }
                    add(state.value.frame())
                }
            }
        }
    }

    // A resumed draft has no preceding gap to change IDLE to REVEALING.
    private fun DirectorState.frame() = Frame(mode.takeIf { draft == null }, notices, draft != null, revealed)

    private data class Frame(
        val mode: DirectorMode?,
        val notices: List<Notice>,
        val draft: Boolean = false,
        val revealed: Int = 0,
    )

    private companion object {
        const val SECONDS = 2
        const val HOLD_MS = 2_000L
        const val ELAPSED_MS = 750L
        const val TICK = 1L
        const val NOW = 0L
    }
}
