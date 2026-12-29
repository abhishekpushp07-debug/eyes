package studio.engine

import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.ELEVEN
import studio.engine.HandOverStory.Companion.HALF
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.HandOverStory.Companion.MINUTE
import studio.engine.HandOverStory.Companion.PAIR
import studio.engine.HandOverStory.Companion.SINGLE
import studio.engine.HandOverStory.Companion.START
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.Pace
import studio.engine.director.snapshot
import studio.engine.phone.Phones
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.World
import studio.kernel.PlaceId
import studio.script.model.AttentionMode
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A change of phone is a full stop in time, to be read before, and to be taken up after. */
internal class HandOverStopTest {
    private val hour = HandOverStory()

    @Test
    fun theStoryStandsStillUntilTheOtherPhoneIsTakenUp() {
        for (pace in Pace.entries) {
            (hour.title(AttentionMode.FREE) to hour.story()).sessionClock().use { time ->
                time.perform(Intent.SetPace(pace))
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(hour.old))
                time.advance(LONG)
                val screen = time.director.state.value
                assertEquals(KIT, held(screen))
                assertTrue(screen.director.locked)
                assertNull(screen.director.lockText)
                assertNull(screen.director.focus)
                assertEquals(DirectorMode.IDLE, screen.director.mode)
                assertTrue("After" !in screen.texts(hour.one))
                time.perform(Intent.Unlock())
                assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status)
                assertEquals(
                    "After",
                    time.director.state.value
                        .texts(hour.one)
                        .last(),
                )
            }
        }
    }

    /** Two seconds always, more for a long line. A tap shortens only what is more. */
    @Test
    fun theLastRowOnTheOldPhoneIsReadToItsEnd() {
        val long = "word ".repeat(LONG_LINE).trim()
        for ((text, expected) in listOf("Short" to HOLD_MS, long to long.length * SECOND_MS / CPS)) {
            val times = (hour.title(AttentionMode.FREE) to hour.story(text)).changeAt { }
            assertEquals(expected, times, text)
        }
        assertEquals(
            HOLD_MS,
            (hour.title(AttentionMode.FREE) to hour.story(long)).changeAt {
                it.director.intent(Intent.Hurry)
            },
        )
    }

    private fun EngineFixture.changeAt(each: (SessionClock) -> Unit): Long =
        sessionClock().use { time ->
            time.director.intent(Intent.Unlock())
            time.director.intent(Intent.Focus(hour.old))
            while (held(time.director.state.value) == ASH) {
                time.advance(STEP_MS)
                each(time)
            }
            val frames = time.timeline()
            val shown = frames.first { it.state.view.revealed == SINGLE }.atMs
            frames.first { held(it.state) == KIT }.atMs - shown
        }

    @Test
    fun aSceneIsLeftAfterItsOwnTimeAndDoesNotComeAlong() {
        val room = listOf(Op.Scene(PlaceId("room"), listOf("The room."), ELEVEN), hour.handOver(KIT, ELEVEN))
        val ops = room + listOf(Op.Enter(hour.old), hour.line(hour.old, "After"), Op.Lock("End", true))
        (hour.title(AttentionMode.FOLLOW) to hour.phones(ops)).sessionClock().use { time ->
            time.advance(LONG)
            val frames = time.timeline()
            val shown = frames.first { it.state.view.revealed == PAIR }.atMs
            val stop = frames.first { held(it.state) == KIT }
            assertEquals(SCENE_MS, stop.atMs - shown)
            assertNull(stop.state.director.scene)
            assertTrue(time.director.state.value.director.locked)
        }
    }

    /** A saved game can stand at any row of the change. It always opens on the same locked phone. */
    @Test
    fun aRestoreInTheMiddleOfTheChangeGivesTheSameFrame() {
        for (mode in AttentionMode.entries) {
            val fixture = hour.title(mode) to hour.story().withHashes()
            val expected =
                fixture.sessionClock().use { time ->
                    time.perform(Intent.Unlock())
                    time.perform(Intent.Focus(hour.old))
                    time.director.state.value
                }
            for (revealed in PAIR..expected.view.revealed) {
                val point = expected.director.snapshot().copy(revealed = revealed)
                reopened(fixture, point) { rig ->
                    val session = rig.open()
                    rig.time.advanceUntilIdle()
                    val frame = session.state.value
                    assertEquals(expected.view.revealed, frame.view.revealed, "$mode $revealed")
                    assertEquals(expected.director, frame.director, "$mode $revealed")
                    assertEquals(Phones.meanwhile(expected), Phones.meanwhile(frame))
                    session.intent(Intent.Unlock())
                    session.intent(Intent.Focus(hour.one))
                    rig.time.advanceUntilIdle()
                    assertEquals(
                        "After",
                        session.state.value
                            .texts(hour.one)
                            .last(),
                    )
                    rig.close(session)
                }
            }
        }
    }

    @Test
    fun closingWhileTheLastRowIsReadPaysOnlyTheRest() {
        val fixture = hour.title(AttentionMode.FREE) to hour.story().withHashes()
        val point =
            DirectorSnapshot(
                revealed = SINGLE,
                focus = hour.old,
                locked = false,
                elapsedHoldMs = HOLD_MS - STEP_MS,
            )
        reopened(fixture, point) { rig ->
            val session = rig.open()
            rig.time.advance(STEP_MS.dec())
            assertEquals(ASH, held(session.state.value))
            rig.time.advance(SINGLE.toLong())
            assertEquals(KIT, held(session.state.value))
            rig.close(session)
        }
    }

    @Test
    fun closingAfterTheHoldLeavesOnlyWhatATapMaySkip() {
        val fixture = hour.title(AttentionMode.FREE) to hour.story("word ".repeat(LONG_LINE).trim()).withHashes()
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> fixture }).use { rig ->
            val first = rig.open()
            first.intent(Intent.Unlock())
            first.intent(Intent.Focus(hour.old))
            while (first.state.value.view.revealed < SINGLE) rig.time.advance(STEP_MS)
            rig.time.advance(HOLD_MS + STEP_MS)
            assertEquals(ASH, held(first.state.value))
            rig.close(first)
            val again = rig.open()
            assertEquals(ASH, held(again.state.value))
            again.intent(Intent.Hurry)
            rig.time.advance(START.toLong())
            assertEquals(KIT, held(again.state.value))
            rig.close(again)
        }
    }

    /** What came meanwhile was no part of the hour just played, so it changes no waiting time either. */
    @Test
    fun theStoryGoesOnAtTheSamePaceAfterARestore() {
        val fixture = hour.title(AttentionMode.FREE) to hour.story().withHashes()
        val restored = mutableSetOf<Long>()
        for (locked in listOf(true, false)) {
            reopened(fixture, DirectorSnapshot(revealed = PAIR + PAIR + PAIR, locked = locked)) { rig ->
                val session = rig.open()
                restored.add(rig.time.wait(session))
                rig.close(session)
            }
        }
        fixture.sessionClock().use { time ->
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(hour.old))
            assertEquals(restored.single(), time.wait(time.director))
        }
    }

    private fun VirtualDirector<*, *>.wait(session: TitleSession): Long {
        val from = nowMs
        session.intent(Intent.Unlock())
        while ("After" !in session.state.value.texts(hour.one)) advance(MINUTE)
        return nowMs - from
    }

    /** At the end of a road the phone comes back without a minute. The same phone again is the same stop. */
    @Test
    fun aChangeWithoutAMinuteLeavesTheClockAndTheSamePhoneStopsToo() {
        for ((phone, at) in listOf(KIT to null, ASH to ELEVEN + -HALF)) {
            val ops =
                listOf(
                    Op.Enter(hour.old),
                    hour.line(hour.old, "Before", ELEVEN),
                    hour.handOver(phone, at),
                    hour.line(hour.old, "After"),
                )
            (hour.title(AttentionMode.FREE) to hour.phones(ops + Op.Lock("End", true))).sessionClock().use { time ->
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(hour.old))
                val stop = time.director.state.value
                assertTrue(stop.director.locked)
                assertEquals(phone, held(stop))
                assertEquals(at ?: ELEVEN, stop.view.storyClock)
                assertEquals(PAIR, stop.view.revealed)
                time.perform(Intent.Unlock())
                assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status)
            }
        }
    }

    @Test
    fun aPhoneThatNobodyTookUpIsNotLaidDown() {
        (hour.title(AttentionMode.FREE) to hour.story()).sessionClock().use { time ->
            time.advance(LONG)
            assertEquals(
                listOf("Before"),
                time.director.state.value
                    .texts(hour.old),
            )
            assertEquals(ASH, held(time.director.state.value))
            time.perform(Intent.Unlock())
            assertEquals(KIT, held(time.director.state.value))
        }
    }

    /** The first row after the change is timed against the change, however far the clock jumped with it. */
    @Test
    fun aJumpOfTheClockWithTheChangeIsNotWaitedForAgain() {
        val late = ELEVEN + FAR
        val ops =
            listOf(
                Op.Enter(hour.old),
                hour.line(hour.old, "Before", ELEVEN),
                hour.handOver(KIT, late),
                hour.line(
                    hour.old,
                    "After",
                    late + MINUTE,
                ),
            )
        (hour.title(AttentionMode.FREE) to hour.phones(ops + Op.Lock("End", true))).sessionClock().use { time ->
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(hour.old))
            val taken = time.nowMs
            time.perform(Intent.Unlock())
            val shown = time.timeline().first { "After" in it.state.texts(hour.old) }.atMs
            assertTrue(shown - taken < HOLD_MS, "${shown - taken}")
        }
    }

    private fun reopened(
        fixture: EngineFixture,
        point: DirectorSnapshot,
        look: (SaveRig) -> Unit,
    ) {
        val (title, pack) = fixture
        val key = World.start(title, pack).episode
        val header = pack.header
        val current = CurrentEpisode(key, header.contentHash, header.structureHash, director = point)
        val slot = AtomicStore(MemoryFileSpace())
        slot.save(SaveFile(title.manifest.id, title.manifest.version, current = current)).getOrNull()
        SaveRig(slot, title.manifest.id, SamplePacks { _, _ -> fixture }).use(look)
    }

    private companion object {
        const val FAR = 300L
        const val HOLD_MS = 2_000L
        const val SCENE_MS = 4_200L
        const val STEP_MS = 50L
        const val LONG = 600_000L
        const val LONG_LINE = 24
        const val SECOND_MS = 1_000L
        const val CPS = 24
    }
}
