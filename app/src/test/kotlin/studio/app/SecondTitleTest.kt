package studio.app

import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.kernel.TitleId
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class SecondTitleTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun shippedCatalogAndSaves() {
        val assets = RuntimeEnvironment.getApplication().assets
        val catalogBytes = assets.open("titles/catalog").use { it.readBytes() }
        val catalog = catalogBytes.inputStream().bufferedReader().use { it.readLines() }
        if (BuildConfig.SOLO_TITLE.isNotEmpty()) {
            val selected = TitleId(BuildConfig.SOLO_TITLE)
            assertTrue(catalog == listOf(selected.value), "Unexpected solo catalog")
            val archived = verifySoloEpisodes(javaClass.unitResourceArchive(), selected, assets::open)
            assertTrue(archived.contentEquals(catalogBytes), "Catalog differs from the selected archive")
            if (selected != DEMO) assertTrue(assets.list("titles/${DEMO.value}").isNullOrEmpty())
            val mode = if (selected != DEMO && selected == referenceId()) "soloReference" else "soloOther"
            reportProof(mode)
            return
        }
        assertTrue(catalog.containsAll(listOf(DEMO.value, referenceId().value)))
        SlicePlayer(frames).use { it.playBoth() }
        reportProof("hub")
    }

    private fun reportProof(mode: String) {
        if (!BuildConfig.DEBUG) return
        val revision = System.getProperty("studio.secondTitleRevision") ?: return
        check(revision.matches(Regex("[0-9a-f]{40}"))) { "Invalid test revision" }
        System.out.appendLine("secondTitleProof=$mode revision=$revision")
    }

    private fun SlicePlayer.openDemo() {
        advanceUntil("catalog") { host.startup.value != null }
        val library =
            checkNotNull(
                host.startup.value
                    ?.catalog
                    ?.getOrNull(),
            )
        val first = library.single { it.entry.id == referenceId() }
        val second = library.single { it.entry.id == DEMO }
        look(second.entry.name, LIST_STEP)
        look(first.entry.name, LIST_STEP)
        look(second.entry.name, -LIST_STEP)
        tap("demo", second.entry.name)
        tap("play", "Play")
    }

    /** Every crew's test title stands in this library in the order of the ids, so the two may lie a screen apart. */
    private fun SlicePlayer.look(
        name: String,
        step: Float,
    ) = advanceUntil("title $name") {
        val shown = nodes()
        val here = shown.any { name in it.labels() }
        if (!here && shown.any { SemanticsActions.ScrollBy in it.config }) scroll(step)
        here
    }

    private fun SlicePlayer.playBoth() {
        val reference = host.graph.store(referenceId())
        val slot = host.graph.store(DEMO)
        assertFalse(reference.exists())
        assertFalse(slot.exists())
        openDemo()
        play(FIRST, Input.Send, Input.Send, tool(), proof("P01"), choice(), Input.Send)
        val carried =
            checkNotNull(slot.load().getOrNull())
                .season.results
                .single()
                .flags
        assertTrue(carried.isNotEmpty())
        assertFalse(reference.exists())
        tap("resume", "Continue")
        play(SECOND, Input.Send, tool(), proof("P02"), choice(), Input.Send)
        val save = checkNotNull(slot.load().getOrNull())
        assertEquals(DEMO, save.titleId)
        assertEquals(SECOND, save.season.results.size)
        assertTrue(
            save.season.results
                .last()
                .flags
                .containsAll(carried),
        )
        assertFalse(reference.exists())
        val before = checkNotNull(slot.files.read(AtomicStore.MAIN))
        assertEquals(DEMO, host.detail.value)
        activity.onBackPressedDispatcher.onBackPressed()
        advanceUntil("catalog after ending") { host.detail.value == null }
        assertFalse(activity.isFinishing)
        boot()
        reachDecision()
        tap("first title", "Send")
        advanceUntil("first save") { state.committedInputs >= FIRST }
        val saved = checkNotNull(reference.load().getOrNull())
        assertEquals(referenceId(), saved.titleId)
        assertTrue(before.contentEquals(slot.files.read(AtomicStore.MAIN)), "Demo save changed")
        verifyDemoWrite(host.graph.packs, saved)
    }

    // Replay the opposite write order in a fresh graph without disturbing the live reader.
    private fun verifyDemoWrite(
        packs: PackSource,
        saved: SaveFile,
    ) = runTest {
        val graph = TestGraph(TestDispatchers(testScheduler).dispatchers, packs).graph
        val first = graph.store(saved.titleId)
        checkNotNull(first.save(saved).getOrNull())
        val before = checkNotNull(first.files.read(AtomicStore.MAIN))
        val demo = graph.store(DEMO)
        assertFalse(demo.exists())
        val holder = SessionHolder(graph, this)
        try {
            val session = assertIs<BootResult.Ready>(holder.open(DEMO)).session
            assertTrue(session.flush())
        } finally {
            holder.close()
        }
        val started = checkNotNull(demo.load().getOrNull())
        assertEquals(DEMO, started.titleId)
        assertEquals(FIRST, started.current?.key?.episode)
        assertTrue(before.contentEquals(first.files.read(AtomicStore.MAIN)), "Reference save changed")
    }

    private fun SlicePlayer.play(
        number: Int,
        vararg inputs: Input,
    ) {
        advanceUntil("episode $number") { host.state.value is RootState.InTitle && host.title.value != null }
        assertEquals(DEMO, title.manifest.id)
        assertEquals(number, state.episode.episode)
        val path = "titles/${DEMO.value}/s1/e0$number.pack"
        val bytes = activity.assets.open(path).use { it.readBytes() }
        val pack = checkNotNull(PackCodec.V1.decode(bytes).getOrNull())
        inputs.forEachIndexed { index, input ->
            reachDecision()
            settle(SETTLE)
            act(pack, input)
            advanceUntil("commit $index") { state.committedInputs > index || state.lastRejection != null }
            check(state.lastRejection == null && state.committedInputs == index.inc())
            settle(SETTLE)
        }
        reachDecision()
        settle(SETTLE)
        assertEquals(SessionStatus.EPISODE_ENDED, state.status)
        finishEpisode()
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val TOOL = 0
        const val PROOF = 1
        const val CHOICE = 2
        const val SELECTED = 0
        const val SETTLE = 28
        val DEMO = TitleId(Fixtures.read("app/src/test/fixtures/second-title.id").trim())

        fun tool() = Input.Choose(TOOL, SELECTED)

        fun proof(id: String) = Input.Present(PROOF, PinId(id))

        fun choice() = Input.Choose(CHOICE, SELECTED)
    }
}
