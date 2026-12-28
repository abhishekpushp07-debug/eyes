package studio.script.cli

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import org.junit.Assert.assertEquals
import org.junit.Test
import studio.script.cli.SpoilerScanII.Inputs
import studio.script.cli.SpoilerScanII.Surface
import studio.script.cli.SpoilerScanII.Target

class SpoilerScanIITest {
    private val episodes = mapOf(
        1 to "unit alpha beta",
        2 to "beta gamma",
        3 to "gamma delta",
        4 to "alpha beta gamma",
        5 to "beta gamma delta",
        6 to "shared unit",
    )

    private fun inputs(
        plan: String = "SQX\nsqx\nshared unit\nalpha beta gamma delta",
        shipped: Map<Int, String> = episodes,
        art: List<String> = listOf("draw sample grid"),
    ) = Inputs(plan, shipped, listOf("hold sample frame"), art, listOf("key_91"), listOf("draft.aux"))

    private val pack = Target(Surface.PACK, "packs/b/entry")
    private val doc = Target(Surface.DOC, "docs/sub/page.md")
    private val inventory = listOf(
        Target(Surface.BUNDLE, "base/entry"),
        Target(Surface.PACK, "packs/a/entry"),
        pack,
        Target(Surface.TABLE, "tables/en/a"),
        Target(Surface.TABLE, "tables/en/b"),
        Target(Surface.TABLE, "tables/hi/b"),
        doc,
        Target(Surface.SCHEMA, "collector/schema"),
        Target(Surface.TRACKED, "src/entry"),
    )
    private val clean = inventory.map { it to "shared unit, alpha beta gamma, sqxl" }

    private fun checkScan(
        status: String,
        rows: List<Pair<Target, String>> = clean,
        source: Inputs = inputs(),
        expected: Set<Target> = inventory.toSet(),
        count: Int = 2,
        root: String = "sample/private",
    ) {
        val bytes = ByteArrayOutputStream()
        val passed = PrintStream(bytes, true, Charsets.UTF_8).use {
            SpoilerScanII.scan(source, root, expected, rows, it)
        }
        assertEquals(status == "clear", passed)
        assertEquals("terms=$count result=$status", bytes.toString(Charsets.UTF_8).trimEnd())
    }

    private fun inject(where: Target, value: String) =
        clean.map { (target, text) -> target to if (target == where) "payload $value end" else text }

    @Test fun sharedTermsAndLongerWordsPassInEitherOrder() {
        checkScan("clear")
        checkScan("clear", clean.reversed())
        checkScan("clear", source = inputs(plan = "shared unit"), count = 0)
    }

    @Test fun oneEmbeddedArtNoteInTheSecondPackFails() {
        checkScan("blocked", inject(pack, "dRaw\t Sample\nGRID"))
    }

    @Test fun documentWithShortPrivateNameFailsWithCountOnly() {
        checkScan("blocked", inject(doc, "ＳＱＸ"))
    }

    @Test fun uniquePhraseFailsEvenWhenBothOverlappingTriplesShip() {
        checkScan("blocked", inject(doc, "alpha-beta\ngamma DELTA"))
        checkScan("clear", source = inputs(shipped = episodes + (6 to "shared unit alpha beta gamma delta")), count = 1)
    }

    @Test fun noMatchingAcrossEpisodeBoundaries() {
        checkScan("blocked", inject(doc, "delta alpha"), inputs(plan = "delta alpha"), count = 1)
    }

    @Test fun everySurfaceAndEveryLanguageParticipates() {
        for (target in inventory) {
            checkScan("blocked", inject(target, "hold\u00A0sample frame"))
            checkScan("blocked", inject(target, "SQX"))
        }
    }

    @Test fun shortKeysAndBuilderNamesAreIndependentOfShippedWords() {
        checkScan("blocked", inject(doc, "KEY_91"))
        checkScan("blocked", inject(pack, "assets/draft.aux"))
    }

    @Test fun combiningMarksNormalizeEvenAfterInvisibleFormatting() {
        checkScan("blocked", inject(doc, "Cafe\u0301"), inputs(plan = "CAFÉ"), count = 1)
        checkScan("blocked", inject(doc, "Cafe\u200D\u0301"), inputs(plan = "CAFÉ"), count = 1)
    }

    @Test fun matchingPathIsNeverPrinted() {
        for (path in listOf("public/draft.aux", "docs/sqx.md")) {
            val entry = Target(Surface.TRACKED, path)
            checkScan("blocked", clean + (entry to "sample"), expected = inventory.toSet() + entry)
        }
    }

    @Test fun privateExceptionIsExactAndNeverAppliesToAPack() {
        fun at(surface: Surface, path: String, status: String) {
            val entry = Target(surface, path)
            checkScan(status, clean + (entry to "sqx"), expected = inventory.toSet() + entry)
        }
        at(Surface.TRACKED, "sample/private/data", "clear")
        at(Surface.TRACKED, "sample/private-copy/data", "blocked")
        at(Surface.TRACKED, "sample/private/../public/data", "incomplete")
        at(Surface.PACK, "sample/private/data", "blocked")
    }

    @Test fun missingDuplicateUnknownOrEmptyInventoryCannotPass() {
        for (row in clean) checkScan("incomplete", clean - row)
        checkScan("incomplete", clean + clean.first())
        checkScan("incomplete", clean + (Target(Surface.PACK, "other") to "sample"))
        checkScan("incomplete", clean.drop(1), expected = inventory.drop(1).toSet())
        checkScan("incomplete", clean.drop(1) + (inventory.first() to " "))
        checkScan("incomplete", emptyList(), expected = emptySet())
    }

    @Test fun incompleteInputsCannotTurnIntoAnEmptyDictionaryPass() {
        checkScan("incomplete", source = inputs(plan = " ... "), count = 0)
        checkScan("incomplete", source = inputs(shipped = episodes - 6), count = 0)
        checkScan("incomplete", source = inputs(shipped = episodes + (6 to "")), count = 0)
        checkScan("incomplete", source = inputs(art = emptyList()), count = 0)
        checkScan("incomplete", source = inputs(art = listOf("\u200B")), count = 0)
        checkScan("incomplete", root = "", count = 0)
    }
}
