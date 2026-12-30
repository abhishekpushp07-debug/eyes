package studio.engine

import kotlinx.collections.immutable.persistentMapOf
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.ELEVEN
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.HandOverStory.Companion.SINGLE
import studio.engine.HandOverStory.Companion.START
import studio.engine.director.DirectorSnapshot
import studio.engine.phone.Phones
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.PinId
import studio.script.model.AttentionMode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.PhoneTurns
import kotlin.test.Test
import kotlin.test.assertEquals

/** A phone is taken up, three messages wait there, and it is taken away again. Nobody has had time but for them. */
internal class HandOverReadingTest {
    private val hour = HandOverStory()
    private val rows = listOf(FIRST_LINE, SECOND_LINE, THIRD_LINE).map { "x".repeat(it) }
    private val first = listOf(Op.Enter(hour.old), hour.line(hour.old, "Before", ELEVEN), hour.handOver(KIT, ELEVEN))
    private val block =
        listOf(
            Op.Enter(hour.one),
            hour.line(hour.one, rows.first(), ELEVEN),
            Op.Enter(hour.two),
            hour.line(hour.two, rows[SINGLE]),
            hour.line(hour.two, rows.last()),
        )
    private val away = PhoneTurns.Away(KIT, first.size, first.size + block.lastIndex)
    private val last = listOf(hour.handOver(ASH, ELEVEN), Op.Lock("End", true))
    private val question =
        InteractionDef(
            Presentation.PROOF,
            null,
            Resolution.PATIENCE,
            "Show",
            null,
            listOf(OptionDef("Show", pins = listOf(PinId("P01")))),
        )

    @Test
    fun allThatWaitedThereCanBeReadBeforeThePhoneIsTakenAway() =
        play(hour.phones(first + block + last, listOf(away))) { time ->
            time.director.intent(Intent.Unlock())
            assertEquals(reading(rows), time.untilTakenAway { })
        }

    /** Two seconds stay. A tap skips the rest, as after a long line. */
    @Test
    fun aTapSkipsWhatIsMoreThanTheHold() =
        play(hour.phones(first + block + last, listOf(away))) { time ->
            time.director.intent(Intent.Unlock())
            assertEquals(HOLD_MS, time.untilTakenAway { time.director.intent(Intent.Hurry) })
        }

    @Test
    fun whatWasReadBeforeAQuestionWasSetAsideNeedsNoMoreTime() {
        val asking = first + block + Op.Ask(START) + last
        for ((read, left) in listOf(listOf<String>() to rows, rows.take(SINGLE) to rows.drop(SINGLE))) {
            play(hour.phones(asking, listOf(away), listOf(question))) { time ->
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(hour.one))
                val frame = time.director.state.value
                if (read.isNotEmpty()) {
                    val seq =
                        frame.view
                            .items(hour.one)
                            .last()
                            .seq
                    time.perform(Intent.Read(hour.one.id, seq, frame.playback))
                }
                time.director.intent(Intent.Play(Input.Dismiss(START)))
                assertEquals(reading(left), time.untilTakenAway { })
            }
        }
    }

    /** Closed when the hold was paid and one row was read: the two others get their whole time again. */
    @Test
    fun afterARestoreWhatIsStillUnreadHasItsWholeTime() {
        val pack = hour.phones(first + block + last, listOf(away))
        val title = hour.title(AttentionMode.FREE)
        val header = pack.header
        val revealed = World.start(title, pack).seq + ROWS
        for ((marks, left) in listOf(emptyList<Int>() to rows, listOf(FIRST_AWAY) to rows.drop(SINGLE))) {
            val point = DirectorSnapshot(revealed = revealed, locked = false, elapsedHoldMs = HOLD_MS)
            val key = World.start(title, pack).episode
            val current = CurrentEpisode(key, header.contentHash, header.structureHash, director = point)
            val read = marks.fold(persistentMapOf(hour.old.id to SINGLE)) { all, seq -> all.putting(hour.one.id, seq) }
            val slot = AtomicStore(MemoryFileSpace())
            val file = SaveFile(title.manifest.id, title.manifest.version, current = current, view = ViewState(read))
            slot.save(file).getOrNull()
            SaveRig(slot, title.manifest.id, SamplePacks { _, _ -> title to pack }).use { rig ->
                val session = rig.open()
                rig.time.advance(reading(left).dec())
                assertEquals(KIT, held(session.state.value))
                rig.time.advance(SINGLE.toLong())
                assertEquals(ASH, held(session.state.value))
                rig.close(session)
            }
        }
    }

    private fun play(
        pack: EpisodePack,
        look: (SessionClock) -> Unit,
    ) = (hour.title(AttentionMode.FREE) to pack).sessionClock().use { time ->
        time.perform(Intent.Unlock())
        assertEquals(KIT, held(time.director.state.value))
        look(time)
    }

    private fun SessionClock.untilTakenAway(each: () -> Unit): Long {
        val from = nowMs
        while (Phones.inHand(director.state.value)?.phone == KIT) {
            advance(SINGLE.toLong())
            each()
            advance(START.toLong())
        }
        return nowMs - from
    }

    private fun reading(lines: List<String>): Long = lines.sumOf { it.length * SECOND_MS / CPS }

    private companion object {
        const val FIRST_LINE = 24
        const val SECOND_LINE = 48
        const val THIRD_LINE = 72
        const val FIRST_AWAY = 3
        const val ROWS = 5
        const val HOLD_MS = 2_000L
        const val SECOND_MS = 1_000L
        const val CPS = 24
    }
}
