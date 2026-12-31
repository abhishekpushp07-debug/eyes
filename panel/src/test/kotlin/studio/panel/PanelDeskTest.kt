package studio.panel

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Input
import studio.script.model.seal.BuildMark
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PanelDeskTest {
    @get:Rule
    val disk: TemporaryFolder = TemporaryFolder()

    private val mark = mark(ONE)
    private val yes = PanelYes(promise = ONE, counts = ONE, day = PanelDay(SOME_DAY))
    private val folder by lazy { File(disk.root, "panel") }
    private val drawer by lazy { File(folder, mark.value) }
    private var clock = PanelNow(PanelDay(SOME_DAY), EVENING)

    private fun mark(seed: Int) = BuildMark.create(ByteArray(BuildMark.LENGTH) { (it * seed).toByte() })

    private fun nextStart(
        who: BuildMark = mark,
        where: File = folder,
    ) = PanelDesk(where, who, ShownLine(MiniTitle::script)) { clock }

    private fun onDisk() = PanelFile.read(File(drawer, "page.jsonl").readText())

    private fun tomorrow(after: Long = NIGHT) {
        clock = PanelNow(PanelDay(clock.day.number.inc()), clock.epochMs + after)
    }

    private fun at(line: Int) = PanelLine(season = ONE, episode = ONE, line, edition = ONE)

    @Test
    fun anEveningAnotherDayAndEveryLineOfItOnTheDisk() {
        val first = nextStart()
        first.agree(yes)
        val phone = MiniPhone(Kept())
        first.see(phone.state)
        phone.play(Input.Choose(FIRST, FIRST))
        first.see(phone.state)
        val here = assertNotNull(first.line.value)
        first.lost(here, LostWhy.WHO)
        first.leave()
        assertEquals(first.page.value, onDisk())
        phone.close()

        tomorrow()
        val second = nextStart()
        second.back()
        second.back()
        val road = second.page.value.records
        val left = road.filterIsInstance<PanelRecord.Left>().single().at
        assertEquals(PanelRecord.Stop(left, clock.day, Away.DAY), road.last())
        assertEquals(listOf(here), road.filterIsInstance<PanelRecord.Lost>().map { it.at })
        assertEquals(second.page.value, onDisk())
        assertEquals(setOf("page.jsonl"), drawer.list().orEmpty().toSet())
    }

    /** The word that the app goes away can come twice. He left when he was here last, not when the second word came. */
    @Test
    fun aSecondLeaveWithoutAReturnMovesNothing() {
        val desk = nextStart()
        desk.agree(yes)

        fun stops() =
            desk.page.value.records
                .count { it is PanelRecord.Stop }
        MiniPhone(Kept()).use { phone ->
            desk.see(phone.state)
            desk.leave()
            clock = clock.copy(epochMs = clock.epochMs + THREE_HOURS)
            desk.leave()
            tomorrow(after = TEN_HOURS)
            desk.back()
            assertEquals(ONE, stops())

            phone.playAll(FIRST_CHAT)
            desk.see(phone.state)
            desk.leave()
            clock = clock.copy(epochMs = clock.epochMs + THREE_HOURS)
            phone.playAll(TWO_WRONG_TIMES)
            desk.see(phone.state)
            desk.leave()
            tomorrow(after = TEN_HOURS)
            desk.back()
            assertEquals(ONE, stops())
        }
    }

    @Test
    fun nothingIsWrittenWithoutHisYes() {
        val desk = nextStart()
        MiniPhone(Kept()).use { desk.see(it.state) }
        desk.lost(at(ONE), null)
        desk.leave()
        assertFalse(folder.exists())
        assertEquals(emptyList(), desk.open(at(ONE)))
        desk.agree(yes)
        desk.lost(at(ONE), null)
        desk.agree(yes.copy(counts = null))
        desk.lost(at(FEW), null)
        assertEquals(
            listOf(at(ONE)),
            nextStart()
                .page.value.records
                .map { it.at },
        )
        assertFalse(
            desk.page.value
                .text()
                .contains("lost"),
        )
    }

    @Test
    fun aReplyComesOnceAndOnlyToWhoWasLostThere() {
        val desk = nextStart()
        desk.agree(yes)
        desk.lost(at(FEW), null)
        val build =
            PanelReply.read(
                PanelReply.write(
                    listOf(ONE to FEW, FEW.inc() to MANY).map { (from, to) ->
                        reply(from, to)
                    },
                ),
            )
        assertEquals(build.take(ONE), desk.replies(build))
        assertEquals(emptyList(), desk.replies(build.map { it.copy(at = it.at.copy(edition = FEW)) }))
        desk.read(build.first())
        assertEquals(emptyList(), nextStart().replies(build))
        assertEquals(emptyList(), PanelReply.read("not a list of replies"))
    }

    @Test
    fun aSecondSentenceAtTheSameLineIsShownAsWell() {
        val desk = nextStart()
        desk.agree(yes)
        desk.lost(at(ONE), null)
        val first = reply(ONE, ONE)
        desk.read(first)
        val second = first.copy(text = "And now it stands in the chat as well.")
        assertEquals(listOf(second), nextStart().replies(listOf(first, second)))
    }

    private fun reply(
        from: Int,
        to: Int,
    ) = PanelReply(at(from), to, "21:14", "The hint now says what the pin is for.")

    @Test
    fun nobodyIsAskedTwice() {
        val desk = nextStart()
        desk.agree(yes)
        assertEquals(AfterQuestion.entries, desk.open(at(MANY)))
        desk.answered(at(MANY), AfterQuestion.NEXT_TONIGHT, AfterAnswer.YES)
        desk.answered(at(MANY), AfterQuestion.HARDEST, null)
        assertEquals(listOf(AfterQuestion.REMEMBER), nextStart().open(at(FEW)))
        assertEquals(AfterQuestion.entries, nextStart().open(at(ONE).copy(episode = FEW)))
    }

    @Test
    fun hisOwnWordsLeaveOnlyWhenHeTicksThem() {
        val desk = nextStart()
        desk.agree(yes)
        val words = PanelWords(at(ONE), clock.day, "The bag at the gate")
        desk.say(words)
        assertEquals(listOf(words), nextStart().page.value.words)
        assertFalse("gate" in nextStart().page.value.text())
        assertFalse("gate" in File(drawer, "page.jsonl").readText())
        desk.say(words.copy(ticked = true))
        assertTrue("gate" in nextStart().page.value.text())
        desk.say(words.copy(text = " "))
        assertEquals(emptyList(), nextStart().page.value.words)
    }

    /** Who is not counted can still write to the writer, and he hears what became of it. */
    @Test
    fun whatHeWroteAndTickedIsAnsweredOnce() {
        val desk = nextStart()
        desk.agree(yes.copy(counts = null))
        val words = PanelWords(at(ONE), clock.day, "The bag at the gate")
        val build = listOf(reply(ONE, ONE).copy(wrote = clock.day), reply(ONE, ONE).copy(text = "To the lost."))
        desk.say(words)
        assertEquals(emptyList(), desk.replies(build))
        desk.say(words.copy(ticked = true))
        assertEquals(build.take(ONE), desk.replies(build))
        desk.read(build.first())
        assertEquals(emptyList(), nextStart().replies(build))
    }

    /** A file without its day calls nobody silent, and what he deleted since the last one would still be counted. */
    @Test
    fun whatHeHandsInSaysOnWhichDay() {
        val desk = nextStart().apply { agree(yes) }
        desk.lost(at(ONE), null)
        val first = assertNotNull(PanelFile.read(desk.handOver()))
        assertEquals(desk.page.value.copy(paper = PanelPaper(clock.day)), first)
        assertNull(onDisk()?.paper?.handed)
        desk.erase()
        tomorrow()
        val second = assertNotNull(PanelFile.read(desk.handOver()))
        assertEquals(emptySet(), PanelReport.of(listOf(first, second)).lines.keys)
    }

    @Test
    fun whatHeTakesBackIsGone() {
        val desk = nextStart()
        desk.agree(yes)
        desk.lost(at(ONE), null)
        desk.say(PanelWords(at(ONE), clock.day, "mine"))
        desk.erase()
        assertEquals(PanelFile(mark, yes, words = desk.page.value.words), nextStart().page.value)
        desk.lost(at(ONE), null)
        assertEquals(
            ONE,
            nextStart()
                .page.value.records.size,
        )
        assertTrue(desk.forget())
        desk.agree(yes)
        desk.lost(at(FEW), null)
        desk.say(PanelWords(at(ONE), clock.day, "after"))
        desk.leave()
        assertFalse(folder.exists())
        assertNull(desk.line.value)
    }

    @Test
    fun aFullDiskAndABrokenFileNeverStopHim() {
        val blocked = disk.newFile()
        val desk = nextStart(where = blocked)
        desk.agree(yes)
        desk.lost(at(ONE), null)
        desk.say(PanelWords(at(ONE), clock.day, "mine"))
        desk.back()
        desk.leave()
        assertEquals(ONE, desk.page.value.records.size)

        drawer.mkdirs()
        val names = listOf("page.jsonl", "words.jsonl", "pause.json", "replies.jsonl")
        for (name in names) File(drawer, name).writeText("\u0000{")
        val other = nextStart()
        other.back()
        other.agree(yes)
        assertEquals(PanelFile(mark, yes, paper = PanelPaper(aside = true)), nextStart().page.value)
    }

    /** Two people, one phone: whoever comes in with another invitation begins with an empty page. */
    @Test
    fun thePageOfOneInvitationIsNotShownToTheNext() {
        nextStart().run {
            agree(yes)
            lost(at(ONE), null)
        }
        val other = nextStart(mark(FEW))
        assertEquals(PanelFile(mark(FEW)), other.page.value)
        other.agree(yes)
        other.lost(at(FEW), null)
        assertEquals(
            listOf(at(ONE)),
            nextStart()
                .page.value.records
                .map { it.at },
        )
        assertEquals(
            listOf(at(FEW)),
            nextStart(mark(FEW))
                .page.value.records
                .map { it.at },
        )
        assertTrue(other.forget())
        assertFalse(folder.exists())
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val FEW = 3
        const val MANY = 9
        const val SOME_DAY = 20_000
        const val EVENING = SOME_DAY * 24 * HOUR_MS
        const val THREE_HOURS = 3 * HOUR_MS
        const val TEN_HOURS = 10 * HOUR_MS
        const val NIGHT = 14 * HOUR_MS
    }
}
