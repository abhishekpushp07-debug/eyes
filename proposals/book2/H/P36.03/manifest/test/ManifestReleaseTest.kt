package studio.script.compiler.report

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import java.nio.file.Files
import java.security.MessageDigest
import java.util.HexFormat

class ManifestReleaseTest {
    @get:Rule val temp = TemporaryFolder()
    private val path = "assets/img/e2/sample.webp"

    private fun file(name: String, kind: String, side: Int): AssetFile {
        val bytes = byteArrayOf(side.toByte())
        val target = temp.root.toPath().resolve(name)
        Files.createDirectories(target.parent)
        Files.write(target, bytes)
        val hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
        return AssetFile(name, kind, bytes.size.toLong(), hash, AssetFacts(side, side))
    }

    private fun verify(
        files: List<AssetFile>,
        image: AssetFile,
        width: Int = 4,
        depth: Boolean = false,
        problems: List<Problem> = emptyList(),
    ): Boolean {
        val root = temp.root.toPath()
        val sidecar = root.resolve("provenance/img/e2/sample.asset.toml")
        Files.createDirectories(sidecar.parent)
        Files.writeString(sidecar, """
            source = "stock"
            maker = "fixture"
            licence = "test"
            date = "2026-01-01"
            input_sha256 = "${image.sha256}"
            output_sha256 = "${image.sha256}"
        """.trimIndent())
        val row = AssetsLedger.Image(image.path, "test", image.size, width, 4, image.sha256, true, false, depth)
        return AssetsLedger.verifyManifestRelease(
            root.resolve("build"), root, listOf(row), AssetManifest(files, emptySet(), problems),
            files.associate { it.id to it.sha256 },
            sequenceOf(mapOf("path" to image.path)).constrainOnce(),
        )
    }

    @Test fun releaseReportsMissingCreditAndChangedBytesAtTheMeasuredPath() {
        val root = temp.root.toPath()
        val image = file(path, "image", 4)
        val row = AssetsLedger.Image(path, "test", image.size, 4, 4, image.sha256, true, false, false)
        val diagnostics = mutableListOf<Problem>()
        fun accepts() = AssetsLedger.verifyManifestRelease(
            root.resolve("build"), root, listOf(row), AssetManifest(listOf(image), emptySet(), emptyList()),
            mapOf(image.id to image.sha256), sequenceOf(mapOf("path" to path)), report = diagnostics::add,
        )
        fun rejects(issue: String) {
            diagnostics.clear()
            check(!accepts())
            val problem = diagnostics.single()
            check(problem.severity == Severity.ERROR && problem.code == ProblemCode.ASSET_INVALID)
            check(problem.message == issue && problem.ref?.file == path)
        }
        rejects("ASSET_PROVENANCE_MISSING")
        check(verify(listOf(image), image))
        diagnostics.clear()
        check(accepts() && diagnostics.isEmpty())
        Files.write(root.resolve(path), byteArrayOf(5))
        rejects("ASSET_CHECKSUM_MISMATCH")
    }

    @Test fun walkerNamesOutsideIntakeFailWithoutThrowing() {
        for (name in listOf("assets/img/e02/sample.webp", "assets/img/e2/Sample.webp")) {
            val image = file(name, "image", 4)
            check(!verify(listOf(image), image))
            check(!Files.exists(temp.root.toPath().resolve("build/assets-ledger.csv")))
        }
        val valid = file(path, "image", 4)
        check(verify(listOf(valid), valid))
    }

    @Test fun rejectedSiblingMustNotDisappearFromTheReleaseDecision() {
        val image = file(path, "image", 4)
        val warning = Problem(ProblemCode.ASSET_UNUSED, Severity.WARNING, "Unused image")
        val error = Problem(ProblemCode.ASSET_INVALID, Severity.ERROR, "Unreadable sibling")
        check(!verify(listOf(image), image, problems = listOf(warning, error)))
        check(!Files.exists(temp.root.toPath().resolve("build/assets-ledger.csv")))
        check(verify(listOf(image), image, problems = listOf(warning)))
    }

    @Test fun matchingDigestCannotValidateStaleDimensions() {
        val image = file(path, "image", 4)
        check(verify(listOf(image), image))
        check(!verify(listOf(image), image, width = 3))
    }

    @Test fun duplicatePathsMustNotCollapseBeforeVerification() {
        val image = file(path, "image", 4)
        check(!verify(listOf(image, image), image))
    }

    @Test fun companionFactsComeFromTheSameManifest() {
        val image = file(path, "image", 4)
        val depth = file("assets/img/e2/sample.depth.webp", "depth", 2)
        fun accepts(other: AssetFile) = verify(listOf(other, image), image, depth = true)
        check(accepts(depth))
        check(!accepts(depth.copy(kind = "image")))
        check(!accepts(depth.copy(facts = AssetFacts(2, 1))))
        check(!accepts(depth.copy(path = "assets/img/e3/sample.depth.webp")))
        check(!verify(listOf(image, depth), image))
    }
}
