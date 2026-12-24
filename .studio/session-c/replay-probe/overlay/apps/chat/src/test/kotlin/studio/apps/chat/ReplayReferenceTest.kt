package studio.apps.chat

import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

// The column positions and limits below are malformed trace test data.
@Suppress("MagicNumber")
class ReplayReferenceTest {
    private val lines = Fixtures.read("engine/build/reports/live07/prefixes.tsv").trimEnd().lines()

    @Test
    fun everyVerifiedPrefixHasItsOwnLookup() {
        val reference = ReplayReference.load()
        lines.forEachIndexed { index, row ->
            reference.verifyPrefix(index + 1, row.split('\t')[2])
        }
        assertTrue(reference.size == lines.size)
        val first = lines.first().split('\t')[1]
        assertFailsWith<IllegalStateException> { reference.verifyPrefix(0, first) }
        assertFailsWith<IllegalStateException> { reference.verifyPrefix(2, first) }
        assertFailsWith<IllegalStateException> { reference.verifyPrefix(lines.size + 1, first) }
    }

    @Test
    fun malformedOrIncompleteEvidenceIsRejected() {
        val first = lines.first()
        val second = lines[1].split('\t')
        val single = listOf(first)
        assertFailsWith<IllegalStateException> { ReplayReference.parse(emptyList()) }
        assertFailsWith<IllegalStateException> { ReplayReference.parse(listOf(first, first)) }
        assertFailsWith<IllegalStateException> { ReplayReference.parse(lines.drop(1)) }
        assertFailsWith<IllegalStateException> { ReplayReference.parse(single + (lines[1] + "\t")) }
        val corrupt = listOf(1 to "x", 2 to first.split('\t')[1], 3 to "0", 4 to "-1", 5 to "4")
        for ((column, replacement) in corrupt) {
            val row = second.toMutableList().also { it[column] = replacement }.joinToString("\t")
            assertFailsWith<IllegalStateException> { ReplayReference.parse(single + row) }
        }
    }

    @Test
    fun supportedPrefixIsNotAcceptedAsUiContract() {
        val reference = ReplayReference.load()
        val actual =
            EpisodeProof(emptyList(), lines.last().split('\t')[1], lines.size, lines.last().split('\t')[3].toInt())
        val failure =
            assertFailsWith<IllegalStateException> {
                reference.compareUi(emptyList(), actual, actions = 0, elapsedMs = 0)
            }
        assertTrue(failure.message == "Short engine run")
    }
}
