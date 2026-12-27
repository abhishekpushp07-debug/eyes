package studio.script.cli

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.pack.PackCodec
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.PrintStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal class ScanBundleTest {
    @get:Rule val work = TemporaryFolder()

    @Test
    fun locationsOnlyAcrossAssetsResourcesAndCode() {
        val folder = work.newFolder("titles", "fixture", "builders")
        folder.resolve("case.txt").writeText(REVIEW_SENTINEL)
        verify(
            "classes2.dex",
            "abc\t${REVIEW_SENTINEL.uppercase()}".encodeToByteArray(),
            CONTENT_ERROR,
            "classes2.dex byte 4",
        )
        verify("resources.arsc", REVIEW_SENTINEL.toByteArray(Charsets.UTF_16LE), CONTENT_ERROR, "resources.arsc byte 0")
        verify(REVIEW_SENTINEL, byteArrayOf(), CONTENT_ERROR, "entry-0 byte 0")
        verify("assets/image.webp", "An ordinary caption".encodeToByteArray(), SUCCESS, "passed")
    }

    @Test
    fun directoryRecordsCannotHidePrivateNamesOrPayloads() {
        work.newFolder("docs").resolve("model-brief.md").writeText(REVIEW_SENTINEL)
        for (path in listOf("assets/", "base/assets/")) {
            verify(path, byteArrayOf(), SUCCESS, "passed")
            verify("$path$REVIEW_SENTINEL/", byteArrayOf(), CONTENT_ERROR, "entry-0 byte")
            verify(path, REVIEW_SENTINEL.encodeToByteArray(), CONTENT_ERROR, "$path byte 0")
            verify(path, pack(REVIEW_SENTINEL), CONTENT_ERROR, "$path decoded byte")
        }
    }

    @Test
    fun mixedCaseBuilderDirectoriesProtectBothApkAndBundleEntries() {
        // Keep the scanner populated even if it misses the mixed-case directory.
        work.newFolder("docs").resolve("model-brief.md").writeText(PRIVATE)
        work.newFolder("titles", "fixture", "BuIlDeRs").resolve("case.txt").writeText(REVIEW_SENTINEL)
        for (entry in listOf("assets/menu", "base/assets/menu")) {
            verify(entry, REVIEW_SENTINEL.encodeToByteArray(), CONTENT_ERROR, "$entry byte 0")
            verify(entry, PUBLIC.encodeToByteArray(), SUCCESS, "passed")
        }
    }

    @Test
    fun modifiedUtf8CodeStringFailsWithoutPrintingTheNote() {
        val note = "🔍 $REVIEW_SENTINEL"
        work.newFolder("docs").resolve("model-brief.md").writeText(note)
        val encoded = ByteArrayOutputStream()
        DataOutputStream(encoded).use { it.writeUTF(note) }
        verify("base/dex/classes2.dex", encoded.toByteArray(), CONTENT_ERROR, "classes2.dex byte 2")
        verify("classes.dex", "An ordinary caption".encodeToByteArray(), SUCCESS, "passed")
    }

    @Test
    fun releaseNotesCannotHideInsideCompressedEpisodes() {
        val chapter = work.newFolder("titles", "fixture", "seasons", "s1")
        chapter.resolve("e1.txt").writeText("# ART: $REVIEW_SENTINEL")
        verify("base/assets/titles/fixture/s1/e01.pack", pack(REVIEW_SENTINEL), CONTENT_ERROR, "decoded byte")
        verify("assets/renamed", pack(REVIEW_SENTINEL), CONTENT_ERROR, "decoded byte")
        verify("assets/clean.pack", pack("Done"), SUCCESS, "passed")
        verify("assets/invalid.pack", byteArrayOf(), CONTENT_ERROR, "Cannot verify")
    }

    @Test
    fun regionDescriptionsStayPublicWhileLabelsAndBriefsDoNot() {
        val source = work.newFolder("titles", "fixture", "seasons", "s1")
        source
            .resolve(
                "e1.bind.toml",
            ).writeText("[[art.regions]]\nid='area'\nlabel='$REVIEW_SENTINEL'\naltLabel='$PUBLIC'")
        verify("assets/index", PUBLIC.encodeToByteArray(), SUCCESS, "passed")
        verify("assets/index", REVIEW_SENTINEL.encodeToByteArray(), CONTENT_ERROR, "byte 0")
        val docs = work.newFolder("docs")
        docs.resolve("model-brief.md").writeText(PRIVATE)
        verify("classes.dex", PRIVATE.encodeToByteArray(), CONTENT_ERROR, "byte 0")
        assertTrue(selectorBoundary())
        assertFalse(selectorBoundary(UnsafeOption::class.java))
    }

    @Test
    fun privateFieldsRemainProtectedThroughCsvAndJsonQuoting() {
        val docs = work.newFolder("docs")
        val quotation = "Pause at the \"door\" and then start again"
        val csv = quotation.replace("\"", "\"\"")
        docs.resolve("voice-brief.csv").writeText("\"transcript\",\"direction\"\n\"$PUBLIC\",\"$csv\"")
        verify("asset", pack(PUBLIC), SUCCESS, "passed")
        verify("asset", pack(quotation), CONTENT_ERROR, "decoded byte")
    }

    @Test
    fun quotedTranscriptAndMultilineDirectionsKeepTheirColumns() {
        val report = work.newFolder("build", "reports", "titles", "fixture").resolve("voice-brief.csv")
        val transcript = "Ask \"one\",\"$PUBLIC\",\"three\"."
        val csv = transcript.replace("\"", "\"\"")
        report.writeText(
            "\"transcript\",\"direction\",\"warning\"\n" +
                "\"$csv\",\"$PRIVATE\",\"\"\n" +
                "\"\",\"Wait.\n$REVIEW_SENTINEL\",\"\"",
        )
        for (entry in listOf("assets/menu", "base/assets/menu")) {
            verify(entry, transcript.encodeToByteArray(), SUCCESS, "passed")
            verify(entry, PRIVATE.encodeToByteArray(), CONTENT_ERROR, "$entry byte 0")
            verify(entry, REVIEW_SENTINEL.encodeToByteArray(), CONTENT_ERROR, "$entry byte 0")
        }
    }

    @Test
    fun onlyPrivateMiddleLinesOfQuotedVoiceFieldsFailTheScan() {
        val report = work.newFolder("build", "reports", "titles", "fixture").resolve("voice-brief.csv")
        val header = "\"asset\",\"episode\",\"speaker\",\"seconds\",\"transcript\",\"direction\",\"warning\"\n"
        val row = "\"asset\",\"one\",\"actor\",\"short\",\"First\n$PUBLIC\nLast\",\"First\n$PRIVATE\nLast\",\"\""
        report.writeText(header + row)
        for (entry in listOf("assets/menu", "base/assets/menu")) {
            verify(entry, PUBLIC.encodeToByteArray(), SUCCESS, "passed")
            verify(entry, PRIVATE.encodeToByteArray(), CONTENT_ERROR, "$entry byte 0")
        }
        report.appendText("\n\"truncated\"")
        verify("assets/menu", PUBLIC.encodeToByteArray(), CONTENT_ERROR, "assets/menu byte 0")
    }

    @Test
    fun aTruncatedRowCannotShiftTheFollowingDirectionIntoAPublicColumn() {
        val report = work.newFolder("docs").resolve("voice-brief.csv")
        val header = "\"transcript\",\"direction\"\n"
        for (broken in listOf("\"truncated\"", "\"unfinished")) {
            report.writeText(header + "$broken\n\"$PUBLIC\",\"$PRIVATE\"")
            verify("assets/index", PRIVATE.encodeToByteArray(), CONTENT_ERROR, "assets/index byte 0")
        }
    }

    @Test
    fun trailingCharactersCannotHideAQuotedDirection() {
        val report = work.newFolder("docs").resolve("voice-brief.csv")
        for (tail in listOf(" ", "extra")) {
            report.writeText("\"transcript\",\"direction\"\n\"$PUBLIC\",\"$PRIVATE\"$tail")
            verify("assets/index", PRIVATE.encodeToByteArray(), CONTENT_ERROR, "assets/index byte 0")
        }
    }

    @Test
    fun escapedLineBreaksCannotHidePrivateRegionLabelsInPacks() {
        val source = work.newFolder("titles", "fixture", "seasons", "s1")
        val label = "The second paragraph\nis for the sculptor"
        val quoted = label.replace("\n", "\\n")
        source.resolve("e1.bind.toml").writeText("[[art.regions]]\nid='area'\nlabel=\"$quoted\"\naltLabel='$PUBLIC'")
        verify("assets/index", pack(label), CONTENT_ERROR, "decoded byte")
        verify("assets/index", pack(PUBLIC), SUCCESS, "passed")
    }

    private fun verify(
        name: String,
        data: ByteArray,
        expected: Int,
        location: String,
    ) {
        val bundle = work.newFile()
        ZipOutputStream(bundle.outputStream()).use {
            it.putNextEntry(ZipEntry(name))
            it.write(data)
            it.closeEntry()
        }
        val bytes = ByteArrayOutputStream()
        val result = runCli(arrayOf("scan-bundle", bundle.name), work.root.toPath(), PrintStream(bytes))
        val report = bytes.toString(Charsets.UTF_8)
        assertEquals(expected, result)
        assertTrue(report.contains(location))
        assertFalse(report.contains(REVIEW_SENTINEL, ignoreCase = true))
        assertFalse(report.contains(PRIVATE, ignoreCase = true))
    }

    private fun pack(text: String): ByteArray {
        val head = PackHeader(TitleId("fixture"), SeasonId("s1"), FIRST, "Demo", StoryDate(YEAR, FIRST, FIRST), "")
        return PackCodec.V1.encode(EpisodePack(head, listOf(Op.Lock(text, true))))
    }

    private class UnsafeOption(
        val index: Int,
        val label: String,
        val tried: Boolean,
        val correct: Boolean,
    )

    private companion object {
        const val REVIEW_SENTINEL = "Private explanation for the lower shelf"
        const val PRIVATE = "The second paragraph is for the sculptor"
        const val PUBLIC = "A closed envelope resting on a shelf"
        const val YEAR = 2026
        const val FIRST = 1
    }
}
