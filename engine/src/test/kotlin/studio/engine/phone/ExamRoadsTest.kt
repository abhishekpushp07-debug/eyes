package studio.engine.phone

import kotlinx.coroutines.launch
import org.junit.Test
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.DirectorMode
import studio.engine.director.Notice
import studio.engine.director.Pace
import studio.engine.query.InteractionView
import studio.engine.sample
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.story.ExamTable
import studio.script.model.story.LockTable
import studio.script.model.story.PhotoTable
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The practice story of a phone in a bag, on the three roads through it, with the real session and its save. */
@Suppress("MagicNumber") // Questions and options in the order of the script, minutes of the purse.
internal class ExamRoadsTest {
    private val title = sample(STORY).first
    private val made = Input.Submit(0, DetailTarget(AssetId("gate"), "made"))
    private val rosa = Target.Thread(ThreadId("found-rosa"))
    private val cars = Target.File(AssetId("cars"))
    private val door = Target.File(AssetId("shed-door"))
    private val keys = Target.File(AssetId("keys"))

    private val right =
        listOf(
            made,
            Input.Submit(1, Target.Text("1407")),
            Input.Submit(2, LogRowTarget(cars.id, 2)),
            Input.Submit(3, Target.Text("14789")),
            Input.Submit(4, Target.Line(keys.id, 2)),
        )

    private inner class Play(
        private val rig: SaveRig,
    ) {
        val session: TitleSession = rig.open()

        init {
            session.intent(Intent.SetPace(Pace.INSTANT))
            settle()
        }

        val flags: Set<String> get() =
            session.state.value.view.raw.flags
                .mapTo(mutableSetOf()) { it.value }
        val asks: Int? get() =
            session.state.value.interaction
                ?.index
        val left: Int? get() = session.examination(session.state.value, title)?.left

        fun give(vararg inputs: Input) =
            inputs.forEach { input ->
                session.intent(Intent.Play(input))
                settle()
            }

        fun look(vararg things: Target) =
            things.forEach { thing ->
                session.intent(Intent.Look(session.state.value.playback, thing))
                settle()
            }

        fun pass() = rig.time.advance(60_000)

        /** The screen says so once the purse is empty, and not before. */
        fun over() {
            assertEquals(0, left)
            assertTrue(session.endExamination(session.state.value, title))
            settle()
        }

        fun next() {
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            session.intent(Intent.StartEpisode(2))
            settle()
        }

        /** What the bag's list says next day: the minute after ten, and the thing. */
        fun list(): List<String> {
            var lines: List<Examination.Line>? = null
            rig.time.scope.launch { lines = session.pastCustody(session.state.value, title) }
            rig.time.advance(0)
            return assertNotNull(lines).map { "${it.at.clock.minuteOfDay - TEN} ${it.kind} ${it.name}" }
        }

        /** Follows the story: takes up the phone it lays there, sends what stands ready, opens what came. */
        private fun settle() {
            repeat(50) {
                rig.goOn(session)
                if (session.state.value.director.ready == null) return
                session.intent(Intent.Play(Input.Send))
            }
        }
    }

    private fun play(road: Play.() -> Unit) =
        SaveRig(AtomicStore(MemoryFileSpace()), title.manifest.id, SamplePacks { _, number -> sample(STORY, number) })
            .use { rig -> Play(rig).road() }

    @Test
    fun solved() =
        play {
            give(right[0])
            assertEquals(1 to 16, asks to left)
            give(right[1])
            look(rosa, door, cars)
            give(right[2], right[3])
            look(keys)
            assertEquals(4 to 8, asks to left, "Whoever knows the way has half of his time left")
            give(right[4])
            // The save keeps which option it was, and no code.
            val kept = right.map { if (it.target is Target.Text) Input.Choose(it.interaction, 0) else it }
            assertEquals(kept, session.journal.inputs.filter { it != Input.Send })
            assertEquals(setOf("OPEN", "YARD", "SHED"), flags)
            next()
            assertEquals(setOf("OPEN", "YARD", "SHED"), flags)
            val list = listOf("10 CHAT Rosa", "13 PICTURE null", "14 PAPER Shared car, 9 May", "16 PAPER Who has a key")
            assertEquals(list, list())
        }

    /** The conversations of last week lie there and do not come. Nobody helps the story on, and it asks at once. */
    @Test
    fun theFirstQuestionCostsNothing() =
        play {
            give(right[0])
            session.intent(Intent.Play(right[1]))
            pass()
            assertEquals(2 to 16, asks to left)
            val story = session.state.value.director
            assertEquals(DirectorMode.IDLE to emptyList<Notice>(), story.mode to story.notices)
        }

    /** He chooses the reason from the list, after a wrong one, and stands where the solver stands. */
    @Test
    fun chosenByReason() =
        play {
            give(made, Input.Choose(1, 1))
            assertEquals(1 to 12, asks to left, "A wrong reason costs what a wrong code costs")
            give(Input.Choose(1, 0), Input.Choose(2, 0), Input.Choose(3, 0), Input.Choose(4, 0))
            assertEquals(setOf("OPEN", "YARD", "SHED"), flags)
            next()
            assertEquals(listOf("10 WRONG_CODE null"), list())
        }

    @Test
    fun timeOverBeforeThePhoneOpens() =
        play {
            give(made)
            look(Target.Text("0147"), Target.Text("0174"), Target.Text("0417"))
            assertEquals(1 to 4, asks to left)
            look(Target.Text("0471"))
            over()
            assertEquals(Input.Timeout(1), session.journal.inputs.last { it != Input.Send })
            assertEquals(emptySet(), flags)
            next()
            assertEquals(listOf(10, 14, 18, 22).map { "$it WRONG_CODE null" }, list())
        }

    /** Five conversations and a paper later the purse is empty, and half of the phone was never seen. */
    @Test
    fun timeOverAmongTheThings() =
        play {
            give(made, Input.Submit(1, Target.Text("1407")))
            val chats = listOf("found-rosa", "found-lorne", "found-beds", "found-nell", "found-sms-depot")
            look(*chats.map { Target.Thread(ThreadId(it)) }.toTypedArray())
            assertEquals(2 to 1, asks to left)
            assertFalse(session.endExamination(session.state.value, title), "A minute is a minute")
            look(cars)
            over()
            val asked = session.journal.inputs.filter { it != Input.Send }
            assertEquals(Input.Timeout(2), asked.last())
            assertTrue("LATE" in flags && "SHED" !in flags)
            next()
            assertEquals(6, list().size)
        }

    /** Forty players who open whatever lies there and answer whenever they like. Each of them comes to the end. */
    @Test
    fun whoeverOpensThingsAtRandomStillReachesAnEnd() {
        val chats = listOf("rosa", "lorne", "beds", "nell", "sms-depot").map { Target.Thread(ThreadId("found-$it")) }
        val codes = listOf("0147", "7410", "1111", "14753", "12369").map { Target.Text(it) }
        val things = listOf(cars, door, keys, rosa) + chats + codes
        val ends = mutableMapOf<Set<String>, Int>()
        for (seed in 0 until 40) {
            val dice = Dice(Rng(seed.toLong()))
            play {
                repeat(60) {
                    val asked = session.state.value.interaction ?: return@repeat
                    when {
                        left == 0 -> {
                            over()
                        }

                        left != null && dice.below(4) > 0 -> {
                            look(dice.of(things))
                        }

                        else -> {
                            give(answer(asked, dice))
                        }
                    }
                }
                assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status, "seed $seed")
                ends.merge(flags, 1, Int::plus)
                next()
            }
        }
        System.out.appendLine("Practice story by chance: $ends")
        assertTrue(setOf("OPEN", "LATE") in ends && emptySet() in ends, ends.toString())
    }

    /** The words on the bag, a pad and the place of a picture are mended in the middle of a visit. */
    @Test
    fun aMendedWordDoesNotBeginTheDayAgain() {
        var day = sample(STORY).second
        val packs = SamplePacks { _, _ -> title to day }
        SaveRig(AtomicStore(MemoryFileSpace()), title.manifest.id, packs).use { rig ->
            val before = Play(rig)
            before.give(right[0], right[1])
            before.look(rosa, door)
            rig.close(before.session)
            day = day.mended()
            val after = Play(rig)
            assertNull(after.session.state.value.notice)
            assertEquals(before.session.journal, after.session.journal)
            assertEquals(2 to 12, after.asks to after.left)
            assertEquals(
                "Shelf 2",
                after.session
                    .examination(after.session.state.value, title)
                    ?.exam
                    ?.note,
            )
            rig.close(after.session)
        }
    }

    private fun EpisodePack.mended(): EpisodePack {
        val exams = assertNotNull(ExamTable.TABLE.of(this)).exams.map { it.copy(note = "Shelf 2") }
        val photos = assertNotNull(PhotoTable.TABLE.of(this))
        val moved = PhotoTable(photos.albums, photos.photos.map { it.copy(place = "The yard") })
        val locks = assertNotNull(LockTable.TABLE.of(this)).locks.map { it.copy(minutes = it.minutes.inc()) }
        val shown =
            mapOf(
                ExamTable.TABLE.name to ExamTable.TABLE.encode(ExamTable(exams)),
                PhotoTable.TABLE.name to PhotoTable.TABLE.encode(moved),
                LockTable.TABLE.name to LockTable.TABLE.encode(LockTable(locks)),
            )
        return withTables(tables, shown).withHashes().also { assertNotEquals(this, it) }
    }

    /** A reason from the list once it is there, before that the thing itself, right or wrong. */
    private fun answer(
        asked: InteractionView,
        dice: Dice,
    ): Input {
        val reasons = asked.options.filterNot { it.tried }
        val tried = listOf(right[asked.index].target, DetailTarget(AssetId("gate"), "sent"), Target.Text("1111"))
        return if (reasons.isEmpty()) {
            Input.Submit(asked.index, dice.of(tried))
        } else {
            Input.Choose(asked.index, dice.of(reasons).index)
        }
    }

    private class Dice(
        private var rng: Rng,
    ) {
        fun below(bound: Int): Int = rng.nextInt(bound).also { rng = it.second }.first

        fun <T> of(things: List<T>): T = things[below(things.size)]
    }

    private companion object {
        const val STORY = "p58"
        const val TEN = 600
    }
}
