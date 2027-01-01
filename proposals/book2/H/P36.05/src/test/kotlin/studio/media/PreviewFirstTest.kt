package studio.media

import org.junit.Test
import studio.media.image.PreviewFirst
import studio.script.compiler.assets.MicroPreview

class PreviewFirstTest {
    private val bytes = MicroPreview.encode(intArrayOf(-1), 1, 1)
    private val loader = PreviewFirst<IntArray>(MicroPreview::decode)

    @Test fun indexedBindingKeepsPhysicalPathsAcrossAliasesAndSnapshotsTheVerifiedColumn() {
        val a = PreviewFirst.Asset("img/e1/a.webp", "a", "image", 2, 2, "a".repeat(64))
        val alias = a.copy(path = "img/e2/a.webp")
        val depth = PreviewFirst.Asset("img/e2/a.depth.webp", "a.depth", "depth", 1, 1, "d".repeat(64))
        val b = PreviewFirst.Asset("img/e2/b.webp", "b", "image", 2, 2, "b".repeat(64))
        val files = mutableListOf(a, depth, alias, b)
        val header = byteArrayOf(0, 2, 0, 2)
        val white = header + bytes
        val column = white + white + header + ByteArray(28)
        val index = PreviewFirst.Index(files, column, 0, column.size)
        val missing = PreviewFirst.Index(files, ByteArray(0), 0, 0)
        val unordered = PreviewFirst.Index(files.reversed(), column, 0, column.size)
        val duplicate = PreviewFirst.Index(listOf(a, a, b), column, 0, column.size)
        files.clear()
        column.fill(0)

        check(loader.bindIndexed(alias, index).frame(0).preview?.get(0) == -1)
        check(loader.bindIndexed(b, index).frame(0).preview?.get(0) == 255)
        check(missing.imageOrdinal(alias.copy()) == 1 && missing.preview(alias) == null)
        for (bad in listOf(alias.copy(id = b.id), alias.copy(sha256 = b.sha256), depth)) {
            check(missing.imageOrdinal(bad) == -1)
            check(loader.bindIndexed(bad, index).frame(0).preview == null)
        }
        for (bad in listOf(unordered, duplicate)) {
            check(bad.imageOrdinal(b) == -1)
            check(loader.bindIndexed(b, bad).frame(0).preview == null)
        }
    }

    @Test fun previewAvailableBeforeWorkerRunsAndSlotNeverResizes() {
        val slot = loader.bind("a", 2048, 1152, bytes)
        val decode = Runnable { check(slot.complete(IntArray(32 * 18), 500)) }
        val first = slot.frame(0)
        val raster = checkNotNull(first.preview)
        check(raster.width == 16 && raster.height == 9 && raster[143] == -1)
        check(first.image == null && slot.frame(499).preview === raster)
        decode.run()
        for (time in listOf(500L, 560L, 620L)) {
            val frame = slot.frame(time)
            check(first.width == 2048 && first.height == 1152)
            check(frame.width == first.width && frame.height == first.height)
            check(frame.image?.size == 32 * 18 && !frame.broken)
        }
        check(slot.frame(620).preview == null)
    }

    @Test fun failedDecodeKeepsPreviewAndReportsOnlyOnce() {
        val slot = loader.bind("a", 1, 2048, bytes)
        val raster = checkNotNull(slot.frame(0).preview)
        check(raster.width == 1 && raster.height == 16)
        check(slot.complete(null, 50))
        check(!slot.complete(null, 51) && !slot.complete(intArrayOf(0), 52))
        val failed = slot.frame(1000, reduceMotion = true)
        check(failed.broken && failed.preview === raster && failed.image == null && failed.assetId == "a")
    }

    @Test fun reduceMotionCannotRestartFade() {
        val slot = loader.bind("a", 100, 100, bytes)
        check(slot.frame(0, true).preview != null)
        check(slot.complete(intArrayOf(1), 10))
        check(slot.frame(10, true).imageAlpha == 1f)
        check(slot.frame(11).preview == null && slot.frame(11).imageAlpha == 1f)
        check(!slot.complete(null, 12))
    }

    @Test fun placeholderBypassesBothDecoders() {
        val cache = PreviewFirst<Unit>({ _, _, _ -> error("unexpected decode") })
        val slot = cache.bind("a", 400, 300, bytes, placeholder = true)
        check(!slot.complete(Unit, 0))
        val frame = slot.frame(10)
        check(frame.placeholder && !frame.broken && frame.preview == null && frame.image == null)
        check(frame.width == 400 && frame.height == 300)
    }

    @Test fun cacheIsBoundedAndAccessOrderedAcrossIndependentBinds() {
        var calls = 0
        val cache = PreviewFirst<Unit>({ b, w, h ->
            calls++
            MicroPreview.decode(b, w, h)
        }, capacity = 2)
        fun bind(id: String) = cache.bind(id, 2048, 2048, bytes)
        val old = bind("a")
        val firstB = bind("b").frame(0)
        val fresh = bind("a")
        check(old.frame(0).preview === fresh.frame(0).preview && calls == 2)
        check(old.complete(Unit, 1) && fresh.frame(2).image == null)
        bind("c")
        check(bind("a").frame(0).preview === fresh.frame(0).preview)
        check(bind("b").frame(0).preview !== firstB.preview && calls == 4)
    }

    @Test fun changedBytesOrAspectNeverReuseStalePixels() {
        val old = checkNotNull(loader.bind("a", 24, 48, bytes).frame(0).preview)
        bytes.fill(0)
        val next = checkNotNull(loader.bind("a", 24, 48, bytes).frame(0).preview)
        val wide = checkNotNull(loader.bind("a", 48, 24, bytes).frame(0).preview)
        check(old[0] == -1 && next[0] == 255)
        check(next.width == 8 && next.height == 16 && wide.width == 16 && wide.height == 8)
    }

    @Test fun badIndexCannotAllocateAndMissingPreviewCanStillShowFullImage() {
        for (width in listOf(Int.MIN_VALUE, 0, 2049, Int.MAX_VALUE)) {
            val bad = loader.bind("bad", width, 1, bytes)
            check(bad.frame(0).broken && !bad.complete(intArrayOf(0), 1))
        }
        for (preview in listOf(null, ByteArray(27), ByteArray(29))) {
            val slot = loader.bind("a", 1, 1, preview)
            check(slot.frame(0).preview == null)
            check(slot.complete(intArrayOf(0), 1) && slot.frame(1).imageAlpha == 1f)
        }
    }

    @Test fun invalidPreviewResultsAreNotCached() {
        var calls = 0
        val cache = PreviewFirst<Unit>({ b, w, h ->
            when (++calls) {
                1 -> throw IllegalArgumentException()
                2 -> IntArray(0)
                else -> MicroPreview.decode(b, w, h)
            }
        })
        repeat(2) { check(cache.bind("a", 1, 1, bytes).frame(0).preview == null) }
        check(cache.bind("a", 1, 1, bytes).frame(0).preview?.get(0) == -1)
    }
}
