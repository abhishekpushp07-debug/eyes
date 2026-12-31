package studio.script.compiler.assets

import java.nio.file.Files
import java.security.MessageDigest
import java.util.HexFormat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.report.AssetsLedger.Image

class PreviewIndexTest {
    private val first = Image("z", "slot", 9L, 1, 2, "0".repeat(64), true, false, false)
    private val second = first.copy(path = "a", width = 2, height = 1)
    private val rows = listOf(first, second)

    @Test fun exactGrowthAndRandomAccessInManifestOrder() {
        for (size in listOf(0, 1, 2, 500)) {
            val images = List(size) { first.copy(path = "asset-$it") }
            check(PreviewIndex.encode(images) { intArrayOf(-1, -1) }.size == 32 * size)
        }
        val bytes = PreviewIndex.encode(rows) { image -> IntArray(2) { if (image == first) -1 else 255 } }
        val b = checkNotNull(PreviewIndex.read(bytes, 2, 1))
        check(b.width == 2 && b.height == 1 && MicroPreview.luminance(b.preview) == 0f)
        val a = checkNotNull(PreviewIndex.read(bytes, 2, 0))
        check(a.width == 1 && a.height == 2 && MicroPreview.luminance(a.preview) == 1f)
        a.preview.fill(0)
        check(MicroPreview.luminance(checkNotNull(PreviewIndex.read(bytes, 2, 0)).preview) == 1f)
    }

    @Test fun noBuildMetadataInImageColumn() {
        val changed = rows.map { it.copy(usage = "private", sha256 = "a".repeat(64), regions = true) }
        fun emit(input: List<Image>) = PreviewIndex.encode(input) { intArrayOf(255, -1) }
        check(emit(rows).contentEquals(emit(changed)))
    }

    @Test fun rejectBadFramingWithoutReadingPastBlock() {
        val bytes = PreviewIndex.encode(rows) { intArrayOf(-1, -1) }
        for (count in listOf(-1, 0, 1, Int.MAX_VALUE, 134217730)) check(PreviewIndex.read(bytes, count, 0) == null)
        for (slot in listOf(-1, 2, Int.MAX_VALUE)) check(PreviewIndex.read(bytes, 2, slot) == null)
        for (size in listOf(63, 65)) check(PreviewIndex.read(bytes.copyOf(size), 2, 0) == null)
        bytes[32] = 9
        check(PreviewIndex.read(bytes, 2, 1) == null)
        check(PreviewIndex.read(bytes, 2, 0) != null)
    }

    @Test fun rejectAmbiguousRowsBeforeDecoding() {
        for (bad in listOf(first, second.copy(width = 0), second.copy(height = 2049))) {
            val error = runCatching { PreviewIndex.encode(listOf(first, bad)) { error("early read") } }
            check(error.exceptionOrNull() is IllegalArgumentException)
        }
        check(runCatching { PreviewIndex.encode(rows) { intArrayOf(255) } }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test fun bindPathAndDigestBeforeReadingPixels() {
        val parent = rows.map { it.path to it.sha256 }
        val visited = mutableListOf<String>()
        val pixels = { image: Image ->
            visited.add(image.path)
            intArrayOf(-1, -1)
        }
        val badOrders = listOf(
            parent.take(1), listOf(parent.last(), parent.last()),
            parent.take(1) + ("a" to "1".repeat(64)), parent.take(1) + ("c" to first.sha256),
        )
        for (bad in badOrders) {
            val failure = runCatching { PreviewIndex.encodeInOrder(bad, rows, pixels) }
            check(failure.exceptionOrNull() is IllegalArgumentException && visited.isEmpty())
        }
        PreviewIndex.encodeInOrder(parent, rows.reversed(), pixels)
        check(visited == listOf("z", "a"))
    }

    @Test fun readOnlyTheDeclaredSliceOfALargerPack() {
        val column = PreviewIndex.encode(rows) { intArrayOf(-1, -1) }
        val pack = ByteArray(7) + column + ByteArray(8)
        check(PreviewIndex.readBlock(pack, 7, 64, 2, 1)?.width == 2)
        for (offset in listOf(-1, 16, Int.MAX_VALUE)) {
            check(PreviewIndex.readBlock(pack, offset, 64, 2, 0) == null)
        }
        for (length in listOf(-1, 63, 65, Int.MAX_VALUE)) {
            check(PreviewIndex.readBlock(pack, 7, length, 2, 0) == null)
        }
    }

    @Test fun sameLengthReplacementCannotChangeThePreviewAfterIntake() {
        val bytes = byteArrayOf(1)
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        val image = first.copy(size = 1, sha256 = java.util.HexFormat.of().formatHex(digest))
        val parent = listOf(image.path to image.sha256)
        var reads = 0
        fun build() = PreviewIndex.encodeVerified(parent, listOf(image), { bytes.copyOf() }) { source ->
            reads++
            check(source.contentEquals(byteArrayOf(1)))
            PreviewIndex.Pixels(1, 2, intArrayOf(-1, -1))
        }
        val entry = checkNotNull(PreviewIndex.read(build(), 1, 0))
        check(MicroPreview.luminance(entry.preview) == 1f && reads == 1)
        bytes[0] = 2
        check(runCatching { build() }.exceptionOrNull() is IllegalArgumentException)
        check(reads == 1)
    }

    @Test fun equalAreaDoesNotProveOrientationAndWrongSizeSkipsDecode() {
        val bytes = byteArrayOf(3, 4)
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        val image = first.copy(size = 2, sha256 = java.util.HexFormat.of().formatHex(digest))
        val parent = listOf(image.path to image.sha256)
        var calls = 0
        for (row in listOf(image.copy(size = 1), image)) {
            val result = runCatching {
                PreviewIndex.encodeVerified(parent, listOf(row), { bytes }) {
                    calls++
                    PreviewIndex.Pixels(2, 1, intArrayOf(-1, 255))
                }
            }
            check(result.exceptionOrNull() is IllegalArgumentException)
            check(calls == if (row == image) 1 else 0)
        }
    }

    @Test fun uppercaseLedgerDigestStillIdentifiesTheSameBytes() {
        val bytes = byteArrayOf(1)
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        val image = first.copy(size = 1, sha256 = java.util.HexFormat.of().withUpperCase().formatHex(hash))
        val parent = listOf(image.path to image.sha256)
        val column = PreviewIndex.encodeVerified(parent, listOf(image), { bytes }) {
            PreviewIndex.Pixels(1, 2, intArrayOf(-1, -1))
        }
        check(PreviewIndex.read(column, 1, 0)?.height == 2)
    }

    @Test fun manifestKeepsEveryAliasButSkipsOnlyDeclaredDepth() {
        val bytes = byteArrayOf(7)
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        val a = first.copy(path = "assets/img/e1/a.webp", size = 1, sha256 = java.util.HexFormat.of().formatHex(hash))
        val b = a.copy(path = "assets/img/e2/a.webp", depth = true)
        val depth = "assets/img/e2/a.depth.webp" to second.sha256
        val parent = listOf(b.path to b.sha256, depth, "assets/mix.ogg" to a.sha256, a.path to a.sha256)
        val seen = mutableListOf<String>()
        fun build(entries: List<Pair<String, String>>) = PreviewIndex.encodeManifest(entries, listOf(a, b), {
            seen.add(it.path)
            bytes
        }) { PreviewIndex.Pixels(1, 2, intArrayOf(-1, -1)) }
        check(build(parent).size == 64 && seen == listOf(b.path, a.path))
        seen.clear()
        for (bad in listOf(parent - depth, parent + depth, parent.dropLast(1), parent + parent.first(),
            parent + ("assets/doc/a.WeBp" to a.sha256), parent + ("assets/img/e1/a.depth.webp" to a.sha256))) {
            check(runCatching { build(bad) }.exceptionOrNull() is IllegalArgumentException)
            check(seen.isEmpty())
        }
    }

    @get:Rule val temp = TemporaryFolder()

    @Test fun compileKeepsVerifiedRowsWhenThePackReaderReusesCollections() {
        val stage = temp.root.toPath()
        val path = "assets/img/e1/a.webp"
        val bytes = byteArrayOf(7)
        val sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
        val file = stage.resolve(path)
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
        val sidecar = stage.resolve("provenance/img/e1/a.asset.toml")
        Files.createDirectories(sidecar.parent)
        Files.writeString(sidecar, """
            source = "illustrated"
            maker = "test"
            licence = "fixture"
            date = "2026-01-01"
            input_sha256 = "$sha"
            output_sha256 = "$sha"
        """.trimIndent())
        val other = "assets/img/e1/b.webp"
        val otherBytes = byteArrayOf(8)
        val otherSha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(otherBytes))
        Files.write(stage.resolve(other), otherBytes)
        Files.writeString(sidecar.resolveSibling("b.asset.toml"), Files.readString(sidecar).replace(sha, otherSha))
        val files = mutableListOf(
            AssetFile(path, "image", 1L, sha, AssetFacts(1, 2)),
            AssetFile(other, "image", 1L, otherSha, AssetFacts(2, 1)),
        )
        val manifest = AssetManifest(files, emptySet(), emptyList())
        val rows = mutableListOf(
            second.copy(path = other, size = 1, sha256 = otherSha),
            first.copy(path = path, size = 1, sha256 = sha),
        )
        val assets = mutableMapOf("a" to sha, "b" to otherSha)
        val decoded = sequence {
            rows.clear()
            files.reverse()
            assets.clear()
            yield(mapOf("path" to path))
            yield(mapOf("path" to other))
        }
        var calls = 0
        val column = PreviewIndex.compileRelease(stage.resolve("build"), stage, rows, manifest, assets, decoded, null) {
            calls++
            when {
                it.contentEquals(bytes) -> PreviewIndex.Pixels(1, 2, intArrayOf(-1, -1))
                it.contentEquals(otherBytes) -> PreviewIndex.Pixels(2, 1, intArrayOf(-1, -1))
                else -> error("unexpected bytes")
            }
        }
        check(calls == 2)
        check(PreviewIndex.read(column, 2, 0)?.height == 2)
        check(PreviewIndex.read(column, 2, 1)?.height == 1)
    }

    @Test fun repeatedManifestPathFailsBeforePackTraversal() {
        val stage = temp.root.toPath()
        val row = AssetFile("assets/mix.ogg", "voice", 1L, first.sha256, AssetFacts())
        val manifest = AssetManifest(listOf(row, row), emptySet(), emptyList())
        val result = runCatching {
            PreviewIndex.compileRelease(stage, stage, emptyList(), manifest, mapOf("mix" to row.sha256),
                sequence<Map<String, *>> { error("unexpected traversal") }, null) { error("unexpected decode") }
        }
        check(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test fun anOmittedAssetErrorStopsEvenAnEmptyPreviewBeforeTraversal() {
        val stage = temp.root.toPath()
        val error = Problem(ProblemCode.ASSET_INVALID, Severity.ERROR, "Invalid header")
        val manifest = AssetManifest(emptyList(), emptySet(), listOf(error))
        val result = runCatching {
            PreviewIndex.compileRelease(stage, stage, emptyList(), manifest, emptyMap(),
                sequence<Map<String, *>> { error("unexpected traversal") }, null) { error("unexpected decode") }
        }
        check(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test fun verifiedDepthContributesNoExtraPreviewAndCannotSupplyColourPixels() {
        val stage = temp.root.toPath()
        fun file(name: String, kind: String, side: Int): AssetFile {
            val path = "assets/img/e1/$name.webp"
            Files.createDirectories(stage.resolve(path).parent)
            val bytes = byteArrayOf(side.toByte())
            Files.write(stage.resolve(path), bytes)
            val digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
            return AssetFile(path, kind, 1L, digest, AssetFacts(side, side))
        }
        val photo = file("a", "image", 2)
        val depth = file("a.depth", "depth", 1)
        val credit = stage.resolve("provenance/img/e1/a.asset.toml")
        Files.createDirectories(credit.parent)
        Files.writeString(credit, """
            source = "stock"
            maker = "test"
            licence = "fixture"
            date = "2026-01-01"
            input_sha256 = "${photo.sha256}"
            output_sha256 = "${photo.sha256}"
        """.trimIndent())
        val image = first.copy(path = photo.path, size = 1, width = 2, sha256 = photo.sha256, depth = true)
        var calls = 0
        fun build(side: AssetFile): ByteArray {
            val manifest = AssetManifest(listOf(side, photo), emptySet(), emptyList())
            val assets = manifest.files.associate { it.id to it.sha256 }
            return PreviewIndex.compileRelease(stage, stage, listOf(image), manifest, assets,
                sequenceOf(mapOf("path" to photo.path)), null) {
                calls++
                check(it.contentEquals(byteArrayOf(2)))
                PreviewIndex.Pixels(2, 2, IntArray(4) { -1 })
            }
        }
        check(runCatching { build(depth.copy(facts = AssetFacts(2, 1))) }.exceptionOrNull() is IllegalArgumentException)
        check(calls == 0)
        val bytes = build(depth)
        check(bytes.size == 32 && calls == 1)
        check(PreviewIndex.read(bytes, 1, 0)?.width == 2)
    }
}
