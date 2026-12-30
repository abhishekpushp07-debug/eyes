package studio.panel

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.session.SessionStatus
import studio.script.model.seal.BuildMark
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val ONE = 1
private const val SOME_DAY = 20_000
private const val NIGHT = 14L
private const val EVENING = 21 * HOUR_MS
private val promise = PanelYes(promise = ONE)

/** He gave his word not to tell, and nothing more. The evening is the same for him, and nobody ever learns of it. */
class PanelPromiseTest {
    @get:Rule
    val disk: TemporaryFolder = TemporaryFolder()

    private val mark = BuildMark.create(ByteArray(BuildMark.LENGTH))
    private var now = PanelNow(PanelDay(SOME_DAY), EVENING)

    /**
     * What is left of a whole episode: with a night in between, and with an app that fell over in the middle of it.
     * [files] holds every file of the panel that there was while he was away, and at the end.
     */
    private class Road(
        val folder: File,
        val kept: Kept,
        val desk: PanelDesk,
        val files: Set<String>,
    )

    private fun MiniPhone.at(
        desk: PanelDesk,
        lines: String,
    ) {
        desk.see(state)
        for (input in inputs(lines)) {
            play(input)
            desk.see(state)
        }
    }

    private fun play(yes: PanelYes): Road {
        val folder = File(disk.newFolder(), "panel")
        val kept = Kept()
        val files = mutableSetOf<String>()

        fun start() = PanelDesk(folder, mark, ShownLine(MiniTitle::script)) { now }

        fun look() {
            files += folder.walk().filter(File::isFile).map(File::getName)
        }
        val first = start().apply { agree(yes) }
        MiniPhone(kept).run {
            at(first, FIRST_CHAT + TWO_WRONG_TIMES)
            first.leave()
            leaveFor(NIGHT)
        }
        look()
        now = PanelNow(PanelDay(now.day.number.inc()), now.epochMs + NIGHT * HOUR_MS)
        val second = start().apply { back() }
        MiniPhone(kept).use { it.at(second, HINT_AND_RIGHT_TIME + PICTURES_AND_SEARCH) }
        second.fell()
        look()
        val third = start().apply { back() }
        MiniPhone(kept).use {
            it.at(third, PROOF_AND_PAGE)
            assertEquals(SessionStatus.EPISODE_ENDED, it.state.status)
        }
        look()
        return Road(folder, kept, third, files)
    }

    @Test
    fun whoGivesOnlyHisWordPlaysTheWholeEveningAndLeavesNoRecord() {
        val quiet = play(promise)
        val counted = play(promise.copy(counts = ONE))
        val kinds =
            counted.desk.page.value.records
                .map { it::class }
                .toSet()
        val all = setOf(PanelRecord.Stop::class, PanelRecord.Miss::class, PanelRecord.Broken::class)
        assertTrue(kinds.containsAll(all + PanelRecord.Finished::class), "$kinds")
        val page = quiet.desk.page.value
        assertEquals(PanelFile(mark, promise.copy(day = PanelDay(SOME_DAY))), page)
        assertEquals(setOf("page.jsonl"), quiet.files)
        val written =
            quiet.folder
                .walk()
                .single(File::isFile)
                .readText()
        assertEquals(page, PanelFile.read(written), "his mark and his word")
        assertEquals(emptyList(), quiet.desk.open(PanelLine(ONE, ONE, ONE, ONE)), "and nobody asks him anything")
        assertEquals(counted.kept.save.all(), quiet.kept.save.all(), "the story is the same")
    }

    /** They come after the story and have no part in it. */
    @Test
    fun theThreeQuestionsPassedByLeaveHisSaveAsItWas() {
        val road = play(promise.copy(counts = ONE))
        val end =
            road.desk.page.value.records
                .last { it is PanelRecord.Finished }
                .at
        val save = road.kept.save.all()
        val others = {
            disk.root
                .walk()
                .filter { it.isFile && !it.startsWith(road.folder) }
                .toList()
        }
        val beside = others()
        assertFalse(save.isEmpty())
        assertEquals(AfterQuestion.entries, road.desk.open(end))
        for (question in road.desk.open(end)) road.desk.answered(end, question, null)
        assertEquals(emptyList(), road.desk.open(end))
        assertEquals(save, road.kept.save.all())
        assertEquals(beside, others())
        val untouched = play(promise.copy(counts = ONE)).kept
        MiniPhone(road.kept).close()
        MiniPhone(untouched).close()
        assertEquals(untouched.save.all(), road.kept.save.all(), "nor does the next start know of them")
    }
}
