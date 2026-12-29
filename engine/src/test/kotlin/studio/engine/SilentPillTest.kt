package studio.engine

import kotlinx.coroutines.launch
import studio.engine.director.Cue
import studio.engine.director.DirectorMode
import studio.engine.director.Notice
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.query.threadRows
import studio.engine.save.AtomicStore
import studio.engine.session.HistoryItem
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.script.model.AttentionMode
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The same story is played with and without story facts. The player must not be able to tell the difference. */
internal class SilentPillTest {
    private val fixture = sample()
    private val chats =
        fixture.first.cast.threads
            .filter { it.kind != ThreadKind.ARCHIVE }
            .map { OpContext.InThread(it.id) }
            .take(PAIR)
    private val open = chats.first()
    private val closed = chats.last()
    private val facts =
        StoryEvents.silent.map { Op.Sys(SysEvent(it, mapOf("label" to HIDDEN, "text" to HIDDEN, "who" to HIDDEN))) } +
            listOf(mapOf(), mapOf("id" to HIDDEN), mapOf("text" to " ")).map { Op.Sys(SysEvent(LATER, it)) }

    /** Two chats, a scene without a header and one with it, a same-minute burst and two jumps in time. */
    private val story =
        listOf(
            Op.Enter(open),
            line(open, "First", MORNING),
            line(open, "Second", MORNING + GAP),
            line(open, "Third"),
            Op.Enter(closed),
            line(closed, "Elsewhere", MORNING + GAP + GAP),
            Op.Enter(OpContext.InScene),
            Op.Narrate(listOf("The street is empty.", "A light goes on.")),
            Op.Narrate(listOf("Somebody waits.")),
            Op.Enter(open),
            line(open, "Back", MORNING + GAP + GAP + GAP),
            Op.Scene(PlaceId("room"), listOf("The room.")),
            Op.Enter(open),
            line(open, "Last"),
        )

    @Test
    fun followingPlaysToTheMillisecondAsIfNothingHadHappened() = compare(AttentionMode.FOLLOW)

    @Test
    fun freeAttentionPlaysToTheMillisecondAsIfNothingHadHappened() = compare(AttentionMode.FREE)

    private fun compare(mode: AttentionMode) {
        for (focus in listOf(open, closed, null)) {
            val plain = play(title(mode) to episode(story), focus)
            val told = play(title(mode) to episode(story.flatMap { listOf(it) + facts }), focus)
            assertTrue(plain.cues.isNotEmpty())
            assertEquals(plain.cues, told.cues, "$mode $focus")
            for ((expected, seen) in plain.frames.zip(told.frames)) assertEquals(expected, seen, "$mode $focus")
            assertEquals(plain.frames.size, told.frames.size, "$mode $focus")
        }
    }

    @Test
    fun aLoneFactNeitherWaitsNorOpensAnything() {
        for (mode in AttentionMode.entries) {
            for (place in chats + OpContext.InScene) {
                val fixture = title(mode) to episode(listOf(Op.Enter(place)) + facts)
                fixture.sessionClock().use { time ->
                    time.perform(Intent.Unlock())
                    time.perform(Intent.Focus(open))
                    val states = time.timeline().map { it.state }
                    assertEquals(facts.size, states.last().view.revealed)
                    assertTrue(states.all { it.view.items(place).isEmpty() && it.director.notices.isEmpty() })
                    assertTrue(states.all { it.director.scene == null })
                    assertTrue(states.none { it.director.mode == DirectorMode.WAITING_FOCUS })
                }
            }
        }
    }

    @Test
    fun theStayInASceneIsUnbrokenByFactsButNotByAnotherPlace() {
        val scene = OpContext.InScene
        val ops = listOf(Op.Enter(scene), Op.Narrate(listOf("One."))) + facts + Op.Narrate(listOf("Two.")) + facts
        val stay = world(ops)
        assertEquals(PAIR, RevealedWorld(stay, stay.seq).items(scene).size)
        for (revealed in PAIR..stay.seq) assertTrue(RevealedWorld(stay, revealed).items(scene).unbrokenFrom(FIRST_ROW))
        val left = world(ops + listOf(Op.Enter(open), line(open, "Away")))
        assertFalse(RevealedWorld(left, left.seq).items(scene).unbrokenFrom(FIRST_ROW))
    }

    @Test
    fun aKindOfTheTitleSpeaksInItsOwnWordsAndNeverByItsName() {
        for (field in listOf("label", "text")) {
            val told = Op.Sys(SysEvent(LATER, mapOf(field to "The door opens")))
            val fixture = title(AttentionMode.FREE) to episode(listOf(Op.Enter(closed), told))
            fixture.sessionClock().use { time ->
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(open))
                val row =
                    time.director.state.value.view
                        .items(closed)
                        .single()
                assertEquals(LATER, assertIs<Item.Pill>(row).event.kind)
                val notices = mutableSetOf<String>()
                for (seen in time.timeline()) {
                    seen.state.director.notices
                        .mapTo(notices) { it.preview }
                }
                assertEquals(setOf("The door opens"), notices)
            }
        }
    }

    @Test
    fun aSceneKeepsAnUnknownKindThatBringsAnyWords() {
        for (field in listOf("label", "text", "body", "desc")) {
            val told = Op.Sys(SysEvent(LATER, mapOf(field to "The door opens")))
            val scene = world(listOf(Op.Enter(OpContext.InScene), told))
            val row = assertIs<Item.Pill>(RevealedWorld(scene, scene.seq).items(OpContext.InScene).single())
            assertEquals("The door opens", row.event.fields[field])
        }
    }

    @Test
    fun aFinishedEpisodeRemembersTheConversationWithoutItsFacts() {
        val pack = episode(story.flatMap { listOf(it) + facts })
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title(AttentionMode.FOLLOW) to pack })
            .use { rig ->
                val session = rig.open()
                session.intent(Intent.SetPace(Pace.INSTANT))
                session.intent(Intent.Unlock())
                rig.time.advanceUntilIdle()
                while (session.state.value.director.mode == DirectorMode.WAITING_FOCUS) {
                    val waiting = session.state.value.director
                    val notice = assertNotNull(waiting.notices.lastOrNull())
                    session.intent(Intent.Focus(notice.context))
                    rig.time.advanceUntilIdle()
                }
                assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
                var rows = emptyList<HistoryItem>()
                rig.time.scope.launch { rows = session.history(open.id) }
                rig.time.advanceUntilIdle()
                assertEquals(listOf("First", "Second", "Third", "Back", "Last"), rows.map { it.item.words() })
                rig.close(session)
            }
    }

    /** What a screen, a reader or an ear can get out of one moment. Numbers of rows are not among them. */
    private data class Frame(
        val atMs: Long,
        val rows: List<List<String>>,
        val list: List<List<Any?>>,
        val notices: List<Notice>,
        val stage: List<Any?>,
    )

    private data class Run(
        val frames: List<Frame>,
        val cues: List<Pair<Long, Cue>>,
    )

    private fun play(
        fixture: EngineFixture,
        focus: Ctx?,
    ): Run =
        fixture.sessionClock().use { time ->
            val cues = mutableListOf<Pair<Long, Cue>>()
            time.observe(time.director.cues) { cues.add(time.nowMs to it) }
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(focus))
            time.followNotices()
            assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status)
            // Within one millisecond nothing is drawn, so only its last state counts.
            val moments = time.timeline().associate { it.atMs to it.state }
            Run(moments.map { (at, state) -> state.frame(at, fixture.first) }, cues)
        }

    private fun SessionState.frame(
        atMs: Long,
        title: TitlePack,
    ): Frame {
        val screen = director
        val list = view.threadRows(title, screen, readThrough.mapValues { it.value.toLong() })
        return Frame(
            atMs,
            (chats + OpContext.InScene).map { place -> view.items(place).map { it.words() } },
            list.map { listOf(it.id, it.at, it.activity.time, it.activity.unread, it.activity.preview?.text) },
            screen.notices.map { it.copy(seq = null) },
            listOf(
                status,
                screen.mode,
                screen.focus,
                screen.scene?.place,
                screen.scene?.partialBeats,
                screen.threadBeats,
                screen.typing,
                screen.presence,
                screen.ambient,
                screen.tension,
                screen.nudge,
                view.storyClock,
                view.nextTimed,
            ),
        )
    }

    private fun Item.words(): String =
        when (this) {
            is Item.Bubble -> assertIs<Body.Text>(body).text
            is Item.Narration -> beats.joinToString()
            is Item.SceneHeader -> place.value
            else -> error("Unexpected row $this")
        }

    private fun line(
        chat: OpContext.InThread,
        text: String,
        at: StoryInstant? = null,
    ): Op {
        val members =
            fixture.first.cast.threads
                .first { it.id == chat.id }
                .members
        val me =
            fixture.first.cast.contacts
                .first { it.kind == ContactKind.ME }
                .id
        return Op.Say(members.first { it != me }, Body.Text(text), at)
    }

    private fun title(mode: AttentionMode): TitlePack {
        val manifest =
            fixture.first.manifest.run {
                TitleManifest(id, name, version, engineApi, seasons = seasons, pacing = pacing, attention = mode)
            }
        return fixture.first.copy(manifest = manifest)
    }

    private fun episode(ops: List<Op>) = EpisodePack(fixture.second.header, ops + Op.Lock("End", true))

    private fun world(ops: List<Op>): World {
        val pack = episode(ops)
        return CheckedVm.run(pack, World.start(fixture.first, pack)).world
    }

    private companion object {
        const val HIDDEN = "Hidden"
        const val LATER = "later.kind"
        const val FIRST_ROW = 0
        const val PAIR = 2
        const val GAP = 6L
        const val TEN = 600L
        val MORNING = StoryInstant(TEN)
    }
}
