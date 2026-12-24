package studio.apps.files

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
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
import java.time.Duration
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FileArgumentUiTest {
    private val date = StoryDate(YEAR, ONE, ONE)
    private val hour = StoryClock(START)
    private val id = AssetId("desk")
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
        attach("Opened") {
            val rows = persistentListOf(LogEntry(hour, "Opened"))
            val answers = LogAnswers(row = { error("Submitted a register entry") })
            logScreen(id, rows, persistentListOf("Time", "Event"), answers = answers)
        }
        assertEquals(listOf<Target>(Target.Line(id, ONE), LogRowTarget(id, ONE)), chosen)
    }

    @Test
    fun archivePassesTheOriginalThreadAndNegativeSequence() {
        val thread = ThreadId("archived")
        val row = SeedEntry(SEED, thread, StoryInstant(date, hour), ContactId("agent"), "Arrival")
        val days = ArchiveThread(listOf(row)) { it.at.date }.days.toPersistentList()
        val actions = ArchiveActions({ error("Saved a pin") }, { error("Submitted a seed") })
        attach { archiveScreen("Archive", days, ContactId("self"), actions, SEED) }
        assertEquals(listOf(thread to SEED.toInt()), messages)
        assertTrue(chosen.isEmpty())
    }

    private fun attach(
        select: String? = null,
        content: @Composable () -> Unit,
    ) {
        val before = chosen.size + messages.size
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                StudioTheme(dark = false) {
                    direct = Studio.lexicon.text(LexKeys.EVIDENCE_USE)
                    use = Studio.lexicon.text(LexKeys.ARGUMENT_USE)
                    CompositionLocalProvider(LocalArgumentLinks provides links, content = content)
                }
            }
            if (select != null) view.clickLabel(select)
            assertEquals(before, chosen.size + messages.size)
            view.clickLabel(use)
            assertEquals(before.inc(), chosen.size + messages.size)
        }
    }

    private fun ComposeView.clickLabel(label: String) {
        repeat(FRAMES) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS))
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
        val button = labels.keys.single { label in labels.getValue(it) }
        assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
    }

    private companion object {
        const val YEAR = 2024
        const val START = 391
        const val SEED = -16L
        const val ZERO = 0
        const val ONE = 1
        const val WIDTH = 360
        const val HEIGHT = 640
        const val FRAMES = 4
        const val FRAME_MS = 16L
    }
}
