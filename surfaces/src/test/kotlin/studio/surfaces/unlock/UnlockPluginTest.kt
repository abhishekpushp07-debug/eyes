package studio.surfaces.unlock

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.phone.examination
import studio.engine.query.localToolOptions
import studio.engine.query.lockView
import studio.engine.query.recordedToolMisses
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.SeasonId
import studio.script.model.Words
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Exam
import studio.script.model.story.ExamTable
import studio.script.model.story.LockDef
import studio.script.model.story.LockPad
import studio.script.model.story.LockTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.StoryLine
import studio.script.model.words.P58Words
import studio.surfaces.ToolSession
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.missesHere
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The mounted lock with a real session behind it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber")
internal class UnlockPluginTest {
    private val frames = ViewFrames()
    private val words = Words.of("en")
    private val spare = PhoneId("spare")
    private val inHand = PhoneTurns(spare, ContactId("me"))
    private val pad = LockPad(LockPad.Kind.DIGITS, 4, emptyList())

    /** False: he has put the pad away. */
    private var open by mutableStateOf(true)

    private fun pack(
        base: EpisodePack,
        seized: Boolean,
    ): EpisodePack {
        fun question(vararg codes: Pair<String, ChoiceResult>) =
            InteractionDef(
                Presentation.TOOL,
                "unlock",
                Resolution.RETRY,
                "What opens it?",
                null,
                codes.map { (code, result) -> OptionDef(code, result = result, targets = listOf(Target.Text(code))) },
            )
        val first = question("1407" to ChoiceResult.RIGHT, "1111" to ChoiceResult.WRONG)
        val second = question("2222" to ChoiceResult.RIGHT, "3333" to ChoiceResult.WRONG)
        val enter = base.ops.first { it is Op.Enter }
        val line = { pc: Int -> StoryLine(SeasonId(base.header.season.value), base.header.episode, pc) }
        val locks =
            LockTable(
                listOf(
                    LockDef("one", pad, 4, if (seized) LockDef.Door.Phone(spare) else LockDef.Door.Album("a"), line(1)),
                    LockDef("two", pad, 4, LockDef.Door.Album("b"), line(2)),
                ),
            )
        assertEquals(emptyList(), locks.faults())
        return EpisodePack(
            base.header,
            listOf(enter, Op.Ask(0), Op.Ask(1), Op.Lock("End", true)),
            listOf(first, second),
        ).withTables(
            if (seized) mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(inHand)) else emptyMap(),
            mapOf(
                LockTable.TABLE.name to LockTable.TABLE.encode(locks),
                ExamTable.TABLE.name to ExamTable.TABLE.encode(ExamTable(listOf(Exam(spare, 16)))),
            ),
        )
    }

    private fun play(
        seized: Boolean = false,
        run: Glass.() -> Unit,
    ) = ToolSession { pack(it, seized) }.use { tool ->
        val sent = mutableListOf<Target>()
        val told = mutableListOf<SessionState>()
        val host =
            object : SurfaceHost<Target> {
                override fun submit(target: Target) {
                    sent += target
                }

                override fun choose(optionIndex: Int) = Unit

                override fun dismiss() = Unit
            }
        frames.mount { view ->
            view.setContent {
                StudioTheme(reduceMotion = true) {
                    CompositionLocalProvider(
                        LocalStudioLexicon provides words,
                        LocalAnswerMiss provides { told += it },
                    ) {
                        val frame by tool.session.state.collectAsState()
                        missesHere(tool.session) {
                            frame.interaction?.takeIf { open }?.let {
                                unlockSurface(tool.session).Surface(SurfaceRequest("unlock", it), host)
                            }
                        }
                    }
                }
            }
            frames.advance(64)
            Glass(view, tool, sent, told).run()
        }
    }

    private inner class Glass(
        private val view: ComposeView,
        val tool: ToolSession,
        val sent: List<Target>,
        val told: List<SessionState>,
    ) {
        private fun nodes() =
            (view.getChildAt(0) as RootForTest)
                .also { it.measureAndLayoutForTest() }
                .semanticsOwner
                .getAllSemanticsNodes(mergingEnabled = true)

        fun entered(): String? =
            nodes().firstNotNullOfOrNull { node ->
                node.config
                    .getOrNull(SemanticsProperties.ContentDescription)
                    ?.firstOrNull {
                        it.contains("4") && it.any(Char::isDigit) &&
                            node.config.getOrNull(SemanticsActions.OnClick) == null
                    }
            }

        private fun written() =
            nodes().flatMap { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .map { it.text }
            }

        fun says(text: String) = text in written()

        fun prices() = written().filter { "wrong code" in it }

        fun tap(name: String) {
            val node =
                nodes().first { node ->
                    val written = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                    val said = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                    SemanticsActions.OnClick in node.config && name in said + written.map { it.text }
                }
            check(checkNotNull(node.config[SemanticsActions.OnClick].action)())
            frames.advance(32)
        }

        fun type(code: String) = code.forEach { tap(it.toString()) }

        fun tryIt() = tap(words.text(P58Words.PAD_TRY))
    }

    @Test
    fun `what is typed stays when the session publishes while a frame is drawn`() =
        play {
            type("14")
            val before = entered()
            tool.session.intent(Intent.SetPace(Pace.NORMAL))
            tool.time.advanceUntilIdle()
            org.robolectric.shadows.ShadowLooper
                .runUiThreadTasks()
            tool.session.intent(Intent.SetPace(Pace.INSTANT))
            tool.time.advanceUntilIdle()
            frames.advance(16)
            frames.advance(64)
            assertEquals(before, entered())
        }

    @Test
    fun `a code that the story answers leaves the glass`() =
        play {
            type("1111")
            tryIt()
            assertEquals(listOf<Target>(Target.Text("1111")), sent)
            tool.play(Input.Submit(0, Target.Text("1111")))
            frames.advance(64)
            assertEquals("0 of 4", entered(), "The story has answered, and the next code needs the room")
            type("1407")
            tryIt()
            assertEquals(listOf<Target>(Target.Text("1111"), Target.Text("1407")), sent)
        }

    @Test
    fun `every wrong code on a seized phone takes its minutes, and after three the reasons are offered`() =
        play(seized = true) {
            fun reasons() = tool.session.localToolOptions(tool.state, tool.state.recordedToolMisses()[0] ?: 0, 0L)
            for ((before, code) in listOf("0000", "0001", "0002").withIndex()) {
                assertEquals(emptyList(), reasons().map { it.label }, "after $before")
                type(code)
                tryIt()
                tool.time.advanceUntilIdle()
                frames.advance(64)
                val visit = assertNotNull(tool.session.examination(tool.state, tool.title))
                assertEquals(before + 1, tool.session.lockView(tool.state)?.misses)
                assertEquals(16 - 4 * (before + 1), visit.left, "Four minutes for a try")
                assertEquals(before + 1, told.size, "The shell says the line of the writer for it")
                assertTrue(says("Wrong code"), "The writer has no line for it, and nobody has searched for anything")
            }
            assertEquals(setOf("1407", "1111"), reasons().map { it.label }.toSet())
            assertEquals(emptyList(), sent, "None of them was a code that the story knows")
        }

    /** The price stands there before he pays it, and only where somebody counts the minutes. */
    @Test
    fun `the pad says what a wrong code costs, and on his own phone nothing of a price`() {
        play(seized = true) { assertEquals(listOf("A wrong code takes 4 min"), prices()) }
        play { assertEquals(emptyList(), prices()) }
    }

    /** He puts the pad away, looks around and comes back. What he knew to be wrong he does not pay for again. */
    @Test
    fun `a code that was wrong before is still known when the pad comes back`() =
        play(seized = true) {
            fun trying(code: String): Int? {
                type(code)
                tryIt()
                tool.time.advanceUntilIdle()
                frames.advance(64)
                return tool.session.examination(tool.state, tool.title)?.left
            }
            assertEquals(12, trying("0000"))
            open = false
            frames.advance(64)
            open = true
            frames.advance(64)
            assertEquals("0 of 4", entered())
            assertEquals(12, trying("0000"))
            assertTrue(says(words.text(P58Words.PAD_KNOWN)))
            assertEquals(1, told.size, "It was no second mistake")
            assertEquals(8, trying("0001"))
        }

    @Test
    fun `the next lock begins empty and hears nothing of the last`() =
        play {
            type("0000")
            tryIt()
            type("14")
            tool.play(Input.Submit(0, Target.Text("1407")))
            frames.advance(64)
            assertEquals(1, tool.state.interaction?.index)
            assertEquals("0 of 4", entered())
            type("0000")
            tryIt()
            assertFalse(says(words.text(P58Words.PAD_KNOWN)), "Known from the first lock, and new to this one")
        }
}
