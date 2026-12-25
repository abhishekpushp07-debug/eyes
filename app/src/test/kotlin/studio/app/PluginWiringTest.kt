package studio.app

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import studio.engine.session.TitleSession
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.ir.AssetRef
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.surfaces.search.SearchFeedback
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.shell.MessageLinks
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class PluginWiringTest {
    private val plugins = PluginWiring.build()

    @Test
    fun everyDeclaredKindHasARegistrationOrAnExplicitPendingEntry() {
        val compiled = Fixtures.repoRoot().resolve("build/titles").toFile()
        val installed = compiled.listFiles().orEmpty().filter { it.resolve("title.pack").isFile }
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
        assertEquals(PluginWiring.pendingApps, namedApps - plugins.apps.keys.toSet())
        assertEquals(PluginWiring.pendingTools, namedTools - plugins.surfaces.keys.toSet())
        assertTrue(plugins.surfaces.keys.containsAll(listOf("card", "dialog")))
        for (app in AppDef.defaults) assertNotNull(plugins.apps[app.kind])
    }

    @Test
    fun thePlayingPhoneInstallsItsOwnToolsWithTheCardAsFallback() {
        val id = assertNotNull(TitleId.of(referenceId().value).getOrNull())
        val folder = Fixtures.repoRoot().resolve("build/titles/${id.value}").toFile()
        val title = assertNotNull(PackReader.readTitle(folder.resolve("title.pack").readBytes(), id).getOrNull())
        val expected = PackExpectation(id, SeasonId("s1"), FIRST, title.cast)
        val episode = assertNotNull(PackReader.read(folder.resolve("s1/e01.pack").readBytes(), expected).getOrNull())
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val dispatcher = requireNotNull(time.scope.coroutineContext[ContinuationInterceptor])
            val installed =
                PluginWiring.install(
                    title,
                    episode,
                    time.director,
                    PlaybackTools(MessageLinks(), dispatcher, SearchFeedback(time.director)),
                )
            for (kind in PluginWiring.pendingTools) assertEquals(kind, installed.surface(kind).kind)
            assertSame(installed.surface("card"), installed.surface("unknown"))
            assertSame(plugins.surface("card"), plugins.surface("search"))
            val otherPhone =
                PluginWiring.install(
                    title,
                    episode,
                    time.director,
                    PlaybackTools(MessageLinks(), dispatcher, SearchFeedback(time.director)),
                )
            assertNotSame(installed.surface("search"), otherPhone.surface("search"))
            for (kind in listOf("files", "evidence", "ledger")) {
                if (title.manifest.apps.any { it.kind == kind }) assertEquals(kind, installed.app(kind)?.kind)
            }
            assertTrue(plugins.surfaces.keys.none { it in PluginWiring.pendingTools })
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

private const val FIRST = 1
private const val HASH_LENGTH = 64
