package studio.apps.evidence

import org.tomlj.Toml
import studio.script.compiler.read.LexiconReader
import studio.script.compiler.read.ManifestReader
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class EvidenceStringsTest {
    private val keys =
        LexKeys::class.java.fields
            .filter { it.type == String::class.java }
            .map { it.get(null) as String }
            .toSet()

    @Test
    fun onlyTheAppNameChangesInTheFirstTitle() {
        val catalog = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt")
        val title = Fixtures.repoRoot().resolve("titles").resolve(catalog.lineSequence().first())
        val result = LexiconReader.read(title)
        assertTrue(result.problemsOrEmpty().isEmpty())
        val words = assertNotNull(result.getOrNull())
        val group = keys.filter { it.substringBefore('.') in setOf("evidence", "proof", "decision", "hint") }
        assertEquals(listOf(LexKeys.EVIDENCE_TITLE), group.filter { words.text(it) != Lexicons.defaults.text(it) })
        val manifest = assertNotNull(ManifestReader.readManifest(title).getOrNull())
        val app = manifest.apps.single { it.kind == "evidence" }
        assertEquals(app.label, words.text(LexKeys.EVIDENCE_TITLE))
        val entries = Toml.parse(title.resolve("lexicon.toml"))
        assertTrue(entries.errors().isEmpty())
        val declared = entries.keyPathSet().map { it.joinToString(".") }.filter { it in group }
        assertEquals(listOf(LexKeys.EVIDENCE_TITLE), declared)
    }

    @Test
    fun everyLiteralLookupInEvidenceAndSurfacesHasADefault() {
        val lookup = Regex("""\.text\s*\(\s*(?:key\s*=\s*)?"([^"]+)"""")
        val probe = """words.text("evidence.save") + words.text(key = "evidence.missing")"""
        val unknown = lookup.findAll(probe).map { it.groupValues.last() }.filterNot { it in keys }
        assertEquals(listOf("evidence.missing"), unknown.toList())
        for (module in listOf("apps/evidence", "surfaces")) {
            val root =
                Fixtures
                    .repoRoot()
                    .resolve(module)
                    .resolve("src/main/kotlin")
                    .toFile()
            assertTrue(root.isDirectory)
            for (source in root.walkTopDown().filter { it.extension == "kt" }) {
                for (match in lookup.findAll(source.readText())) {
                    val key = match.groupValues.last()
                    assertTrue(key in keys, "Unknown lexicon key in ${source.name}: $key")
                }
            }
        }
        // Constant lookups are compiler-checked. Also cover defaults even before a consumer uses them.
        for (key in keys) {
            val text = Lexicons.defaults.text(key)
            assertNotEquals("<$key>", text)
            assertTrue(text.isNotBlank(), key)
        }
    }
}
