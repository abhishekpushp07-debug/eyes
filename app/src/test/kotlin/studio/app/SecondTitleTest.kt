package studio.app

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.save.AtomicStore
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.kernel.TitleId
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackReader
import studio.testkit.Fixtures
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
            val (index, pack) = verifySoloContents(javaClass.unitResourceArchive(), selected.value)
            assertTrue(index.contentEquals(catalogBytes), "Catalog differs from the selected archive")
            val entries = assets.list("titles").orEmpty().sorted()
            val valid = entries == listOf("catalog") || entries == listOf("catalog", selected.value).sorted()
            assertTrue(valid, "Unexpected solo asset listing, count=" + entries.size)
            if (selected != DEMO) assertTrue(assets.list("titles/${DEMO.value}").isNullOrEmpty())
            val bytes = assets.open("titles/${selected.value}/title.pack").use { it.readBytes() }
            assertTrue(pack.contentEquals(bytes), "Installed pack differs from the selected archive")
            assertTrue(PackReader.readTitle(bytes, selected).getOrNull() != null, "Invalid solo title pack")
            val mode = if (selected != DEMO && selected == referenceId()) "soloReference" else "soloOther"
            System.out.appendLine("secondTitleProof=$mode")
            return
        }
        assertTrue(catalog.containsAll(listOf(DEMO.value, referenceId().value)))
        SlicePlayer(frames).use { it.playBoth() }
        System.out.appendLine("secondTitleProof=hub")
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
        advanceUntil("both titles") {
            val visible = nodes().flatMap { it.labels() }
            first.entry.name in visible && second.entry.name in visible
        }
        tap("demo", second.entry.name)
        tap("play", "Play")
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
        assertEquals(referenceId(), reference.load().getOrNull()?.titleId)
        assertContentEquals(before, slot.files.read(AtomicStore.MAIN))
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
