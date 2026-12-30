package studio.app

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import studio.app.book3.PhaseWiring
import studio.app.book3.PlayingTitle
import studio.app.book3.phaseWirings
import studio.engine.session.TitleSession
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.PhoneProfile
import studio.script.model.TitleManifest
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Target
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.surfaces.coach.Finger
import studio.surfaces.coach.Gesture
import studio.surfaces.search.SearchFeedback
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.MessageLinks
import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class PluginWiringTest {
    private val plugins = PluginWiring.build()

    // Tools of Book 3 that a fixture title asks for already and no phase draws yet: the card asks instead. Whoever
    // brings the tool in its PxxWiring takes the line out.
    private val waitingTools = emptySet<String>()

    /** The phone app of a call is P64.17. */
    private val waitingApps = setOf("calls")

    @Test
    fun everyDeclaredKindHasARegistrationOrAnExplicitPendingEntry() {
        val installed = compiledTitles()
        val expected =
            Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lines().filter(String::isNotBlank)
        assertTrue(expected.isNotEmpty() && installed.map { it.name }.containsAll(expected))
        val namedApps = mutableSetOf<String>()
        val namedTools = mutableSetOf<String>()
        for (folder in installed) {
            val id = assertNotNull(TitleId.of(folder.name).getOrNull())
            val pack = PackReader.readTitle(folder.resolve("title.pack").readBytes(), id)
            val manifest = assertNotNull(pack.getOrNull()).manifest
            manifest.apps.mapTo(namedApps) { it.kind }
            namedTools.addAll(manifest.vocab.tools.values)
        }
        addTemplate(namedApps, namedTools)
        assertEquals(PluginWiring.pendingApps + waitingApps, namedApps - plugins.apps.keys.toSet())
        val added = installed.flatMap { phaseTools(it) }.toSet()
        assertEquals(PluginWiring.pendingTools + waitingTools, namedTools - plugins.surfaces.keys.toSet() - added)
        assertTrue(plugins.surfaces.keys.containsAll(listOf("card", "dialog")))
        for (app in AppDef.defaults) assertNotNull(plugins.apps[app.kind])
    }

    /** A writer may ask with every tool that is called ready. Without its plugin that question is dead for the player. */
    @Test
    fun everyToolThatIsCalledReadyIsInThePhone() {
        val ready =
            Fixtures
                .read("script/compiler/src/main/resources/abilities.tsv")
                .lines()
                .map { it.split('\t') }
                .mapNotNull { row -> row.getOrNull(1).takeIf { row.first() == "PROMPT" && row[2] == "ready" } }
        assertTrue(ready.containsAll(IN_THE_CHAT + "field"), "$ready")
        playing(folder(MINI_ID)) { at -> assertEquals(emptyList(), ready - IN_THE_CHAT - WITH_ITS_OWN - installedTools(at)) }
    }

    /** A binding file can name a tool that title.toml does not, and only the pack knows it. */
    @Test
    fun everyToolThatAnEpisodeAsksWithIsInThePhone() {
        val named = mutableSetOf<String>()
        for (folder in compiledTitles().filter { it.resolve(FIRST_PACK).isFile }) {
            playing(folder) { at ->
                val asked = at.pack.interactions.mapNotNull { it.tool }.toSet()
                assertEquals(emptySet(), asked - WITH_ITS_OWN - installedTools(at), folder.name)
                named += asked - at.title.manifest.vocab.tools.values.toSet()
            }
        }
        assertTrue("field" in named, "$named")
    }

    private fun installedTools(at: PlayingTitle): Set<String> = PluginWiring.install(at).surfaces.keys.toSet()

    @Test
    fun thePlayingPhoneInstallsItsOwnToolsWithTheCardAsFallback() {
        playing(folder(referenceId())) { at ->
            val installed = PluginWiring.install(at)
            for (kind in PluginWiring.pendingTools) assertEquals(kind, installed.surface(kind).kind)
            assertSame(installed.surface("card"), installed.surface("unknown"))
            assertSame(plugins.surface("card"), plugins.surface("search"))
            val otherPhone = PluginWiring.install(at.title, at.pack, at.owner, at.tools)
            assertNotSame(installed.surface("search"), otherPhone.surface("search"))
            val manifest = at.title.manifest
            for (kind in listOf("files", "evidence", "ledger")) {
                if (manifest.apps.any { it.kind == kind }) assertEquals(kind, installed.app(kind)?.kind)
            }
            assertTrue(plugins.surfaces.keys.none { it in PluginWiring.pendingTools })
        }
    }

    @Test
    fun aPhaseStandsBehindTheFirstBookInThePhoneAndInTheCatalog() {
        playing(folder(referenceId())) { at ->
            val phases = listOf(SamplePhase("one"), SamplePhase("two"))
            val before = PluginWiring.install(at, emptyList())
            val after = PluginWiring.install(at, phases)
            assertEquals(before.apps.keys + listOf("one", "two"), after.apps.keys)
            assertEquals(before.surfaces.keys + listOf("one", "two"), after.surfaces.keys)
            val catalog = PluginWiring.build(at.title, emptyList())
            assertEquals(catalog.apps.keys + listOf("one", "two"), PluginWiring.build(at.title, phases).apps.keys)
            assertEquals(BOOK_ONE_APPS, before.apps.keys)
            assertEquals(BOOK_ONE_TOOLS, before.surfaces.keys)
        }
    }

    /** A kind that only the catalog knows costs the title its tile, and nothing says so. */
    @Test
    fun aPhaseNamesTheSameAppsInTheCatalogAndInThePhone() {
        val playable = compiledTitles().filter { it.resolve(FIRST_PACK).isFile }
        assertTrue(playable.isNotEmpty())
        for (folder in playable) {
            playing(folder) { at ->
                for (phase in phaseWirings) {
                    val named = phase.catalog(at.title).map { it.kind }.toSet()
                    val place = "${folder.name}, ${phase.javaClass.simpleName}"
                    assertEquals(named, phase.apps(at).map { it.kind }.toSet(), place)
                    assertTrue(phase.catalog(null).map { it.kind }.containsAll(named), place)
                }
            }
        }
    }

    /** A phase whose file stands in no list is missing from the phone, and nothing says so. */
    @Test
    fun everyWiringFileIsListedInTheOrderOfThePhases() {
        val folder = Fixtures.repoRoot().resolve("app/src/main/kotlin/studio/app/book3").toFile()
        val files =
            folder
                .list()
                .orEmpty()
                .filter { it.matches(Regex("P[0-9]+Wiring[.]kt")) }
                .sorted()
        assertTrue(files.isNotEmpty())
        assertEquals(files, phaseWirings.map { "${it.javaClass.simpleName}.kt" })
    }

    @Test
    fun aTitleWithoutTheCoachHasNoneInTheToolsOfAPhase() {
        val phases = listOf(SamplePhase("one", mapOf("one" to PULL)))
        playing(folder(MINI_ID)) { at ->
            val loud = at.title.manifest
            val quiet =
                TitleManifest(
                    loud.id,
                    loud.name,
                    loud.version,
                    loud.engineApi,
                    seasons = loud.seasons,
                    vocab = loud.vocab,
                    phone = PhoneProfile(gestureCoach = false),
                )
            val still = PlayingTitle(at.title.copy(manifest = quiet), at.pack, at.owner, at.tools, at.details)
            assertTrue(PluginWiring.install(still, phases).surface("one") is SampleTool)
        }
    }

    @Test
    fun theCoachStandsInAToolWhoseMovementThePhaseNames() {
        val phases = listOf(SamplePhase("one", mapOf("one" to PULL), listOf("other")), SamplePhase("two"))
        playing(folder(MINI_ID)) { at ->
            val installed = PluginWiring.install(at, phases)
            assertEquals("one", installed.surface("one").kind)
            assertTrue(installed.surface("one") !is SampleTool)
            assertTrue(installed.surface("two") is SampleTool)
            assertTrue(installed.surface("other") is SampleTool, "the movement belongs to another tool of the phase")
        }
    }

    @Test
    fun aKindThatTwoPhasesRegisterStopsTheStartAndIsNamed() {
        playing(folder(referenceId())) { at ->
            val twice = listOf(SamplePhase("same"), SamplePhase("same"))
            val phone = assertFailsWith<IllegalArgumentException> { PluginWiring.install(at, twice) }
            val catalog = assertFailsWith<IllegalArgumentException> { PluginWiring.build(at.title, twice) }
            for (failure in listOf(phone, catalog)) assertTrue("same" in failure.message.orEmpty())
            assertFailsWith<IllegalArgumentException> { PluginWiring.install(at, listOf(SamplePhase("search"))) }
        }
    }

    @Test
    fun comparisonOnlyLoadsVerifiedImagesFromItsTitle() {
        val id = assertNotNull(TitleId.of(referenceId().value).getOrNull())
        val folder = Fixtures.repoRoot().resolve("build/titles/${id.value}").toFile()
        val title = assertNotNull(PackReader.readTitle(folder.resolve("title.pack").readBytes(), id).getOrNull())
        val image = AssetRef("receipt", "image", false, hash = "a".repeat(HASH_LENGTH))
        val signed = title.copy(assets = mapOf(image.id to requireNotNull(image.hash)))
        assertEquals(id, assertNotNull(signed.resolve(image)).title)
        assertNull(signed.resolve(image.copy(hash = "b".repeat(HASH_LENGTH))))
        assertNull(signed.resolve(image.copy(placeholder = true)))
        assertNull(signed.resolve(image.copy(kind = "audio")))
        assertNull(signed.resolve(image.copy(id = "unknown")))
    }

    /** The first episode of a compiled title, installed as the phone does it. */
    private fun <T> playing(
        folder: File,
        read: (PlayingTitle) -> T,
    ): T {
        val id = assertNotNull(TitleId.of(folder.name).getOrNull())
        val title = assertNotNull(PackReader.readTitle(folder.resolve("title.pack").readBytes(), id).getOrNull())
        val expected = PackExpectation(id, SeasonId("s1"), FIRST, title.cast)
        val episode = assertNotNull(PackReader.read(folder.resolve(FIRST_PACK).readBytes(), expected).getOrNull())
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val owner = time.director
            val dispatcher = requireNotNull(time.scope.coroutineContext[ContinuationInterceptor])
            val tools = PlaybackTools(MessageLinks(), dispatcher, SearchFeedback(owner))
            read(PlayingTitle(title, episode, owner, tools, ProofLinks(owner, tools.links::openEvidence)))
        }
    }

    private fun compiledTitles(): List<File> =
        Fixtures
            .repoRoot()
            .resolve("build/titles")
            .toFile()
            .listFiles()
            .orEmpty()
            .filter { it.resolve("title.pack").isFile }

    private fun folder(id: TitleId): File = Fixtures.repoRoot().resolve("build/titles/${id.value}").toFile()

    /** These tools need a session. The catalog cannot list them. */
    private fun phaseTools(folder: File): List<String> {
        if (!folder.resolve(FIRST_PACK).isFile) return emptyList()
        return playing(folder) { at -> phaseWirings.flatMap { it.tools(at) }.map { it.kind } }
    }

    private class SamplePhase(
        private val kind: String,
        override val gestures: Map<String, Gesture> = emptyMap(),
        private val more: List<String> = emptyList(),
    ) : PhaseWiring {
        override fun apps(at: PlayingTitle): List<AppPlugin> = catalog(at.title)

        override fun tools(at: PlayingTitle): List<SurfacePlugin> = (listOf(kind) + more).map(::SampleTool)

        override fun catalog(title: TitlePack?): List<AppPlugin> = listOf(PlaceholderApp(kind, "Sample") { Icons.File })
    }

    private class SampleTool(
        override val kind: String,
    ) : SurfacePlugin {
        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    /** The template is a source skeleton. It does not ship a compiled title pack. */
    private fun addTemplate(
        apps: MutableSet<String>,
        tools: MutableSet<String>,
    ) {
        var section = ""
        var customApps = false
        for (raw in Fixtures.read("titles/_template/title.toml").lineSequence()) {
            val line = raw.substringBefore('#').trim()
            if (line.startsWith("[")) {
                section = line
                if (line == "[[apps]]") customApps = true
            } else if ('=' in line) {
                val key = line.substringBefore('=').trim()
                val value = line.substringAfter('=').trim().trim('"', '\'')
                if (section == "[[apps]]" && key == "kind") apps.add(value)
                if (section == "[vocab.tools]") tools.add(value)
            }
        }
        if (!customApps) AppDef.defaults.mapTo(apps) { it.kind }
    }
}

/** These are answered in the chat and on the papers. No plugin draws them. */
private val IN_THE_CHAT = setOf("action", "proof", "reply")

/** A film needs a player and a room its rounds. Without them the card asks, and FilmEveningTest and PlaceWalkTest open both. */
private val WITH_ITS_OWN = setOf("film", "place")
private const val FIRST = 1
private const val FIRST_PACK = "s1/e01.pack"
private const val HASH_LENGTH = 64
private const val MIDDLE = 0.5f
private const val LOW = 0.8f
private val PULL = Gesture(Finger(MIDDLE, LOW), Finger(MIDDLE, MIDDLE), "sample.pull")
private val BOOK_ONE_APPS = listOf("chat", "messages", "files", "ledger", "evidence", "recorder")
private val BOOK_ONE_TOOLS = listOf("card", "dialog", "clock", "search", "compare", "cross")
