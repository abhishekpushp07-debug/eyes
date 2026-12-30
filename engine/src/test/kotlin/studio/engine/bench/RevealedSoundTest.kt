package studio.engine.bench

import org.junit.Test
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.SessionClock
import studio.engine.bench.BenchStory.bench
import studio.engine.bench.BenchStory.chat
import studio.engine.bench.BenchStory.guest
import studio.engine.bench.BenchStory.hour
import studio.engine.bench.BenchStory.second
import studio.engine.bench.BenchStory.text
import studio.engine.bench.BenchStory.voice
import studio.engine.director.Pace
import studio.engine.edit.worded
import studio.engine.followNotices
import studio.engine.perform
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.SoundTable
import studio.script.model.story.StoryLine
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class RevealedSoundTest {
    private val sources =
        mapOf(
            "register" to LogRowTarget(BenchStory.register, 1),
            "line" to Target.Line(BenchStory.register, 1),
            "paper" to Target.File(BenchStory.register),
            "words" to Target.Message(chat.id, "register"),
            "voice" to Target.Message(chat.id, "it rang"),
            "picture" to Target.Hotspot(AssetId("two"), "clock"),
            "old" to Target.Message(BenchStory.oldChat, "gong"),
            "pin" to Target.Pin(BenchStory.ticket),
            "never" to Target.File(AssetId("nowhere")),
            "unknown" to Target.App(AppId("chat")),
        )
    private val sound =
        SoundTable(listOf("two", "later", "side", "one").map(::bench), sources.map { (id, source) -> hour(id, source) })
    private val ops =
        listOf(
            voice("one"),
            Op.Ask(0),
            Op.JumpUnless(assertNotNull(FlagExpr.parse("SHOW").getOrNull()), 5),
            voice("side"),
            text("The register is open"),
            voice("two"),
            voice("one"),
            Op.Grant(BenchStory.ticket, GrantMode.AUTO),
            Op.Ask(1),
            voice("later"),
        )
    private val story =
        listOf(OptionDef("A", flags = listOf(FlagId("SHOW"))), OptionDef("B")).let { options ->
            val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, options)
            BenchStory.story(ops, listOf(ask, ask), sound, registerAt = 5)
        }

    /** What a row brings to light, told a second time and without the engine. */
    private fun shows(row: Item): List<String> =
        when ((row as? Item.Bubble)?.body) {
            is Body.Text -> listOf("register", "line", "paper", "words")
            voice("two").body -> listOf("voice", "picture")
            is Body.Media -> listOf("voice")
            else -> if (row is Item.PinDrop) listOf("old", "pin") else emptyList()
        }

    private fun SoundTable.names() = benches.map { it.note.value } to hours.map { it.id }

    private fun TitleSession.now() = assertNotNull(Bench.revealed(this, state.value)).names()

    private fun SessionClock.begin(pace: Pace) {
        perform(Intent.SetPace(pace))
        perform(Intent.Unlock())
        perform(Intent.Focus(chat))
    }

    @Test
    fun aRecordingBehindABranchNotTakenNeverAppears() {
        for ((option, expected) in listOf(listOf("one", "side", "two"), listOf("one", "two")).withIndex()) {
            story.sessionClock().use { time ->
                val seen = mutableSetOf<List<String>>()
                val session = time.director
                time.observe(
                    session.state,
                ) { frame -> Bench.revealed(session, frame)?.let { seen += it.names().first } }
                time.begin(Pace.INSTANT)
                assertEquals(listOf("one"), session.now().first)
                time.perform(Intent.Play(Input.Choose(0, option)))
                assertEquals(expected, session.now().first)
                assertTrue(
                    seen.all { it == expected.take(it.size) },
                    "In the order in which they came, and nothing else: $seen",
                )
            }
        }
    }

    @Test
    fun aRecordingBearsTheNameOfWhoeverSentItFirst() =
        story.sessionClock().use { time ->
            val session = time.director
            time.begin(Pace.INSTANT)
            val sent = assertNotNull(Bench.sent(session.state.value, AssetId("one")))
            val row =
                session.state.value.view
                    .items(chat)
                    .first()
            assertEquals("A" to row.at, sent.name to sent.at)
            assertNull(Bench.sent(session.state.value, AssetId("later")), "Nobody has sent it yet")
        }

    /** The chat that stands first in the cast is the one that brings its recordings last. */
    @Test
    fun twoChatsBringTheirRecordingsInTheOrderOfTheStory() {
        val ops =
            listOf(Op.Enter(second), voice("two", guest), Op.Enter(chat), voice("one"), voice("two"), Op.Ask(0))
        val both = SoundTable(listOf("one", "two").map(::bench), emptyList())
        BenchStory.story(ops, story.second.interactions, both).sessionClock().use { time ->
            val session = time.director
            time.begin(Pace.INSTANT)
            time.followNotices()
            assertEquals(listOf("two", "one"), session.now().first)
            assertEquals(
                "C",
                Bench.sent(session.state.value, AssetId("two"))?.name,
                "Whoever sent it on is not its sender",
            )
        }
    }

    /** She takes it down again, and he has heard it. Without it a question about it would have no answer any more. */
    @Test
    fun aRecordingThatWasTakenDownStaysOnTheBench() {
        val ops = listOf(voice("one"), Op.Sys(SysEvent(Edit.DELETED)), Op.Ask(0))
        val (title, pack) = BenchStory.story(ops, story.second.interactions, sound)
        val (note, gone) = listOf(1, 2).map { StoryLine(pack.header.season, pack.header.episode, it) }
        val down = EditTable.TABLE.name to EditTable.TABLE.encode(EditTable(listOf(Edit(gone, note))))
        val taken = EpisodePack(pack.header, pack.ops, pack.interactions, direction = pack.direction + down)
        (title to taken.withHashes()).sessionClock().use { time ->
            val session = time.director
            time.begin(Pace.INSTANT)
            val rows =
                session.state.value.view
                    .worded(chat)
            assertTrue(rows.none { it is Item.Bubble }, "$rows")
            val (benches, hours) = session.now()
            assertEquals(listOf("one"), benches)
            assertTrue("voice" in hours, "What was said in it is known as well: $hours")
            assertEquals("A", Bench.sent(session.state.value, AssetId("one"))?.name)
        }
    }

    @Test
    fun anHourAppearsWithTheVeryRowThatShowsItsSource() {
        story.sessionClock().use { time ->
            val session = time.director
            val steps = mutableSetOf<Pair<Set<String>, List<String>>>()
            time.observe(session.state) { frame ->
                val hours = Bench.revealed(session, frame)?.names()?.second ?: return@observe
                val shown =
                    frame.view
                        .items(chat)
                        .flatMap(::shows)
                        .toSet()
                steps += shown to hours
            }
            time.begin(Pace.NORMAL)
            time.perform(Intent.Play(Input.Choose(0, 0)))
            for ((shown, hours) in steps) assertEquals(sources.keys.filter { it in shown }, hours)
            assertEquals(listOf(0, 1, 5, 6, 8), steps.map { it.first.size }.sorted(), "Each was seen to come")
        }
    }

    @Test
    fun aRestoredSessionKnowsTheSame() {
        val store = AtomicStore(MemoryFileSpace())
        SaveRig(store, story.first.manifest.id, SamplePacks { _, _ -> story }).use { rig ->
            val first = rig.open()
            for (intent in listOf(
                Intent.SetPace(Pace.INSTANT),
                Intent.Unlock(),
                Intent.Focus(chat),
            )) {
                first.intent(intent)
            }
            rig.time.advanceUntilIdle()
            first.intent(Intent.Play(Input.Choose(0, 0)))
            rig.time.advanceUntilIdle()
            val before = first.now()
            assertEquals(listOf("one", "side", "two"), before.first)
            assertEquals(8, before.second.size)
            rig.close(first)
            val again = rig.open()
            again.intent(Intent.Unlock())
            rig.time.advanceUntilIdle()
            assertEquals(before, again.now())
        }
    }

    @Test
    fun aLockedPhoneOrAnOldFrameAnswersNothingAtAll() {
        story.sessionClock().use { time ->
            val session = time.director
            time.begin(Pace.INSTANT)
            val frame = session.state.value
            assertNotNull(Bench.revealed(session, frame))
            time.perform(Intent.Play(Input.Choose(0, 0)))
            assertNull(Bench.revealed(session, frame))
            session.intent(Intent.Pause)
            time.advanceUntilIdle()
            assertNull(Bench.revealed(session, session.state.value))
        }
    }

    @Test
    fun wordsThatWereReadInTheChatAreKnownUntilTheEpisodeBeginsAgain() {
        story.sessionClock().use { time ->
            val session = time.director
            time.begin(Pace.INSTANT)
            val frame = session.state.value
            val note = frame.view.items(chat).first { (it as? Item.Bubble)?.body is Body.Media } as Item.Bubble
            assertFalse(Bench.readsNotes(session, frame), "A note that lies in the chat has not been read")
            assertFalse(session.transcriptShown(frame, note, "It"))
            assertFalse(Bench.readsNotes(session, frame), "Nor has one that is only half unfolded")
            assertTrue(session.transcriptShown(frame, note, "It rang"))
            assertTrue(Bench.readsNotes(session, frame))
            time.perform(Intent.Play(Input.Choose(0, 0)))
            assertTrue(Bench.readsNotes(session, session.state.value))
            time.perform(Intent.StartEpisode(story.second.header.episode))
            time.begin(Pace.INSTANT)
            assertTrue(session.now().first.isNotEmpty())
            assertFalse(Bench.readsNotes(session, session.state.value))
        }
    }

    @Test
    fun anEpisodeWithoutSoundIsAnEmptyTable() {
        val plain =
            BenchStory.story(
                listOf(voice("one"), Op.Ask(0)),
                story.second.interactions,
                SoundTable(emptyList(), emptyList()),
            )
        plain.sessionClock().use { time ->
            time.begin(Pace.INSTANT)
            assertEquals(SoundTable(emptyList(), emptyList()), Bench.revealed(time.director, time.director.state.value))
        }
    }
}
