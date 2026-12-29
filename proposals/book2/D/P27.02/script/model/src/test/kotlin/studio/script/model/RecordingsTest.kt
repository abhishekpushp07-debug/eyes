package studio.script.model

import studio.kernel.AppId
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.kernel.TitleId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class RecordingsTest {
    private val audio = AppDef(AppId("mic"), "recorder", "Field Notes")
    private val files = AppDef(AppId("docs"), "files", "Files")
    private val vocab = Vocab(appNames = setOf("Field Notes", "Files"))

    private fun manifest(vararg apps: AppDef) =
        TitleManifest(TitleId("sample"), "Sample", 1, 1, seasons = emptyList(), vocab = vocab, apps = apps.toList())

    @Test
    fun recorderUsesTheManifestLabelAndPreservesTheRestOfThePlace() {
        val result = ThreadNames.classify("@ Field Notes · Hall · West", manifest(files, audio))
        assertEquals(ThreadName(ThreadKind.RECORDING, "Hall · West"), result.value)
        assertTrue(result.warnings.isEmpty())
    }

    @Test
    fun absentAppWarnsEvenWhenVocabularyStillListsItsMixedCaseLabel() {
        val result = ThreadNames.classify("@ Field Notes · Hall", manifest(files))
        assertEquals(ThreadName(ThreadKind.CHAT, "Field Notes · Hall"), result.value)
        assertEquals(ProblemCode.SEMANTIC_THREAD_PREFIX_UNKNOWN, result.warnings.single().code)
        assertEquals(Severity.WARNING, result.warnings.single().severity)
    }

    @Test
    fun blankSeparatorFallsBackWithoutLosingTheName() {
        val result = ThreadNames.classify("@ Field Notes · Hall", manifest(audio), "")
        assertEquals(ThreadName(ThreadKind.CHAT, "Field Notes · Hall"), result.value)
        assertEquals(Severity.WARNING, result.warnings.single().severity)
    }

    @Test
    fun customSeparatorAndLabelAreLiteral() {
        val title = manifest(AppDef(AppId("sound"), "recorder", "Voz"))
        assertEquals(ThreadName(ThreadKind.RECORDING, "A"), ThreadNames.classify("Voz | A", title, " | ").value)
        assertEquals(ThreadKind.CHAT, ThreadNames.classify("Voz · A", title, " | ").value.kind)
        assertEquals(ThreadKind.APP, ThreadNames.classify("Voz", title).value.kind)
    }

    @Test
    fun unrelatedAppsGroupsAndMissingPlacesAreNeverRecorded() {
        val title = manifest(audio, files)
        assertEquals(ThreadKind.APP, ThreadNames.classify("Files · Hall", title).value.kind)
        assertEquals(ThreadKind.GROUP, ThreadNames.classify("GROUP · Hall", title).value.kind)
        assertEquals(ThreadKind.CHAT, ThreadNames.classify("Field Notes · ", title).value.kind)
        assertEquals(ThreadKind.CHAT, ThreadNames.classify("Field Notes Extra · Hall", title).value.kind)
    }

    @Test
    fun legacyVocabularyDoesNotInferARecorderKindOrChangeWarnings() {
        assertEquals(ThreadKind.APP, ThreadNames.classify("Field Notes · Hall", vocab).value.kind)
        assertTrue(ThreadNames.classify("Office · Hall", vocab).warnings.isEmpty())
        assertEquals(1, ThreadNames.classify("MISSING · Hall", vocab).warnings.size)
    }

    @Test
    fun durationIsOptionalAndExplicitZeroSurvives() {
        val open = RecordingDef(ThreadId("session"), "Hall")
        assertNull(open.writtenDurationSec)
        assertEquals(0, open.copy(writtenDurationSec = 0).writtenDurationSec)
        assertEquals(120, open.copy(writtenDurationSec = 120).writtenDurationSec)
    }
}
