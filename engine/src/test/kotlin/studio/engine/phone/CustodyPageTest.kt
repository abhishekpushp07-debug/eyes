package studio.engine.phone

import studio.engine.director.RevealedWorld
import studio.engine.followNotices
import studio.engine.perform
import studio.engine.phone.CustodyLine.Kind
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.story.LookCost
import studio.script.model.story.PhotoTable
import studio.script.model.story.PictureFacts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Story minutes written where they are read.
internal class CustodyPageTest {
    private val sample = ExamSample
    private val wrong = sample.lock().wrongTry("0000")
    private val seen = listOf(sample.chat, wrong, sample.paper, sample.picture, sample.sheet)

    /** The phone is given back and the episode goes on to its end. */
    private fun played(
        pack: EpisodePack,
        look: (SessionState) -> Unit = {},
    ): RevealedWorld =
        sample.open(pack).use { time ->
            look(time.director.state.value)
            time.perform(Intent.Play(Input.Choose(0, 0)))
            time.followNotices()
            look(time.director.state.value)
            time.perform(Intent.Play(Input.Choose(1, 0)))
            time.followNotices()
            time.director.state.value.view
                .also { assertTrue(it.ended) }
        }

    private fun log(
        frame: SessionState,
        things: List<Target>,
    ) = things.map { sample.look(frame, it) }

    @Test
    fun aLineSaysTheMinuteAndTheNameThatThePlayerSaw() {
        val made = PhotoTable(emptyList(), emptyList(), mapOf(sample.picture.id to PictureFacts(made = sample.at(77))))
        sample.open(sample.episode(lock = sample.lock(), photos = made)).use { time ->
            val frame = time.director.state.value
            val hand = checkNotNull(Phones.inHand(frame))
            val lines = CustodyPages(sample.title, log(frame, seen)).of(frame.view, listOf(hand))
            val name =
                checkNotNull(
                    frame.view.raw.cast.threads
                        .firstOrNull { it.id == sample.chat.id },
                ).title
            assertEquals(
                listOf(
                    Triple(540, Kind.CHAT, name),
                    Triple(543, Kind.WRONG_CODE, null),
                    Triple(547, Kind.PAPER, sample.paper.id.value),
                    Triple(549, Kind.PICTURE, null),
                    Triple(550, Kind.PICTURE, sample.sheet.id.value),
                ),
                lines.map { Triple(it.at.clock.minuteOfDay, it.kind, it.name) },
            )
            assertEquals(listOf(null, null, null, sample.at(77), null), lines.map { it.taken })
            assertTrue("0000" !in lines.toString(), "Nobody reads what was typed")
        }
    }

    @Test
    fun aPhoneThatWasNeverOpenedGivesAnEmptyPage() {
        val end = played(sample.episode(lock = sample.lock()))
        assertEquals(emptyList(), CustodyPages(sample.title, emptyList()).finished(listOf(end)))
    }

    @Test
    fun onlyAnExaminationThatIsOverIsOnThePage() {
        val pages = mutableListOf<List<CustodyLine>>()
        var log = emptyList<Look>()
        played(sample.episode()) { frame ->
            if (log.isEmpty()) log = log(frame, listOf(sample.chat))
            pages.add(CustodyPages(sample.title, log).finished(listOf(frame.view)))
        }
        assertEquals(listOf(0, 1), pages.map { it.size }, "While the phone lies here, and after it went back")
    }

    @Test
    fun twoEpisodesLaterTheLinesAreTheSame() {
        var log = emptyList<Look>()
        val first = played(sample.episode(lock = sample.lock())) { if (log.isEmpty()) log = log(it, seen) }
        val then = CustodyPages(sample.title, log).finished(listOf(first))
        assertEquals(seen.size, then.size)

        val dear = sample.exam(minutes = 9).copy(cost = LookCost(chat = 8, paper = 8, picture = 8))
        val later = listOf(2, 3).map { number -> played(sample.episode(dear, number = number)) }
        val other = log.map { it.copy(episode = 2, target = Target.File(AssetId("paper-of-two"))) }
        val now = CustodyPages(sample.title, log + other).finished(listOf(first) + later)
        assertEquals(then, now.filter { it.episode == 1 })
        assertEquals(1, now.count { it.episode == 2 }, "The same thing in one examination is one line")
        assertEquals(sample.at(540), now.last().at)
        val elsewhere = log.map { it.copy(season = "another") }
        assertEquals(then, CustodyPages(sample.title, elsewhere + log).finished(listOf(first)))
    }
}
