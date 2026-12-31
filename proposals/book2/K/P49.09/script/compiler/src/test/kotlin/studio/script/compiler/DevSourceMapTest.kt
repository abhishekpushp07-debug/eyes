package studio.script.compiler

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.compiler.emit.DevSourceMap
import studio.script.compiler.emit.DevSourceMap.Anchor
import studio.script.compiler.emit.DevSourceMap.Revision
import studio.script.compiler.emit.DevSourceMap.Trace
import studio.script.compiler.incremental.CompileCache
import studio.script.compiler.incremental.CompiledEpisode
import studio.script.compiler.incremental.EpisodeSource
import studio.script.compiler.incremental.EpisodeSummary
import studio.script.compiler.incremental.InputHashes
import studio.script.compiler.incremental.OrderedWitness

class DevSourceMapTest {
    @get:Rule val tmp = TemporaryFolder()
    private val script = listOf("token-1", "", "token-2", "token-3")
    private val bindings = listOf("at=key-A", "at=key-B")
    private val pack = byteArrayOf(1, 2, 2, 3)
    private val revision = Revision(
        "seasons/s1/e1.txt", "a".repeat(64), InputHashes.sha256(pack).toHexString(),
        script.size, bindings.map(String::length), pack.size, 2,
    )
    private val lines = listOf(1, 3, 3, 4)
    private val anchors = listOf(Anchor(1, 1, 4, 5), Anchor(1, 2, 4, 5))
    private fun emit(r: Revision = revision, l: List<Int> = lines, a: List<Anchor> = anchors) =
        DevSourceMap.emit(false, true) { Trace(r, l, a) }

    @Test fun everyInstructionAndAppliedBindingCanBeLocatedWithoutCopyingSourceText() {
        val bytes = checkNotNull(emit())
        val map = checkNotNull(DevSourceMap.read(bytes, revision))
        assertEquals(revision.script, map.script)
        assertEquals("seasons/s1/e1.bind.toml", map.bindings)
        pack.forEachIndexed { i, token -> assertEquals("token-$token", script[checkNotNull(map.line(i)) - 1]) }
        for (i in anchors.indices) {
            val a = checkNotNull(map.anchor(i))
            assertEquals(1, a.instruction)
            val text = bindings[a.line - 1].substring(a.column - 1, a.column - 1 + a.length)
            assertEquals(listOf("key-A", "key-B")[i], text)
        }
        assertFalse(bytes.decodeToString().contains("token-"))
        assertFalse(bytes.decodeToString().contains("key-"))
        assertNull(map.line(-1))
        assertNull(map.line(pack.size))
        assertNull(map.anchor(2))
        assertArrayEquals(bytes, emit())
    }

    @Test fun releaseAndDefaultSkipCaptureAndScannerRejectsEvenRenamedFiles() {
        assertNull(DevSourceMap.emit(false) { error("unexpected capture") })
        assertNull(DevSourceMap.emit(true, true) { error("unexpected capture") })
        assertNull(DevSourceMap.emit(true) { error("unexpected capture") })
        assertTrue(DevSourceMap.leaksIntoRelease("e1.DEVMAP", byteArrayOf()))
        assertTrue(DevSourceMap.leaksIntoRelease("other", checkNotNull(emit())))
        assertFalse(DevSourceMap.leaksIntoRelease("e1.pack", pack))
    }

    @Test fun levelZeroNeedsNoBindingsAndTheSamePackHasTheSamePlaybackHash() {
        val plain = revision.copy(bindingWidths = emptyList(), applications = 0)
        fun play(bytes: ByteArray) = bytes.fold(7L) { hash, op -> hash * 31 + op }
        val before = pack.copyOf()
        val bytes = checkNotNull(emit(plain, a = emptyList()))
        assertNull(checkNotNull(DevSourceMap.read(bytes, plain)).anchor(0))
        assertArrayEquals(before, pack)
        assertEquals(play(before), play(pack))
    }

    @Test fun rejectsUnsafeNamesMissingInstructionsAndBadSpans() {
        val paths = listOf(
            "/seasons/s/e1.txt", "seasons/" + "builders" + "/e1.txt", "seasons/../e1.txt",
            "seasons/s1/e0.txt", "seasons/s1/e1.txt\n", "seasons/s1/e1.bind.toml",
        )
        for (path in paths) assertNull(emit(revision.copy(script = path)))
        assertNull(emit(l = lines.dropLast(1)))
        assertNull(emit(l = listOf(0, 1, 2, 3)))
        assertNull(emit(l = listOf(1, 2, 3, 5)))
        assertNull(emit(a = anchors.take(1)))
        for (bad in listOf(
            Anchor(4, 1, 1, 1), Anchor(0, 3, 1, 1), Anchor(0, 1, 0, 1),
            Anchor(0, 1, 1, 0), Anchor(0, 1, 5, Int.MAX_VALUE),
        )) assertNull(emit(a = anchors.take(1) + bad))
    }

    @Test fun staleOrCorruptMetadataNeverSelectsALine() {
        val bytes = checkNotNull(emit())
        assertNull(DevSourceMap.read(bytes, revision.copy(packDigest = "b".repeat(64))))
        assertNull(DevSourceMap.read(bytes, revision.copy(generation = "b".repeat(64))))
        assertNull(DevSourceMap.read(bytes, revision.copy(script = "seasons/s1/e2.txt")))
        assertNull(DevSourceMap.read(bytes, revision.copy(instructions = Int.MAX_VALUE)))
        assertNull(DevSourceMap.read(bytes + 0, revision))
        for (n in bytes.indices) {
            assertNull(DevSourceMap.read(bytes.copyOf(n), revision))
            val changed = bytes.copyOf()
            changed[n] = changed[n].inc()
            assertNull(DevSourceMap.read(changed, revision))
        }
    }

    @Test fun equalPackAndGenerationStillRequireTheExactParserDimensions() {
        val bytes = checkNotNull(emit())
        assertNull(DevSourceMap.read(bytes, revision.copy(scriptLines = script.size + 1)))
        assertNull(DevSourceMap.read(bytes, revision.copy(bindingWidths = listOf(9, 8))))
        assertNull(DevSourceMap.read(bytes, revision.copy(bindingWidths = listOf(8, 8, 0))))
        assertTrue(DevSourceMap.leaksIntoRelease("other", "STUDIO-DEVMAP-1\n".encodeToByteArray()))
    }

    @Test fun retainedLookupsRetireOnWithdrawalOrReplacementEvenIfThePackIsUnchanged() {
        val bytes = checkNotNull(emit())
        var selected: Revision? = revision
        fun open() = DevSourceMap.read(bytes) { selected }
        for (replacement in listOf(null, revision.copy(), revision.copy(generation = "b".repeat(64)))) {
            val map = checkNotNull(open())
            assertEquals(3, map.line(1))
            assertEquals(anchors.first(), map.anchor(0))
            selected = replacement
            assertNull(map.line(1))
            selected = revision
            assertNull(map.anchor(0))
            assertNull(map.line(1))
            val next = checkNotNull(open())
            selected = replacement
            assertNull(next.anchor(0))
            selected = revision
            assertNull(next.line(1))
        }
        selected = null
        assertNull(open())
        selected = revision.copy()
        assertEquals(3, checkNotNull(open()).line(1))
    }

    @Test fun selectionFailurePropagatesOnceAndRetiresBothLookups() {
        val bytes = checkNotNull(emit())
        var fail = false
        val failure = java.io.IOException()
        val map = checkNotNull(DevSourceMap.read(bytes) { if (fail) throw failure else revision })
        fail = true
        assertSame(failure, assertThrows(java.io.IOException::class.java) { map.anchor(0) })
        fail = false
        assertNull(map.line(1))
        assertNull(map.anchor(0))
    }

    @Test fun cacheHitRetainsMapAndBindingOnlyEditRetiresItEvenWithIdenticalPack() {
        val manifest = tmp.newFile()
        val cast = tmp.newFile()
        val source = tmp.newFile().apply { writeText(script.joinToString("\n")) }
        val file = tmp.newFile().apply { writeText(bindings.joinToString("\n")) }
        val input = EpisodeSource("e1", source, file)
        val cache = CompileCache(tmp.newFolder(), "test-map-v1")
        var lowers = 0
        fun build() = cache.buildWithWitness(manifest, cast, listOf(input), { _, key ->
            lowers++
            val map = checkNotNull(emit(revision.copy(generation = key)))
            CompiledEpisode(pack, EpisodeSummary(), OrderedWitness(key, revision.packDigest, map))
        }, {}).getValue("e1")
        val first = build()
        val hit = build()
        assertEquals(1, lowers)
        assertArrayEquals(first.witness.bytes(), hit.witness.bytes())
        file.writeText("at=key-X\nat=key-B")
        val changed = build()
        assertEquals(2, lowers)
        assertArrayEquals(first.pack, changed.pack)
        val current = revision.copy(generation = changed.witness.generation)
        assertNull(DevSourceMap.read(first.witness.bytes(), current))
        assertNotNull(DevSourceMap.read(changed.witness.bytes(), current))
    }
}
