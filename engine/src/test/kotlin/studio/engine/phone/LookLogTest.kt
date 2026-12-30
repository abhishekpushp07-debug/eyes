package studio.engine.phone

import studio.engine.perform
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.story.LockDef.Door
import studio.script.model.story.LookCost
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Story minutes written where they are read.
internal class LookLogTest {
    private val sample = ExamSample
    private val wrong = sample.lock().wrongTry("0000")

    private fun log(seen: List<Target>): List<Examination.Seen> {
        val minutes = LookMinutes(sample.title, sample.episode(lock = sample.lock()), LookCost())
        return looks(sample.spare, sample.at(540), seen, minutes)
    }

    @Test
    fun theOrderGivesTheMinutesAndTheWayInsideAThingIsFree() {
        val seen =
            listOf(
                sample.chat,
                Target.Message(sample.chat.id, "shelf"),
                sample.paper,
                Target.Line(sample.paper.id, 2),
                LogRowTarget(sample.paper.id, 1),
                sample.picture,
                wrong,
                sample.sheet,
                sample.chat,
                sample.group,
            )
        val expected =
            listOf(
                sample.chat to 540,
                sample.paper to 543,
                sample.picture to 545,
                wrong to 546,
                sample.sheet to 550,
                sample.group to 551,
            )
        assertEquals(expected.map { it.first to sample.at(it.second) }, log(seen).map { it.target to it.at })
        assertEquals(log(seen), log(seen + seen))
    }

    @Test
    fun onlyWhatLiesOnThisPhoneCanBeLookedAt() {
        val shut = sample.lock(before = Door.Folder("zip"))
        sample.open(sample.episode(lock = shut)).use { time ->
            val frame = time.director.state.value
            for (thing in listOf(sample.chat, sample.paper, sample.sheet, sample.picture)) {
                assertEquals(thing, look(frame, thing))
            }
            assertEquals(sample.chat, look(frame, Target.Message(sample.chat.id, "shelf")))
            assertNull(look(frame, sample.foreign), "It lies on the other phone")
            assertNull(look(frame, sample.group), "Nobody has written there yet")
            assertNull(look(frame, Target.Thread(ThreadId("nobody"))))
            assertNull(look(frame, Target.File(AssetId("nothing"))))
            assertNull(look(frame, sample.hidden), "It lies behind a lock")
        }
    }

    @Test
    fun aPictureInALockedAlbumLiesThereWhenTheLockIsOpen() {
        val inside = Photo(AssetId("inside"), sample.spare, "trip")
        val table = PhotoTable(listOf(PhotoTable.Album("trip", "Trip", sample.spare)), listOf(inside))
        sample.open(sample.episode(lock = sample.lock(before = Door.Album("trip")), photos = table)).use { time ->
            fun there() = sample.contents(time.director.state.value).holds(Target.File(inside.asset))
            assertFalse(there())
            time.perform(Intent.Play(Input.Choose(0, 0)))
            assertTrue(there())
        }
    }

    @Test
    fun aKnownThingAndAThingAfterTheLastMinuteAreNotWritten() {
        sample.open(sample.episode()).use { time ->
            val frame = time.director.state.value
            val once = listOf(sample.look(frame, sample.chat))
            assertNull(look(frame, sample.chat, once))
            val spent = once + (1..20).map { sample.look(frame, Target.File(AssetId("paper-$it"))) }
            assertEquals(sample.paper, look(frame, sample.paper, once))
            assertEquals(23, frame.examination(sample.title, spent)?.spent)
            val short = sample.episode(sample.exam(minutes = 3))
            sample.open(short).use { assertNull(look(it.director.state.value, sample.paper, once)) }
        }
    }

    @Test
    fun aWrongTryIsWrittenOnceAndTheRightCodeNever() {
        sample.open(sample.episode(lock = sample.lock())).use { time ->
            val frame = time.director.state.value
            val typed = Target.Text("0000")
            assertEquals(wrong, look(frame, typed))
            assertNull(look(frame, typed, listOf(sample.look(frame, wrong))))
            assertNull(look(frame, Target.Text(ExamSample.RIGHT)))
            val guess = sample.lock().wrongTry(ExamSample.GUESS)
            assertEquals(
                guess,
                look(frame, Target.Text(ExamSample.GUESS)),
                "Wrong, though the writer has an answer for it",
            )
            assertNull(look(frame, Target.Text("00")), "Too short for this pad")
            assertNull(look(frame, sample.chat), "The phone is still shut")
        }
    }

    private fun look(
        frame: SessionState,
        target: Target,
        looks: List<Look> = emptyList(),
    ): Target? = sample.contents(frame).looked(looks, target)
}
