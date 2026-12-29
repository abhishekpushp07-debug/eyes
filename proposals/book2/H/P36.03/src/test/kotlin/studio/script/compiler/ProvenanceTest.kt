package studio.script.compiler

import org.junit.Test
import studio.script.compiler.assets.Provenance
import studio.script.compiler.assets.Provenance.Issue
import studio.script.compiler.report.AssetsLedger
import java.nio.file.Files
import java.security.MessageDigest
import java.util.HexFormat

class ProvenanceTest {
    private fun hash(value: Byte) =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(byteArrayOf(value)))
    private val fields = mapOf(
        "source" to "stock", "maker" to "A, \"B\"", "licence" to "=test",
        "date" to "2026-01-01", "input_sha256" to hash(0), "output_sha256" to hash(1),
    )

    @Test fun missingIsOnlyAWarningDuringDevelopment() {
        for (release in listOf(false, true)) {
            check(Provenance.check(hash(1), null, release) == Provenance.Finding(Issue.ASSET_PROVENANCE_MISSING, release))
        }
    }

    @Test fun editedBytesAndIncompleteGeneratedOriginsAreFatal() {
        check(Provenance.check(hash(1), fields, true) == null)
        check(Provenance.check(hash(2), fields, true) == Provenance.Finding(Issue.ASSET_CHECKSUM_MISMATCH, true))
        val generated = fields + ("source" to "generated")
        check(Provenance.check(hash(1), generated, true)?.issue == Issue.ASSET_PROVENANCE_INVALID)
        check(Provenance.check(hash(1), generated + mapOf("tool" to "x", "model" to "y"), true) == null)
    }

    @Test fun scanShortKeysWithoutInspectingPlayerText() {
        check(!Provenance.forbiddenKey(sequenceOf("width", "height", "path")))
        fields.keys.forEach { check(Provenance.forbiddenKey(sequenceOf("path", it))) }
    }

    @Test fun ledgerReportsAllProblemsAndEscapesCells() {
        val dir = Files.createTempDirectory("asset-report")
        val csv = dir.resolve("assets-ledger.csv")
        try {
            val image = AssetsLedger.Image("a", "fixture", 1, 1, 1, hash(2), true, false, false)
            val findings = AssetsLedger.write(dir, listOf(image.copy(path = "b"), image), true) {
                if (it == "a") fields else null
            }
            check(findings.getValue("a").issue == Issue.ASSET_CHECKSUM_MISMATCH)
            check(findings.getValue("b").issue == Issue.ASSET_PROVENANCE_MISSING)
            check(findings.values.all { it.fatal })
            val lines = Files.readAllLines(csv)
            check(lines.size == 3 && lines[1].startsWith("\"a\","))
            check("\"A, \"\"B\"\"\",\"'=test\"" in lines[1] && hash(2) in lines[1])
        } finally {
            Files.deleteIfExists(csv)
            Files.delete(dir)
        }
    }
}
