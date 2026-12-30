package studio.surfaces.grounds

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Cases
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.Words
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.words.P72Words
import studio.surfaces.SpokenScreen
import studio.surfaces.SpokenTarget
import studio.surfaces.ToolSession
import studio.surfaces.ToolStorage
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.TitlePictures
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CasePluginTest {
    @Test
    fun theClosingSaysThatItIsSaidAndNeverThatItIsRight() {
        val seen = listOf(RIGHT, WRONG).map(::closing)
        assertEquals(seen.first(), seen.last())
        assertEquals(listOf(NOTHING, CLIP), seen.first().map { it.first.count(String::isNotEmpty) }.distinct())
    }

    /** What he hears, feels and reads from the moment he says it until the story goes on. */
    private fun closing(paper: Int): List<Pair<List<String>, List<String>>> {
        val frames = mutableListOf<Pair<List<String>, List<String>>>()
        table {
            lay(paper)
            val before = phone.state.committedInputs
            screen.pick(sentence)
            felt.clear()
            repeat(FRAMES) {
                screen.advance(FRAME)
                val words = screen.nodes().map { (it.label + it.description).replace(name(paper), "") }
                frames.add(felt.toList() to words)
            }
            phone.time.advanceUntilIdle()
            assertEquals(before.inc(), phone.state.committedInputs)
        }
        return frames
    }

    @Test
    fun aRefusalClearsNothingAndTheTableCanBeSaidAgain() =
        table {
            lay(STRANGE)
            lay(RIGHT)
            screen.pick(sentence)
            felt.clear()
            pass(THINKS)
            assertNotNull(phone.state.interaction)
            assertTrue(felt.isEmpty())
            val now = screen.nodes()
            val spoken = now.single { SemanticsProperties.LiveRegion in it.config }.description
            assertTrue(spoken.endsWith("$LINE. ${name(STRANGE)}"), spoken)
            assertTrue(now.any { name(RIGHT) in it.label } && now.none { it.label == sentence })
            assertTrue(spoken in screen.readAloud() && screen.unheard().isEmpty(), "${screen.unheard()}")
            take(STRANGE)
            screen.pick(sentence)
            pass(THINKS + THINKS)
            assertNull(phone.state.interaction)
        }

    @Test
    fun afterTheThirdRefusalTheWritersWaysStandThereAndLayTheirPapers() =
        table {
            for (paper in listOf(STRANGE, RIGHT, WRONG)) {
                assertTrue(ways().isEmpty())
                lay(paper)
                screen.pick(sentence)
                pass(THINKS)
                if (paper == RIGHT) take(RIGHT)
            }
            assertEquals(listOf("Way 0", "Way 1"), ways())
            assertTrue(screen.nodes().any { name(STRANGE) in it.label }, "his table still lies there")
            screen.pick("Way 0")
            screen.advance(FRAME)
            val shown = screen.nodes().map { it.label + it.description }
            assertTrue(shown.any { name(RIGHT) in it } && shown.none { name(STRANGE) in it }, "$shown")
            assertNotNull(phone.state.interaction, "He sees the papers of that way before the story goes on")
            pass(THINKS + THINKS)
            assertNull(phone.state.interaction)
        }

    private fun Room.ways() = screen.nodes().map { it.label }.filter { it.startsWith("Way") }

    @Test
    fun twoQuickTapsSayItOnceAndOnlyAfterHeThought() =
        table {
            lay(RIGHT)
            val button = screen.nodes().first { it.clickable && it.label == sentence }
            val before = phone.state.committedInputs
            repeat(TAPS) { button.activate() }
            pass(FRAME)
            felt.clear()
            pass(STILL_THINKS)
            assertEquals(before, phone.state.committedInputs)
            assertTrue(felt.isEmpty(), "nothing closes while he thinks: $felt")
            pass(THINKS + THINKS)
            assertEquals(before.inc(), phone.state.committedInputs)
        }

    @Test
    fun everyPaperSaysTheNumberThatItHasInTheCaseFile() =
        table {
            screen.pick(lexicon.text(P72Words.LAY))
            pass(FRAME)
            val held = screen.nodes().map { it.label + it.description }
            for (paper in RIGHT until PAPERS) assertTrue(held.any { number(paper) in it && name(paper) in it }, "$held")
            assertEquals(emptyList(), screen.unheard())
            assertTrue(screen.nodes().any { it.config.getOrNull(SemanticsProperties.PaneTitle) == HIS }, "a new page")
            screen.nodes().first { it.clickable && name(STRANGE) in it.label }.activate()
            pass(FRAME)
            val laid = screen.nodes().map { it.label + it.description }
            assertTrue(laid.any { number(STRANGE) in it }, "$laid")
        }

    @Test
    fun aTapOpensAPaperWhereItLiesAndAnotherFoldsIt() =
        table {
            lay(RIGHT)
            val words = phone.pack.pins[RIGHT].description
            assertTrue(words.isNotBlank())
            for (opened in listOf(true, false)) {
                screen.nodes().first { it.clickable && name(RIGHT) in it.label }.activate()
                assertEquals(opened, screen.nodes().any { words in it.label })
            }
            assertEquals(listOf(RIGHT), onTheTable())
        }

    @Test
    fun theRowsOfThePhoneBringAPaperOnlyWhileHeLooksForOne() =
        table {
            val paper = Target.Pin(phone.pack.pins[RIGHT].id)
            lay(STRANGE)
            assertNull(rows.offer(paper))
            screen.pick(lexicon.text(P72Words.LAY))
            screen.pick(lexicon.text(P72Words.FETCH))
            screen.nodes()
            val bring = assertNotNull(rows.offer(paper))
            assertTrue(bring())
            assertEquals(listOf(STRANGE, RIGHT), onTheTable())
            assertFalse(bring(), "one way brings one paper")
        }

    @Test
    fun backLeadsFromHisPapersToTheTable() =
        table {
            lay(RIGHT)
            screen.pick(lexicon.text(P72Words.LAY))
            assertTrue(onTheTable().isEmpty())
            screen.back()
            assertEquals(listOf(RIGHT), onTheTable())
        }

    @Test
    fun backLeadsFromTheOtherSentencesToTheOneHeChose() {
        val said = CaseSample.sentences.first()
        val sight = CaseSample.table(CaseSample.THREE, CaseSample.sentences, said.id)
        val paper = CaseSample.papers.first().name
        spokenScreen({ CaseSample.Words("en") { CaseTable(sight, CaseHands(), CaseSample.pictures) } }) {
            pick(lexicon.text(P72Words.QUOTE, "text" to said.words))
            assertTrue(nodes().none { paper in it.label })
            assertEquals(emptyList(), unheard())
            back()
            assertTrue(nodes().any { paper in it.label })
        }
    }

    @Test
    fun whileTheListenerThinksNoOtherPageHidesWhatHeSays() =
        table {
            lay(STRANGE)
            screen.pick(sentence)
            screen.pick(lexicon.text(P72Words.LAY))
            assertEquals(listOf(STRANGE), onTheTable())
            pass(THINKS)
            assertTrue(screen.readAloud().any { LINE in it })
        }

    /** Swiped away and opened days later: nothing is left but what the story remembers. */
    @Test
    fun whatWasRefusedLiesThereAgainWhenNothingElseWasKept() =
        table {
            lay(STRANGE)
            lay(RIGHT)
            screen.pick(sentence)
            pass(THINKS)
            open.value = false
            screen.nodes()
            again()
            open.value = true
            assertEquals(listOf(RIGHT, STRANGE), onTheTable().sorted())
            assertTrue(screen.nodes().any { it.clickable && it.label == sentence }, "he may speak again")
        }

    private fun number(paper: Int) = lexicon.text(P72Words.NUMBER, "number" to paper.inc().toString())

    /** He says it, the papers close, and in that moment the story publishes or his phone is put away. */
    @Test
    fun whatHeSaidCountsWhateverTheStoryPublishesMeanwhile() {
        for (say in listOf<Room.() -> Unit>({ screen.pick(sentence) }, { screen.pick("Way 0") })) {
            for (meanwhile in listOf<Room.() -> Unit>({ saveALine() }, { sleep() })) {
                for (moment in listOf(FRAME, CLOSES)) {
                    table {
                        refusedOften()
                        lay(RIGHT)
                        say()
                        screen.advance(moment)
                        meanwhile()
                        pass(THINKS + THINKS + THINKS + THINKS)
                        phone.session.intent(Intent.Resume)
                        phone.time.advanceUntilIdle()
                        pass(THINKS + THINKS)
                        assertNull(phone.state.interaction, "after $moment ms his sentence was gone")
                        assertEquals(emptyList(), phone.state.viewState.player.laid, "it is answered")
                    }
                }
            }
        }
    }

    private fun Room.refusedOften() {
        for (paper in listOf(STRANGE, RIGHT, WRONG)) {
            lay(paper)
            screen.pick(sentence)
            pass(THINKS)
            if (paper != STRANGE) take(paper)
        }
        take(STRANGE)
    }

    /** The settings take the phone away, and nobody saves its screens. A new plugin comes with the new phone. */
    @Test
    fun theSettingsTakeThePhoneAwayAndLeaveHisTable() =
        table {
            for (kept in listOf(listOf(STRANGE, RIGHT), listOf(RIGHT), emptyList())) {
                if (kept.size == 2) kept.forEach(::lay) else take(if (kept.isEmpty()) RIGHT else STRANGE)
                leaves()
                open.value = true
                assertEquals(kept, onTheTable())
            }
        }

    /** From the library, or after a swipe out of the recent apps, a new session is read from the disk. */
    @Test
    fun theSaveBringsHisTableBackAndForgetsItWithTheAnswer() {
        val disk = ToolStorage()
        val order = listOf(STRANGE, RIGHT)
        table(disk = disk) { order.forEach(::lay) }
        table(disk = disk) {
            assertEquals(order, onTheTable())
            take(STRANGE)
            screen.pick(sentence)
            pass(THINKS + THINKS)
            assertNull(phone.state.interaction)
            assertEquals(emptyList(), phone.state.viewState.player.laid)
        }
    }

    @Test
    fun whoLeavesTheTableFindsItAsItWas() =
        table {
            lay(RIGHT)
            open.value = false
            assertFalse(screen.nodes().any { it.clickable })
            open.value = true
            assertTrue(screen.nodes().any { name(RIGHT) in it.label })
        }

    @Test
    fun whoFetchedAPaperStandsInTheConversationAgainAndWhoNeverLeftIsNotMoved() {
        for (left in listOf(true, false)) {
            table {
                lay(STRANGE)
                screen.pick(lexicon.text(P72Words.LAY))
                if (left) screen.pick(lexicon.text(P72Words.FETCH)) else screen.pick(name(RIGHT))
                if (left) lay(RIGHT)
                take(STRANGE)
                screen.pick(sentence)
                pass(THINKS + THINKS)
                assertNull(phone.state.interaction)
                assertEquals(if (left) listOf(said()) else emptyList(), walked)
            }
        }
    }

    /** The last thing that he was told in the conversation behind the table. */
    private fun Room.said(): Pair<ThreadId, Int> {
        val room = phone.pack.ops.firstNotNullOf { (it as? Op.Enter)?.context as? OpContext.InThread }
        val last =
            phone.state.view
                .items(room)
                .last { it is Item.Bubble }
        return room.id to last.seq
    }

    @Test
    fun whatHeLaidLiesThereInItsOrderWhenThePhoneWasClosed() {
        val order = listOf(STRANGE, RIGHT)
        var kept: Map<String, List<Any?>> = emptyMap()
        table {
            order.forEach(::lay)
            assertEquals(order, onTheTable())
            kept = saved.performSave()
        }
        table { assertEquals(emptyList(), onTheTable()) }
        table(kept) { assertEquals(order, onTheTable()) }
    }

    private fun table(
        kept: Map<String, List<Any?>> = emptyMap(),
        disk: ToolStorage = ToolStorage(),
        play: Room.() -> Unit,
    ) = ToolSession(::caseFixture, disk).use { phone ->
        val felt = mutableListOf<String>()
        val walked = mutableListOf<Pair<ThreadId, Int>>()
        val saved = SaveableStateRegistry(kept) { true }
        val open = mutableStateOf(true)
        val table = TablePhone(TitlePictures(phone.title, null), felt::add) { room, row -> walked.add(room to row) }
        val host = SpokenTarget()
        val fresh = { CasePlugin(phone.session, phone.pack, table, host) }
        val plugins = mutableStateOf(fresh())
        val rows = Rows()
        var asked = assertNotNull(phone.state.interaction)
        val content: @Composable () -> Unit = {
            phone.session.state
                .collectAsState()
                .value.interaction
                ?.let { asked = it }
            val request = SurfaceRequest(plugins.value.kind, asked)
            CompositionLocalProvider(
                LocalStudioLexicon provides lexicon,
                LocalSaveableStateRegistry provides saved,
                LocalArgumentLinks provides rows,
                LocalHapticPlayer provides { felt.add(it.toString()) },
            ) { if (open.value) plugins.value.Surface(request, host) }
        }
        spokenScreen(content) {
            Room(phone, this, felt, walked, open to saved, rows) { plugins.value = fresh() }.play()
        }
    }

    /** Stands for every message, row and file of the phone. */
    private class Rows : ArgumentOffers {
        private var bring: ((Target) -> Boolean)? = null

        override fun offer(target: Target) = bring?.let { lay -> { lay(target) } }

        override fun find(
            frame: SessionState,
            attach: (Target) -> Boolean,
        ): AutoCloseable {
            bring = attach
            return AutoCloseable { if (bring === attach) bring = null }
        }
    }

    private class Room(
        val phone: ToolSession,
        val screen: SpokenScreen,
        val felt: MutableList<String>,
        val walked: List<Pair<ThreadId, Int>>,
        app: Pair<MutableState<Boolean>, SaveableStateRegistry>,
        val rows: Rows,
        val again: () -> Unit,
    ) {
        val open = app.first
        val saved = app.second
        val sentence = lexicon.text(P72Words.SAY, "name" to assertNotNull(Cases.board(phone.state)).listener)

        fun name(paper: Int): String = phone.pack.pins[paper].title

        fun lay(paper: Int) {
            screen.pick(lexicon.text(P72Words.LAY))
            screen.nodes().first { it.clickable && name(paper) in it.label }.activate()
        }

        fun take(paper: Int) {
            screen.nodes().first { it.description == away(paper) }.activate()
        }

        /** The phone he took it from is gone, and nobody has asked its screens for anything. */
        fun leaves() {
            phone.time.advanceUntilIdle()
            open.value = false
            screen.nodes()
            again()
        }

        /** Another list of his pins is another picture of the story. */
        fun saveALine() {
            val room = phone.pack.ops.firstNotNullOf { (it as? Op.Enter)?.context as? OpContext.InThread }
            val before = phone.state.view
            val line = before.items(room).last { it is Item.Bubble }
            phone.session.intent(Intent.Play(Input.SavePin(room.id, line.seq)))
            phone.time.advanceUntilIdle()
            assertNotSame(before, phone.state.view)
        }

        fun sleep() {
            phone.session.intent(Intent.Pause)
            phone.time.advanceUntilIdle()
        }

        private fun away(paper: Int) = lexicon.text(P72Words.TAKE, "paper" to name(paper))

        /** The papers in the order in which they lie. */
        fun onTheTable(): List<Int> {
            val known = (RIGHT until PAPERS).associateBy(::away)
            return screen.nodes().mapNotNull { known[it.description] }
        }

        fun pass(ms: Long) {
            screen.advance(ms)
            phone.time.advanceUntilIdle()
            screen.advance(FRAME)
        }
    }

    private companion object {
        val lexicon = Words.of("en")
        val HIS = lexicon.text(P72Words.PAPERS)
        const val RIGHT = 0
        const val WRONG = 1
        const val STRANGE = 2
        const val PAPERS = CASE_PAPERS
        const val NOTHING = 0
        const val LINE = MISS_LINE
        const val CLIP = 1
        const val TAPS = 2
        const val FRAME = 16L
        const val THINKS = 700L
        const val STILL_THINKS = 540L
        const val FRAMES = 12

        /** He has thought, and the papers are on their way to each other. */
        const val CLOSES = 650L
    }
}
