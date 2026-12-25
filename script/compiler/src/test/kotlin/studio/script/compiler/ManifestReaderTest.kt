package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TomlSource
import studio.script.model.ProofRules
import studio.script.model.nearestKey
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ManifestReaderTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun missDefaultsAreScopedToAToolAndRequireValidContent() {
        fun read(setting: String) = ManifestReader.readManifest(source("$TITLE\n[toolMiss.compare]\n$setting"))
        val title = assertNotNull(read("line='Look closer'\nlimit=1\ncost=1").getOrNull())
        assertEquals(ONE, title.toolMiss.compare?.limit)
        assertEquals(ONE, title.toolMiss.compare?.cost)
        assertNull(read("cost=-1").getOrNull())
        assertEquals("Look closer", title.toolMiss.compare?.line)
        assertNull(title.toolMiss.search)
        val delayed = assertNotNull(read("optionDelayMs=300").getOrNull())
        assertEquals(WAIT_MS, delayed.toolMiss.compare?.optionDelayMs)
        assertEquals(
            "never",
            read("optionPolicy='never'")
                .getOrNull()
                ?.toolMiss
                ?.compare
                ?.optionPolicy,
        )
        assertNull(read("optionPolicy='sometimes'").getOrNull())
        assertNull(read("optionDelayMs=0").getOrNull())
        assertNull(read("limit=1\noptionPolicy='always'").getOrNull())
        assertNull(read("limit=0").getOrNull())
        assertNull(read("line='   '").getOrNull())
    }

    @Test
    fun readsMiniAndDiscoversBothScripts() {
        val dir = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val result = ManifestReader.read(dir)
        assertEquals(emptyList(), result.problemsOrEmpty())
        val title = assertNotNull(result.getOrNull())
        assertEquals("mini", title.manifest.id.value)
        assertEquals(listOf("e1.story", "e2.story"), title.scripts.map { it.fileName.toString() })
        assertEquals(
            "clock",
            title.manifest.vocab.tools
                .getValue("CLOCK"),
        )
        assertNotNull(title.cast.resolve("ME"))
    }

    @Test
    fun findsBindingsAndSuppliesDefaults() {
        val dir = source()
        val season = Files.createDirectories(dir.resolve("seasons/s1"))
        val binding = Files.createFile(season.resolve("e1.bind.toml"))
        val result = assertNotNull(ManifestReader.read(dir).getOrNull())
        assertEquals(listOf(binding), result.bindings)
        assertEquals("en", result.manifest.locale)
        assertTrue(result.scripts.isEmpty())
    }

    @Test
    fun defaultsToDarkWithOrWithoutPhoneTableAndAcceptsExplicitLight() {
        assertTrue(assertNotNull(ManifestReader.readManifest(source()).getOrNull()).phone.dark)
        val noScheme = source("$TITLE\n[phone]\nowner='Guest'")
        assertTrue(assertNotNull(ManifestReader.readManifest(noScheme).getOrNull()).phone.dark)
        val light = source("$TITLE\n[phone]\ndark=false")
        assertFalse(assertNotNull(ManifestReader.readManifest(light).getOrNull()).phone.dark)
    }

    @Test
    fun typoIsBothAnUnknownKeyAndAMissingRequiredKeyOnTheRelevantLine() {
        val dir = source(TITLE.replace("engineApi", "engineAPI"))
        val result = assertIs<Outcome.Err>(ManifestReader.read(dir))
        val warning = result.problems.single { it.severity == Severity.WARNING }
        val error = result.problems.single { it.severity == Severity.ERROR }
        assertEquals(ProblemCode.PARSE_KEY_UNKNOWN, warning.code)
        assertEquals(ProblemCode.PARSE_KEY_MISSING, error.code)
        assertContains(warning.message, "engineApi")
        assertEquals(SourceRef("title.toml", API_LINE), warning.ref)
        assertEquals(warning.ref, error.ref)
    }

    @Test
    fun acceptsKnownPhoneColorsAndWarnsOnlyForUnknownRoles() {
        val dir = source("$TITLE\n[phone]\ndark = false\n[phone.tokens]\naccent = '#102030'\nacccent = '#405060'")
        val result = ManifestReader.read(dir)
        assertIs<Outcome.Ok<*>>(result)
        val warning = result.problemsOrEmpty().single()
        assertEquals(ProblemCode.SEMANTIC_TOKEN_UNKNOWN, warning.code)
        assertEquals(Severity.WARNING, warning.severity)
        assertContains(warning.message, "acccent")
    }

    @Test
    fun locatesTheContrastWarningOnTheAuthoredRole() {
        val manifest = "$TITLE\n[phone]\ndark = false\n[phone.tokens]\nbubbleOut = '#155358'"
        val result = ManifestReader.readManifest(source(manifest))
        assertIs<Outcome.Ok<*>>(result)
        val warning = result.problemsOrEmpty().single()
        assertEquals(Severity.WARNING, warning.severity)
        assertEquals(SourceRef("title.toml", manifest.lineSequence().count()), warning.ref)
        assertContains(warning.message, "bubbleOut")
        assertContains(warning.message, "4.5:1")
    }

    @Test
    fun nestedWarningSurvivesDecodeAndModelValidation() {
        val dir = source("$TITLE\n[pacing]\nminCp = 15")
        val result = ManifestReader.read(dir)
        val warning = result.problemsOrEmpty().single()
        assertEquals(Severity.WARNING, warning.severity)
        assertEquals(SourceRef("title.toml", NESTED_LINE), warning.ref)
        assertContains(warning.message, "minCps")
        assertNotNull(result.getOrNull())
    }

    @Test
    fun reportsAllMissingKeysAndBadTypesAcrossBothFiles() {
        val bad = "id = 'BAD'\nname = 8\nversion = '1'\nengineApi = 1\nattention = 'NEVER'\nseasons = false"
        val issues = ManifestReader.read(source(bad, "contacts = [{}]")).problemsOrEmpty()
        assertEquals(
            mapOf(
                ProblemCode.ID_INVALID to ONE,
                ProblemCode.PARSE_VALUE_INVALID to INVALID_VALUES,
                ProblemCode.PARSE_KEY_MISSING to MISSING_FIELDS,
            ),
            issues.groupingBy { it.code }.eachCount(),
        )
        assertEquals(setOf("title.toml", "cast.toml"), issues.map { assertNotNull(it.ref).file }.toSet())
    }

    @Test
    fun mapsSemanticFailuresBackToBothTables() {
        val dir = source("$TITLE\n[pacing]\nminCps = -1", CAST.replace("'ME'", "'PERSON'"))
        val errors = ManifestReader.read(dir).problemsOrEmpty()
        assertEquals(
            setOf(ProblemCode.SEMANTIC_PACING_RANGE, ProblemCode.SEMANTIC_CAST_ME),
            errors.map { it.code }.toSet(),
        )
        assertEquals(setOf("title.toml", "cast.toml"), errors.map { assertNotNull(it.ref).file }.toSet())
    }

    @Test
    fun missingFileAndSyntaxProblemsCarryLocations() {
        val dir = source("$TITLE\n[unfinished")
        val missing = source()
        val cast = missing.resolve("cast.toml")
        Files.move(cast, missing.resolve("backup.toml"))
        assertIs<Outcome.Err>(ManifestReader.read(missing))
        Files.write(dir.resolve("cast.toml"), byteArrayOf(INVALID_UTF8))
        val errors = ManifestReader.read(dir).problemsOrEmpty()
        assertEquals(setOf("title.toml", "cast.toml"), errors.map { assertNotNull(it.ref).file }.toSet())
        assertTrue(errors.all { it.code == ProblemCode.PARSE_TOML })
        assertTrue(errors.any { assertNotNull(it.ref).line > ONE })
    }

    @Test
    fun preservesQuotedDottedKeysAndDoesNotTurnDatesIntoStrings() {
        val file = source().resolve("lexicon.toml")
        Files.writeString(file, "'chat.typing' = 'Typing'\n'date' = 2026-01-01")
        val doc = assertNotNull(TomlSource.read(file).getOrNull())
        assertEquals(setOf("chat.typing", "date"), doc.keys)
        assertEquals("Typing", doc.string("chat.typing"))
        assertEquals(ONE, doc.line("chat.typing"))
        assertNull(doc.string("date"))
        assertFalse(doc.keys.contains("chat"))
    }

    @Test
    fun suggestionsHaveStableTiesAndAcceptEmptyDictionaries() {
        assertNull(nearestKey("anything", emptyList()))
        assertEquals("abc", nearestKey("ab", setOf("abd", "abc")))
        assertEquals("engineApi", nearestKey("ENGINEAPI", listOf("version", "engineApi")))
    }

    @Test
    fun hidingPatienceDoesNotDisableProofHintsOrChangeTheBudget() {
        val base = assertNotNull(ManifestReader.readManifest(source()).getOrNull())
        assertTrue(base.showPatience)
        val hidden = source("$TITLE\nshowPatience=false")
        val title = assertNotNull(ManifestReader.readManifest(hidden).getOrNull())
        assertFalse(title.showPatience)
        assertEquals(base.proof, title.proof)
        assertNull(ManifestReader.readManifest(source("$TITLE\nshowPatience='later'")).getOrNull())
    }

    @Test
    fun proofHintsAndOptionAccessAreIndependentTitleSettings() {
        val plain = assertNotNull(ManifestReader.readManifest(source()).getOrNull()).proof
        assertEquals(ProofRules.Hint.Subtle, plain.hint)
        assertFalse(plain.showOptions)
        val explicit = source("$TITLE\n[proof]\nhint='explicit'\nshowOptions=true")
        val active = assertNotNull(ManifestReader.readManifest(explicit).getOrNull()).proof
        assertEquals(ProofRules.Hint.Explicit, active.hint)
        assertTrue(active.showOptions)
        val silent = source("$TITLE\n[proof]\nhint='none'")
        assertEquals(ProofRules.Hint.None, assertNotNull(ManifestReader.readManifest(silent).getOrNull()).proof.hint)
        val malformed = source("$TITLE\n[proof]\nhint='secret'")
        assertNull(ManifestReader.readManifest(malformed).getOrNull())
    }

    private fun source(
        title: String = TITLE,
        cast: String = CAST,
    ): Path {
        val dir = temporary.newFolder().toPath()
        Files.writeString(dir.resolve("title.toml"), title)
        Files.writeString(dir.resolve("cast.toml"), cast)
        return dir
    }

    private companion object {
        const val INVALID_UTF8: Byte = -1
        const val ONE = 1
        const val WAIT_MS = 300
        const val API_LINE = 4
        const val NESTED_LINE = 7
        const val INVALID_VALUES = 4
        const val MISSING_FIELDS = 2
        const val TITLE = "id='desk'\nname='Desk'\nversion=1\nengineApi=1\nseasons=[]"
        const val CAST = "contacts=[{ id='guest', name='Guest', kind='ME' }]"
    }
}
