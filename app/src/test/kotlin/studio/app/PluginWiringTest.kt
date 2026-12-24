package studio.app

import org.junit.Test
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.pack.PackReader
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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
