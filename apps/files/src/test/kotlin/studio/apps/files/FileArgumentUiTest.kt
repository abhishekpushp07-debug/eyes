package studio.apps.files

import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.archive.ArchiveActions
import studio.apps.files.archive.ArchiveThread
import studio.apps.files.archive.archiveScreen
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.DocumentActions
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.documentScreen
import studio.apps.files.list.FileCatalog
import studio.apps.files.list.FileQueries
import studio.apps.files.list.fileListing
import studio.apps.files.log.LogAnswers
import studio.apps.files.log.LogEntry
import studio.apps.files.log.logScreen
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FileArgumentUiTest {
    private val frames = ViewFrames()

    private val date = StoryDate(YEAR, ONE, ONE)
    private val hour = StoryClock(START)
    private val entries = persistentListOf(LogEntry(hour, "Opened"), LogEntry(StoryClock(START.inc()), "Closed"))
    private val id = AssetId("desk")
    private val thread = ThreadId("archived")
    private val unexpectedAnswer = "Unexpected evidence submission"
    private val chosen = mutableListOf<Target>()
    private val messages = mutableListOf<Pair<ThreadId, Int>>()
    private var use = ""
    private var direct = ""
    private val links =
        object : ArgumentOffers {
            override fun offer(target: Target): () -> Boolean = { chosen.add(target) }

            override fun message(
                thread: ThreadId,
                seq: Int,
            ): () -> Boolean = { messages.add(thread to seq) }
        }

    @Test
    fun fileAndPhotographOnlyAttachWhenTheSeparateButtonIsPressed() {
        val photo = FileDef(id, FileDetails("work", "Desk", date), FileContent.Image(id), FileVisibility.Always)
        val catalog = FileCatalog(FileDirectory(listOf(FileFolder("work", "Work")), listOf(photo)))
        val queries = FileQueries(EmptyCoroutineContext) { emptyList() }
        attach { fileListing(catalog, queries, { error("Opened instead of attached") }) }
        assertEquals(listOf<Target>(Target.File(id)), chosen)
    }

    @Test
    fun documentAndRegisterPreserveOneBasedRowsWithoutSubmitting() {
        val page = TypedPage(DocTemplates.resolve("typewriter"), listOf("Dispatch"))
        val actions = DocumentActions(null, { error("Submitted a line") })
        attach { documentScreen(id, persistentListOf(page), actions, initialSelection = ONE) }
        assertEquals(listOf<Target>(Target.Line(id, ONE)), chosen)
        attach("Opened") { register() }
        assertEquals(listOf<Target>(Target.Line(id, ONE), LogRowTarget(id, ONE)), chosen)
    }

    @Test
    fun resumedRegisterOnlyAcceptsAFreshBoardActionOnce() {
        frames.mount { view ->
            view.setBoard { register() }
            assertTrue(view.action("Opened")())
            view.verifyActionAfterPause(writes = chosen) { view.action(use) }
            assertEquals(listOf<Target>(LogRowTarget(id, ONE)), chosen)
        }
    }

    @Test
    fun resumedRegisterRequiresFreshRowAndGapSelections() {
        frames.mount { view ->
            view.setBoard { register(entries) }
            val retained = view.node("Opened")
            val row = checkNotNull(retained.config[SemanticsActions.OnClick].action)
            val gap = retained.config[SemanticsActions.CustomActions].single().action
            val lifecycle = (view.context as ComponentActivity).lifecycle as LifecycleRegistry
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            val paused = row() to gap()
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            val resumed = row() to gap()
            val fresh = view.node("Opened")
            val settled = row() to gap()
            val rejected = false to false
            assertEquals(listOf(rejected, rejected, rejected), listOf(paused, resumed, settled))
            assertFalse(view.node("Opened").config[SemanticsProperties.Selected])
            assertFalse(view.node("Closed").config[SemanticsProperties.Selected])
            assertTrue(fresh.config[SemanticsActions.OnClick].action?.invoke() == true)
            assertTrue(view.node("Opened").config[SemanticsProperties.Selected])
            assertFalse(view.node("Closed").config[SemanticsProperties.Selected])
            val current = view.node("Opened")
            assertTrue(current.config[SemanticsActions.CustomActions].single().action())
            assertTrue(view.node("Opened").config[SemanticsProperties.Selected])
            assertTrue(view.node("Closed").config[SemanticsProperties.Selected])
            assertTrue(chosen.isEmpty())
        }
    }

    @Test
    fun changingRegisterRowsRetiresThePreviousBoardActionBeforeTheNextFrame() {
        frames.mount { view ->
            view.setBoard { register(entries) }
            assertTrue(view.action("Opened")())
            val retained = view.action(use)
            val next = view.action("Closed")
            // The first tap selects the gap between adjacent rows. The second selects row two alone.
            assertTrue(next())
            assertTrue(next())
            assertFalse(retained())
            val fresh = view.action(use)
            assertFalse(retained())
            assertTrue(chosen.isEmpty())
            assertTrue(fresh())
            assertFalse(fresh())
            assertEquals(listOf<Target>(LogRowTarget(id, SECOND_ROW)), chosen)
        }
    }

    @Test
    fun archivePassesTheOriginalThreadAndNegativeSequence() {
        attach { archive { error("Saved a pin") } }
        assertEquals(listOf(thread to SEED.toInt()), messages)
        assertTrue(chosen.isEmpty())
    }

    @Test
    fun archiveRejectsARetainedMessageAfterPauseAndRemoval() {
        val first = SeedEntry(SEED, thread, StoryInstant(date, hour), ContactId("agent"), "Arrival")
        val last = SeedEntry(SEED.inc(), thread, StoryInstant(date, hour), ContactId("agent"), "Left")
        val days = mutableStateOf(ArchiveThread(listOf(first, last)) { it.at.date }.days.toPersistentList())
        val actions = ArchiveActions({ error("Saved a pin") }, { error(unexpectedAnswer) })
        frames.mount { view ->
            view.setBoard { archiveScreen("Archive", days.value, ContactId("self"), actions) }
            val old = view.action("Arrival")
            val lifecycle = (view.context as ComponentActivity).lifecycle as LifecycleRegistry
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            assertFalse(old())
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            assertFalse(old())
            val fresh = view.action("Arrival")
            assertFalse(old())
            assertTrue(fresh())
            assertTrue(view.action(use)())
            assertEquals(listOf(thread to SEED.toInt()), messages)
            val removed = view.action("Arrival")
            days.value = ArchiveThread(listOf(last)) { it.at.date }.days.toPersistentList()
            assertTrue(view.action("Left")())
            assertFalse(removed())
            assertTrue(view.action(use)())
            assertEquals(listOf(thread to SEED.toInt(), thread to SEED.inc().toInt()), messages)
        }
    }

    @Test
    fun resumedArchiveOnlyAcceptsAFreshSaveOnce() {
        val saved = mutableListOf<Long>()
        var save = ""
        frames.mount { view ->
            view.setBoard {
                save = Studio.lexicon.text(LexKeys.EVIDENCE_SAVE)
                archive(saved::add)
            }
            view.verifyActionAfterPause(writes = saved) { view.action(save) }
            assertEquals(listOf(SEED), saved)
            assertTrue(messages.isEmpty())
        }
    }

    @Composable
    private fun archive(save: (Long) -> Unit) {
        val row = SeedEntry(SEED, thread, StoryInstant(date, hour), ContactId("agent"), "Arrival")
        val days = ArchiveThread(listOf(row)) { it.at.date }.days.toPersistentList()
        val actions = ArchiveActions(save, { error(unexpectedAnswer) })
        archiveScreen("Archive", days, ContactId("self"), actions, SEED)
    }

    @Composable
    private fun register(rows: ImmutableList<LogEntry> = persistentListOf(LogEntry(hour, "Opened"))) {
        val answers = LogAnswers(row = { error(unexpectedAnswer) })
        logScreen(id, rows, persistentListOf("Time", "Event"), answers = answers)
    }

    private fun attach(
        select: String? = null,
        content: @Composable () -> Unit,
    ) {
        val before = chosen.size + messages.size
        frames.mount { view ->
            view.setBoard(content)
            if (select != null) assertTrue(view.action(select)())
            assertEquals(before, chosen.size + messages.size)
            assertTrue(view.action(use)())
            assertEquals(before.inc(), chosen.size + messages.size)
        }
    }

    private fun ComposeView.setBoard(content: @Composable () -> Unit) {
        setContent {
            StudioTheme(dark = false) {
                direct = Studio.lexicon.text(LexKeys.EVIDENCE_USE)
                use = Studio.lexicon.text(LexKeys.ARGUMENT_USE)
                CompositionLocalProvider(LocalArgumentLinks provides links, content = content)
            }
        }
    }

    private fun ComposeView.action(label: String): () -> Boolean =
        checkNotNull(node(label).config[SemanticsActions.OnClick].action)

    private fun ComposeView.node(label: String): SemanticsNode {
        repeat(FRAMES) {
            frames.advance(FRAME_MS)
            measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            layout(ZERO, ZERO, WIDTH, HEIGHT)
            (getChildAt(ZERO) as RootForTest).measureAndLayoutForTest()
        }
        val nodes = (getChildAt(ZERO) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
        val labels =
            nodes.associateWith {
                it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { span ->
                    span.text
                }
            }
        assertTrue(labels.values.none { direct in it })
        return labels.keys.single { label in labels.getValue(it) }
    }

    private companion object {
        const val YEAR = 2024
        const val START = 391
        const val SEED = -16L
        const val ZERO = 0
        const val ONE = 1
        const val SECOND_ROW = 2
        const val WIDTH = 360
        const val HEIGHT = 640
        const val FRAMES = 4
        const val FRAME_MS = 16L
    }
}
