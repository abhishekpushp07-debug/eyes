package studio.script.compiler.assets

import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import studio.script.compiler.report.AssetsLedger
import java.security.MessageDigest
import java.util.HexFormat
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.report.AssetsLedger.Image
import studio.script.compiler.report.verifyManifestRelease

/** Fixed-width image column. The parent asset index owns paths, order and block integrity. */
internal object PreviewIndex {
    private const val RECORD = 32

    data class Entry(val width: Int, val height: Int, val preview: ByteArray)

    data class Pixels(val width: Int, val height: Int, val rgba: IntArray)

    // Freeze the parent order before walking lazy pack data. Never collapse duplicate paths.
    fun compileRelease(
        buildDir: Path,
        stage: Path,
        images: List<Image>,
        manifest: AssetManifest,
        assets: Map<String, String>,
        decodedImages: Sequence<Map<String, *>>,
        expectedLock: String?,
        decode: (ByteArray) -> Pixels,
    ): ByteArray {
        val rows = images.toList()
        val measured = manifest.copy(files = manifest.files.toList())
        require(AssetsLedger.verifyManifestRelease(
            buildDir, stage, rows, measured, assets.toMap(), decodedImages, expectedLock,
        )) { "Invalid release image ledger" }
        val entries = measured.files.map { it.path to it.sha256 }
        return encodeManifest(entries, rows, { image ->
            Files.newInputStream(stage.resolve(image.path)).use { it.readNBytes(image.size.toInt() + 1) }
        }, decode)
    }

    // Use the complete, release-verified manifest in final path order, before collapsing equal asset IDs.
    fun encodeManifest(
        manifest: List<Pair<String, String>>,
        images: List<Image>,
        readBytes: (Image) -> ByteArray,
        decode: (ByteArray) -> Pixels,
    ): ByteArray {
        val companions = images.filter { it.depth }.mapTo(mutableSetOf()) {
            it.path.removeSuffix(".webp") + ".depth.webp"
        }
        val parent = manifest.filter { (path, _) ->
            path.endsWith(".webp", ignoreCase = true) && !companions.remove(path)
        }
        require(companions.isEmpty()) { "Missing preview depth companion" }
        return encodeVerified(parent, images, readBytes, decode)
    }

    // Decode the exact bytes checked here, even when the staged file is replaced after intake.
    fun encodeVerified(
        parent: List<Pair<String, String>>,
        images: List<Image>,
        readBytes: (Image) -> ByteArray,
        decode: (ByteArray) -> Pixels,
    ): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        return encodeInOrder(parent, images) { image ->
            val bytes = readBytes(image)
            require(bytes.size.toLong() == image.size &&
                HexFormat.of().formatHex(digest.digest(bytes)).equals(image.sha256, ignoreCase = true)) { "Changed preview bytes" }
            val pixels = decode(bytes)
            require(pixels.width == image.width && pixels.height == image.height) { "Changed preview dimensions" }
            pixels.rgba
        }
    }

    // Bind independent image rows to final image ordinals before reading any pixels.
    fun encodeInOrder(
        parent: List<Pair<String, String>>,
        images: List<Image>,
        readPixels: (Image) -> IntArray,
    ): ByteArray {
        require(parent.size == images.size)
        val byPath = images.associateByTo(mutableMapOf()) { it.path }
        val ordered = parent.map { (path, digest) ->
            val image = requireNotNull(byPath.remove(path)) { "Missing or repeated preview path" }
            require(digest == image.sha256) { "Stale preview source" }
            image
        }
        return encode(ordered, readPixels)
    }

    // Compile from the same verified images as the provenance report, in parent index order.
    fun encode(images: List<Image>, readPixels: (Image) -> IntArray): ByteArray {
        val rows = images.toList()
        require(rows.size <= Int.MAX_VALUE / RECORD)
        val paths = mutableSetOf<String>()
        for (image in rows) {
            require(image.path.isNotBlank() && paths.add(image.path))
            require(image.width in 1..2048 && image.height in 1..2048)
        }
        val out = ByteBuffer.allocate(rows.size * RECORD)
        for (image in rows) {
            out.putShort(image.width.toShort())
            out.putShort(image.height.toShort())
            out.put(MicroPreview.encode(readPixels(image), image.width, image.height))
        }
        return out.array()
    }

    // The count comes from the parent. Only the requested preview is copied.
    fun read(bytes: ByteArray, count: Int, ordinal: Int): Entry? =
        readBlock(bytes, 0, bytes.size, count, ordinal)

    fun readBlock(bytes: ByteArray, offset: Int, length: Int, count: Int, ordinal: Int): Entry? {
        if (offset < 0 || length < 0 || offset > bytes.size - length) return null
        if (count.toLong() * RECORD != length.toLong() || ordinal !in 0 until count) return null
        val row = ByteBuffer.wrap(bytes, offset + ordinal * RECORD, RECORD)
        val width = row.short.toInt()
        val height = row.short.toInt()
        if (width !in 1..2048 || height !in 1..2048) return null
        return Entry(width, height, ByteArray(row.remaining()).also { row.get(it) })
    }
}
