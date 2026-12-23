package studio.script.compiler

import studio.script.compiler.read.ManifestReader
import studio.script.model.ProofRules
import studio.script.model.TitleManifest
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TareekhManifestTest {
    private val title = Fixtures.repoRoot().resolve("titles/tareekh")

    @Test
    fun shippedSeasonAndApplications() {
        val manifest = load()
        assertEquals("tareekh", manifest.id.value)
        val season = manifest.seasons.single()
        assertEquals("s1", season.id.value)
        assertEquals((FIRST..LAST).map { "e$it.txt" }, season.episodes.map { it.file })
        assertEquals((FIRST..LAST).toList(), season.episodes.map { it.number })
        assertEquals(APPS, manifest.apps.size)
        assertEquals(listOf("Office IT", "Instagram"), manifest.apps.filter { it.kind == "external" }.map { it.label })
        assertEquals("Chats", manifest.apps.single { it.kind == "chat" }.label)
        assertEquals(ProofRules(), manifest.proof)
    }

    @Test
    fun vocabularyAndTrustMeter() {
        val manifest = load()
        val expected = mapOf("GHADI" to "clock", "COMPARE" to "compare", "TALAASH" to "search", "JIRAH" to "cross")
        assertEquals(expected, manifest.vocab.tools)
        assertEquals("nahi pata", manifest.vocab.unknownToken)
        val words = Fixtures.read("titles/_fixtures/golden/tareekh/vocab-words.toml")
        val lines = Fixtures.read("titles/tareekh/title.toml").lines()
        for (line in words.lineSequence().filter { it.isNotBlank() && !it.startsWith('#') }) assertTrue(line in lines)
        val trust = manifest.meters.single()
        assertEquals("kamat-trust", trust.id.value)
        assertEquals("M+" to "M-", trust.up to trust.down)
        assertEquals(listOf(-LIMIT, START, LIMIT), listOf(trust.min, trust.start, trust.max))
    }

    @Test
    fun cardAndAppPatternsMatchOnlyTheMeasuredEvents() {
        val manifest = load()
        val series = manifest.cardSeries.single()
        assertEquals("jay", series.id.value)
        assertEquals(CARDS, series.total)
        val patterns =
            manifest.eventPatterns.associate { it.kind to Regex(it.pattern) } + ("card" to Regex(series.pattern))
        val events = Fixtures.read("titles/_fixtures/golden/tareekh/events.tsv").lineSequence()
        val counts = mutableMapOf<String, Int>()
        for (row in events.drop(FIRST).filter(String::isNotBlank)) {
            val (_, _, _, kind, body) = row.split('\t')
            val matches = patterns.filterValues { it.matches(body) }.keys
            assertEquals(setOf(kind).intersect(patterns.keys), matches)
            for (match in matches) counts[match] = (counts[match] ?: START).inc()
        }
        assertEquals(
            mapOf(
                "card" to MEASURED_CARDS,
                "ledger.open" to PAGES,
                "ledger.synced" to PAGES,
                "recorder.on" to FIRST,
                "recorder.off" to FIRST,
            ),
            counts,
        )
    }

    private fun load(): TitleManifest {
        val result = ManifestReader.readManifest(title)
        assertEquals(emptyList(), result.problemsOrEmpty())
        return assertNotNull(result.getOrNull())
    }

    private companion object {
        const val FIRST = 1
        const val LAST = 6
        const val APPS = 7
        const val LIMIT = 5
        const val START = 0
        const val CARDS = 15
        const val MEASURED_CARDS = 7
        const val PAGES = 5
    }
}
