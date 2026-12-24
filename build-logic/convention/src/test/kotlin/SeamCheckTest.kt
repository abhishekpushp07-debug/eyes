import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files

internal class SeamCheckTest {
    @get:Rule val folder = TemporaryFolder()
    private val name = "selector"

    @Test
    fun identifiesTypeDriftWithoutPrintingContents() {
        val before = folder.newFile()
        val after = folder.newFile()
        before.writeText("select(): View\n")
        after.writeText("select(): View\r\n")
        val input = SeamEvidence(name, before, after)
        assertTrue(SeamCheck.differences(setOf(name), listOf(input)).isEmpty())
        after.writeText("select(): Changed\n")
        assertEquals(listOf("selector changed at line 1"), SeamCheck.differences(setOf(name), listOf(input)))
    }

    @Test
    fun rejectMissingEmptyDuplicateAndSelfComparisons() {
        val a = folder.newFile()
        val b = folder.newFile()
        val pair = SeamEvidence(name, a, b)
        for (case in listOf(emptyList(), listOf(pair), listOf(pair, pair), listOf(pair.copy(current = a)))) {
            assertTrue(SeamCheck.differences(setOf(name), case).isNotEmpty())
        }
    }

    @Test
    fun independentFilesAreRequiredAndBothTailDirectionsAreChecked() {
        val before = folder.newFile()
        val after = folder.newFile()
        before.writeText("v1\n")
        after.writeText("v1\nadded\n")
        val alias = Files.createLink(folder.root.resolve("alias").toPath(), before.toPath()).toFile()
        val linked = SeamEvidence(name, before, alias)
        assertEquals(
            listOf("selector needs an independent output"),
            SeamCheck.differences(setOf(name), listOf(linked)),
        )
        for (pair in listOf(SeamEvidence(name, before, after), SeamEvidence(name, after, before))) {
            assertEquals(listOf("selector changed at line 2"), SeamCheck.differences(setOf(name), listOf(pair)))
        }
    }
}
