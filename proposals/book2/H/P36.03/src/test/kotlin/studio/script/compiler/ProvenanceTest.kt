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

    @get:org.junit.Rule val temp = org.junit.rules.TemporaryFolder()
    private val path = "assets/img/e2/a-b_2.webp"
    private val intake = """
        source = "stock"
        maker = "A, \"B\""
        licence = "=test"
        date = "2024-02-29"
        input_sha256 = "${hash(0)}"
        output_sha256 = "${hash(1)}"
    """.trimIndent()

    private fun stage(text: String) {
        val file = temp.root.toPath().resolve("provenance/img/e2/a-b_2.asset.toml")
        Files.createDirectories(file.parent)
        Files.writeString(file, text)
    }

    @Test fun reservedImageIdsAreFatalEvenWithValidOrMissingSidecars() {
        val root = temp.root.toPath()
        for (id in fields.keys + setOf("tool", "model", "lock_sha256")) {
            val image = path.replace("a-b_2", id)
            val file = root.resolve("provenance/img/e2/$id.asset.toml")
            Files.createDirectories(file.parent)
            for (release in listOf(false, true)) {
                if (release) Files.writeString(file, intake)
                val parsed = Provenance.read(root, image)
                check(Provenance.check(hash(1), parsed, release) ==
                    Provenance.Finding(Issue.ASSET_PROVENANCE_INVALID, true)) { image }
            }
            check(Provenance.read(root, path.replace("a-b_2", "$id-alt")) == null)
        }
    }

    @Test fun stagedImageChecksMeasuredHashAndCredit() {
        val root = temp.root.toPath()
        imageBytes(1)
        val image = AssetsLedger.Image(path, "fixture", 1, 1, 1, hash(1), true, false, false)
        fun verify(value: AssetsLedger.Image) = AssetsLedger.writeFromIntake(root.resolve("out"), root, listOf(value), true)
        check(verify(image).getValue(path).issue == Issue.ASSET_PROVENANCE_MISSING)
        stage(intake)
        check(verify(image).isEmpty())
        check(Provenance.read(root, path) == fields + ("date" to "2024-02-29"))
        check(verify(image.copy(sha256 = hash(2))).getValue(path).issue == Issue.ASSET_CHECKSUM_MISMATCH)
    }

    @Test fun malformedIntakeCannotDowngradeToMissingWarning() {
        for (bad in listOf(
            intake + "\nsource = \"stock\"",
            intake.replace("2024", "2023"),
            intake.replace("2024", "0000"),
            intake.replace("stock", "stock\" #"),
            intake.replace("=test", "\\x01"),
            intake.replace("=test", "\\u123"),
            intake.replace("=test", "x\"y"),
            intake + "\nmodel = \"",
        )) {
            stage(bad)
            val parsed = Provenance.read(temp.root.toPath(), path)
            check(Provenance.check(hash(1), parsed, false) == Provenance.Finding(Issue.ASSET_PROVENANCE_INVALID, true))
        }
    }

    @Test fun escapedTextAndExactLookup() {
        stage(intake.replace("=test", """α\\n\n\t\u0001"""))
        val root = temp.root.toPath()
        check(Provenance.read(root, path)?.get("licence") == "α\\n\n\t\u0001")
        check(Provenance.read(root, path.replace("e2", "e3")) == null)
        check(Provenance.read(root, path.replace("e2", "e2/../e2")) == emptyMap<String, String>())
    }

    @Test fun decodedIndexMustMatchEveryMeasuredIdAndDigest() {
        val files = sequenceOf(path to hash(1), "assets/audio/a.ogg" to hash(2))
        val packed = mapOf("a-b_2" to hash(1), "a" to hash(2))
        check(Provenance.matchesPack(files, packed))
        check(!Provenance.matchesPack(files, packed - "a"))
        check(!Provenance.matchesPack(files, packed + ("a" to hash(0))))
        check(!Provenance.matchesPack(files, packed + ("maker" to hash(0))))
        check(!Provenance.matchesPack(files, packed + ("extra" to hash(0))))
    }

    @Test fun privateFilesAndReservedKeysCannotEnterThroughTheManifest() {
        val names = listOf("a.asset.toml", "assets-ledger.csv") +
            (fields.keys + setOf("tool", "model")).map { "$it.webp" }
        for (name in names) {
            val packed = mapOf(name.substringBeforeLast('.') to hash(1))
            check(!Provenance.matchesPack(sequenceOf("assets/$name" to hash(1)), packed))
        }
    }

    @Test fun matchingAliasesAreAllowedButConflictingDigestsFail() {
        val packed = mapOf("a-b_2" to hash(1))
        fun matches(other: Byte) = Provenance.matchesPack(
            sequenceOf(path to hash(1), "assets/img/e3/a-b_2.webp" to hash(other)), packed,
        )
        check(matches(1))
        check(!matches(2))
    }

    @Test fun lockMustMatchIndependentPinAndStayOutsidePack() {
        val root = temp.root.toPath()
        imageBytes(1)
        val image = AssetsLedger.Image(path, "fixture", 1, 1, 1, hash(1), true, false, false)
        fun verify(pin: String?) =
            AssetsLedger.writeFromIntake(root.resolve("out"), root, listOf(image), true, pin)[path]
        stage(intake)
        check(verify(hash(2))?.fatal == true)
        stage(intake + "\nlock_sha256 = \"${hash(2)}\"")
        check(verify(hash(2)) == null)
        check(verify(hash(3))?.fatal == true)
        check(verify(null)?.fatal == true)
        check(Provenance.forbiddenKey(sequenceOf("lock_sha256")))
        stage(intake + "\nlock_sha256 = \"bad\"")
        check(verify("bad")?.fatal == true)
    }

    private fun imageBytes(value: Byte) {
        val image = temp.root.toPath().resolve(path)
        Files.createDirectories(image.parent)
        Files.write(image, byteArrayOf(value))
    }

    @Test fun editAfterManifestCannotReuseTheEarlierDigest() {
        val root = temp.root.toPath()
        val manifest = AssetsLedger.Image(path, "fixture", 1, 1, 1, hash(1), true, false, false)
        stage(intake)
        imageBytes(2)
        for (release in listOf(false, true)) {
            val findings = AssetsLedger.writeFromIntake(root.resolve("out"), root, listOf(manifest), release)
            check(findings[path] == Provenance.Finding(Issue.ASSET_CHECKSUM_MISMATCH, true))
            check(Files.readString(root.resolve("out/assets-ledger.csv")).trimEnd().endsWith("\"" + hash(2) + "\""))
        }
        stage(intake.replace(hash(1), hash(2)))
        val stale = AssetsLedger.writeFromIntake(root.resolve("out"), root, listOf(manifest), true)
        check(stale[path] == Provenance.Finding(Issue.ASSET_CHECKSUM_MISMATCH, true))
    }

    @Test fun aMissingFieldScanCannotClearAnImageForRelease() {
        val root = temp.root.toPath()
        imageBytes(1)
        stage(intake)
        val image = AssetsLedger.Image(path, "fixture", 1, 1, 1, hash(1), true, false, false)
        fun verify(keys: Sequence<Map<String, *>>) = AssetsLedger.verifyRelease(
            root.resolve("out"), root, listOf(image), mapOf(path to hash(1)), mapOf("a-b_2" to hash(1)), keys,
        )
        check(!verify(emptySequence()))
        check(!verify(sequenceOf(mapOf("maker" to null, "path" to path)).constrainOnce()))
        check(!verify(sequenceOf(emptyMap<String, String>())))
        check(verify(sequenceOf(mapOf("path" to path)).constrainOnce()))
        check(AssetsLedger.verifyRelease(root.resolve("out"), root, emptyList(), emptyMap(), emptyMap(), emptySequence()))
    }

    @Test fun nestedCreditsInALaterObjectCannotHideBehindCleanRootKeys() {
        val root = temp.root.toPath()
        imageBytes(1)
        stage(intake)
        val image = AssetsLedger.Image(path, "fixture", 1, 1, 1, hash(1), true, false, false)
        fun verify(key: String): Boolean {
            var child: Any = mapOf(key to "maker")
            repeat(4096) { child = listOf(child) }
            val objects = sequenceOf(mapOf("path" to path), mapOf("regions" to listOf(null, child)))
            return AssetsLedger.verifyRelease(
                root.resolve("out"), root, listOf(image), mapOf(path to hash(1)), mapOf("a-b_2" to hash(1)),
                objects.constrainOnce(),
            )
        }
        check(verify("label"))
        check(!verify("maker"))
    }

    @Test fun releaseRechecksStageEvenWhenTheDecodedMapStillMatches() {
        val root = temp.root.toPath()
        val image = AssetsLedger.Image(path, "fixture", 1, 1, 1, hash(1), true, false, false)
        val files = mapOf(path to hash(1), "assets/audio/tone.ogg" to hash(2))
        val packed = mapOf("a-b_2" to hash(1), "tone" to hash(2))
        fun verify(decoded: Map<String, String>) =
            AssetsLedger.verifyRelease(root.resolve("out"), root, listOf(image), files, decoded, sequenceOf(mapOf("path" to path)))
        imageBytes(1)
        check(!verify(packed))
        stage(intake)
        check(verify(packed))
        check(!verify(packed - "tone"))
        imageBytes(2)
        stage(intake.replace(hash(1), hash(2)))
        check(Provenance.matchesPack(files.asSequence().map { it.toPair() }, packed))
        check(!verify(packed))
    }

    @Test fun matchingAliasCannotStandInForAnUnreviewedImagePath() {
        val root = temp.root.toPath()
        val image = AssetsLedger.Image(path, "fixture", 1, 1, 1, hash(1), true, false, false)
        val alias = "assets/img/e3/a-b_2.webp"
        val packed = mapOf("a-b_2" to hash(1))
        imageBytes(1)
        stage(intake)
        for (files in listOf(mapOf(alias to hash(1)), mapOf(path to hash(1), alias to hash(1)))) {
            check(Provenance.matchesPack(files.asSequence().map { it.toPair() }, packed))
            check(!AssetsLedger.verifyRelease(root.resolve("out"), root, listOf(image), files, packed, sequenceOf(mapOf("path" to path))))
        }
    }

    @Test fun emptyDepthIsMissingEvenWhenBothIndexesMatch() {
        val root = temp.root.toPath()
        imageBytes(1)
        stage(intake)
        val image = AssetsLedger.Image(path, "fixture", 1, 2, 2, hash(1), true, false, true)
        val depth = path.removeSuffix(".webp") + ".depth.webp"
        val empty = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest())
        Files.createFile(root.resolve(depth))
        check(!AssetsLedger.verifyRelease(
            root.resolve("out"), root, listOf(image), mapOf(path to hash(1), depth to empty),
            mapOf("a-b_2" to hash(1), "a-b_2.depth" to empty), sequenceOf(mapOf("path" to path)),
            depthHeaders = mapOf(depth to AssetsLedger.DepthHeader(1, 1, empty)),
        ))
    }

    @Test fun depthCompanionBelongsToItsExactImageAndStillNeedsAPackedDigest() {
        val root = temp.root.toPath()
        imageBytes(1)
        stage(intake)
        val image = AssetsLedger.Image(path, "fixture", 1, 2, 2, hash(1), true, false, true)
        val depth = path.removeSuffix(".webp") + ".depth.webp"
        val header = AssetsLedger.DepthHeader(1, 1, hash(2))
        val files = mapOf(path to hash(1), depth to hash(2))
        val packed = mapOf("a-b_2" to hash(1), "a-b_2.depth" to hash(2))
        fun verify(
            fact: AssetsLedger.Image = image,
            manifest: Map<String, String> = files,
            decoded: Map<String, String> = packed,
            headers: Map<String, AssetsLedger.DepthHeader> = mapOf(depth to header),
        ) = AssetsLedger.verifyRelease(
            root.resolve("out"), root, listOf(fact), manifest, decoded, sequenceOf(mapOf("path" to path)),
            depthHeaders = headers,
        )

        val companion = root.resolve(depth)
        check(!verify())
        Files.write(companion, byteArrayOf(2))
        check(verify())
        Files.write(companion, byteArrayOf(3))
        check(!verify())
        Files.write(companion, byteArrayOf(2))
        check(verify())
        check(Files.readAllLines(root.resolve("out/assets-ledger.csv")).size == 2)
        check(!verify(image.copy(width = 3)))
        check(!verify(image.copy(height = 4)))
        check(!verify(headers = emptyMap()))
        check(!verify(headers = mapOf(depth.replace("/e2/", "/e3/") to header)))
        check(!verify(headers = mapOf(depth to header.copy(sha256 = hash(3)))))
        check(!verify(headers = mapOf(depth to header.copy(width = Int.MIN_VALUE + 1))))
        check(verify(image.copy(height = 4), headers = mapOf(depth to header.copy(height = 2))))
        check(!verify(image.copy(depth = false)))
        check(!verify(manifest = files - depth, decoded = packed - "a-b_2.depth"))
        check(!verify(manifest = files - depth + (depth.replace("/e2/", "/e3/") to hash(2))))
        check(!verify(decoded = packed - "a-b_2.depth"))
        check(!verify(decoded = packed + ("a-b_2.depth" to hash(1))))
    }

    @Test fun mixedCaseAliasCannotBypassTheIntakeAndSidecarJoin() {
        val root = temp.root.toPath()
        imageBytes(1)
        stage(intake)
        val image = AssetsLedger.Image(path, "fixture", 1, 1, 1, hash(1), true, false, false)
        val packed = mapOf("a-b_2" to hash(1))
        fun verify(files: Map<String, String>) = AssetsLedger.verifyRelease(
            root.resolve("out"), root, listOf(image), files, packed, sequenceOf(mapOf("path" to path)),
        )
        val files = mapOf(path to hash(1))
        check(verify(files))
        for (alias in listOf("assets/img/e3/a-b_2.WEBP", "assets/IMG/e4/a-b_2.webp")) {
            val copy = root.resolve(alias)
            Files.createDirectories(copy.parent)
            Files.copy(root.resolve(path), copy)
            val both = files + (alias to hash(1))
            check(Provenance.matchesPack(both.asSequence().map { it.toPair() }, packed))
            check(!verify(both)) { alias }
        }
    }

    @Test fun misplacedWebpCannotShipWithoutAnyIntakeFacts() {
        val root = temp.root.toPath()
        val misplaced = "assets/doc/cover.webp"
        Files.createDirectories(root.resolve(misplaced).parent)
        Files.write(root.resolve(misplaced), byteArrayOf(1))
        fun verify(file: String) = AssetsLedger.verifyRelease(
            root.resolve("out"), root, emptyList(), mapOf(file to hash(1)),
            mapOf("cover" to hash(1)), emptySequence(),
        )
        check(verify("assets/doc/cover.toml"))
        check(!verify(misplaced))
    }

    @Test fun releaseEnforcesIntakeBoundsEvenWhenBothIndexesAgree() {
        val root = temp.root.toPath()
        fun accepts(size: Int, width: Int, height: Int): Boolean {
            val bytes = ByteArray(size)
            val digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
            imageBytes(1)
            Files.write(root.resolve(path), bytes)
            stage(intake.replace(hash(1), digest))
            val image = AssetsLedger.Image(path, "fixture", size.toLong(), width, height, digest, true, false, false)
            return AssetsLedger.verifyRelease(
                root.resolve("out"), root, listOf(image), mapOf(path to digest), mapOf("a-b_2" to digest),
                sequenceOf(mapOf("path" to path)),
            )
        }
        check(accepts(450_000, 2048, 2048))
        check(!accepts(450_001, 2048, 2048))
        check(!accepts(0, 1, 1))
        check(!accepts(1, 2049, 1))
        check(!accepts(1, 1, 2049))
        check(!accepts(1, 0, 1))
        check(!accepts(1, 1, 0))
    }
}
