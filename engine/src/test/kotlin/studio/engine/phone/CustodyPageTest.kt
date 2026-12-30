package studio.engine.phone

import kotlinx.coroutines.launch
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.perform
import studio.engine.phone.Examination.Line
import studio.engine.phone.Examination.Line.Kind
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.LockDef
import studio.script.model.story.LookCost
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.StoryEvents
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
            time.goOn()
            look(time.director.state.value)
            time.perform(Intent.Play(Input.Choose(1, 0)))
            time.goOn()
            time.director.state.value.view
                .also { assertTrue(it.ended) }
        }

    private fun log(
        frame: SessionState,
        things: List<Target>,
    ) = things.map { sample.look(frame, it) }

    @Test
    fun aLineSaysTheMinuteAndTheNameThatThePlayerSaw() {
        val made = PhotoTable(emptyList(), listOf(Photo(sample.picture.id, sample.spare, made = sample.at(77))))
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
            val lock = Target.Text(sample.lock().id)
            assertEquals(listOf(sample.chat, lock, sample.paper, sample.picture, sample.sheet), lines.map { it.target })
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
        val pages = mutableListOf<List<Line>>()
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
        val other =
            log.map { it.copy(episode = 2, target = Target.File(AssetId("paper-of-two"))) } +
                log.first().copy(episode = 2)
        val now = CustodyPages(sample.title, log + other).finished(listOf(first) + later)
        assertEquals(then, now.filter { it.episode == 1 })
        // The same thing in one examination is one line, and the next one waits for the price that this phone has.
        assertEquals(listOf(sample.at(540), sample.at(548)), now.filter { it.episode == 2 }.map { it.at })
        val elsewhere = log.map { it.copy(season = "another") }
        assertEquals(then, CustodyPages(sample.title, elsewhere + log).finished(listOf(first)))
    }

    /** The real road: three episodes in one save, and the page is asked for in the last one. */
    @Test
    fun aRunningSeasonReadsItsOwnPastFromTheSave() {
        val packs = SamplePacks { _, number -> sample.title to sample.episode(lock = sample.lock(), number = number) }
        SaveRig(AtomicStore(MemoryFileSpace()), sample.title.manifest.id, packs).use { rig ->
            val session = rig.open()
            session.intent(Intent.SetPace(Pace.INSTANT))
            rig.goOn(session)
            session.intent(Intent.Look(session.state.value.playback, Target.Text("0000")))
            rig.goOn(session)
            val open = session.state.value
            assertEquals(1, session.custody(open, sample.title).size)
            assertEquals(emptyList(), rig.past(session), "It is not over yet")
            rig.answer(session)
            assertEquals(emptyList(), session.custody(session.state.value, sample.title), "The phone went back")
            assertEquals(emptyList(), session.custody(open, sample.title), "Nor does an old frame bring it back")
            val old = session.state.value
            val then = rig.past(session)
            assertEquals(listOf(Kind.WRONG_CODE to sample.at(540)), then.map { it.kind to it.at })
            for (number in listOf(2, 3)) {
                session.intent(Intent.StartEpisode(number))
                rig.goOn(session)
                assertEquals(number, session.state.value.episode.episode)
                assertEquals(then, rig.past(session))
                rig.answer(session)
            }
            assertEquals(emptyList(), rig.past(session, old), "A page that is gone reads nothing")
            rig.close(session)
        }
    }

    /** A look keeps the name of its thing and which visit it was, no row, so an update leaves an old page as it was. */
    @Test
    fun aMessageMoreInFrontChangesNoLineOfAnOldPage() {
        val lock = sample.lock(before = LockDef.Door.Folder("zip"))
        var first = sample.episode(lock = lock)
        val packs = SamplePacks { _, number -> sample.title to if (number == 1) first else sample.episode(number = 2) }
        SaveRig(AtomicStore(MemoryFileSpace()), sample.title.manifest.id, packs).use { rig ->
            val session = rig.open()
            session.intent(Intent.SetPace(Pace.INSTANT))
            rig.goOn(session)
            for (thing in listOf(sample.chat, Target.Text("0000"), sample.paper)) {
                session.intent(Intent.Look(session.state.value.playback, thing))
                rig.goOn(session)
            }
            rig.answer(session)
            session.intent(Intent.StartEpisode(2))
            rig.goOn(session)
            val then = rig.past(session)
            assertEquals(listOf(Kind.CHAT, Kind.WRONG_CODE, Kind.PAPER), then.map { it.kind })
            assertEquals(listOf(sample.chat, Target.Text(lock.id), sample.paper), then.map { it.target })
            rig.close(session)
            first = sample.episode(lock = lock, front = 1).withHashes()
            val later = rig.open()
            assertEquals(then, rig.past(later))
            rig.close(later)
        }
    }

    /** The desk gives the same phone out twice in one day. Each time it is looked through anew, and the list has both. */
    @Test
    fun aSecondVisitOnOneDayHasItsOwnPurseAndItsOwnLines() {
        val again =
            listOf(
                Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "spare", "holder" to "ash")), sample.at(660)),
                Op.Enter(OpContext.InThread(sample.chat.id)),
                Op.Say(ContactId("nell"), Body.Text("Once more, then"), sample.at(661)),
            )
        val first =
            with(sample.episode(sample.exam(minutes = 3))) {
                EpisodePack(header, ops.dropLast(2) + again + ops.takeLast(2), interactions, direction = direction)
                    .withTables(tables)
            }
        val packs = SamplePacks { _, number -> sample.title to if (number == 1) first else sample.episode(number = 2) }
        SaveRig(AtomicStore(MemoryFileSpace()), sample.title.manifest.id, packs).use { rig ->
            val session = rig.open()
            session.intent(Intent.SetPace(Pace.INSTANT))
            rig.goOn(session)

            fun left() = session.examination(session.state.value, sample.title)?.left

            fun look() {
                session.intent(Intent.Look(session.state.value.playback, sample.chat))
                rig.goOn(session)
            }
            look()
            assertEquals(0, left())
            session.intent(Intent.Play(Input.Choose(0, 0)))
            rig.goOn(session)
            assertEquals(3, left())
            look()
            assertEquals(0, left())
            rig.answer(session)
            session.intent(Intent.StartEpisode(2))
            rig.goOn(session)
            val lines = rig.past(session).map { it.kind to it.at }
            assertEquals(listOf(Kind.CHAT to sample.at(540), Kind.CHAT to sample.at(660)), lines)
        }
    }

    @Test
    fun aPictureWithoutAFileIsCalledByTheWordsUnderIt() {
        val twice = listOf(5, 7).map { AssetRef(sample.picture.id.value, "image", placeholder = true, op = it) }
        sample.open(sample.episode(art = twice, again = true)).use { time ->
            val frame = time.director.state.value
            time.perform(Intent.Look(frame.playback, sample.picture))
            val line = time.director.custody(time.director.state.value, sample.title).single()
            assertEquals(Triple(Kind.PICTURE, "Once more", sample.at(542)), Triple(line.kind, line.name, line.taken))
        }
    }

    /** A picture that he saw in the files and in a message is called by its file. Nobody has taken a paper with a camera. */
    @Test
    fun aFileKeepsItsOwnNameAndAPaperHasNoMinuteOfACamera() {
        for ((thing, taken) in listOf(sample.sheet to sample.at(542), sample.paper to null)) {
            val sent = listOf(5, 7).map { AssetRef(thing.id.value, "image", placeholder = true, op = it) }
            sample.open(sample.episode(art = sent, again = true)).use { time ->
                time.perform(Intent.Look(time.director.state.value.playback, thing))
                val line = time.director.custody(time.director.state.value, sample.title).single()
                assertEquals(thing.id.value to taken, line.name to line.taken)
            }
        }
    }

    private fun SaveRig.answer(session: TitleSession) {
        for (question in listOf(0, 1)) {
            session.intent(Intent.Play(Input.Choose(question, 0)))
            goOn(session)
        }
        assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
    }

    private fun SaveRig.past(
        session: TitleSession,
        frame: SessionState = session.state.value,
    ): List<Line> {
        var lines: List<Line>? = null
        time.scope.launch { lines = session.pastCustody(frame, sample.title) }
        time.advance(0)
        return checkNotNull(lines)
    }
}
