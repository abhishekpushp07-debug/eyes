package studio.script.compiler

import java.io.File
import kotlin.system.measureNanoTime
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.compiler.incremental.CompileCache
import studio.script.compiler.incremental.CompiledEpisode
import studio.script.compiler.incremental.EpisodeSource
import studio.script.compiler.incremental.EpisodeSummary
import studio.script.compiler.incremental.InputHashes
import studio.script.compiler.incremental.InputSnapshot
import studio.script.compiler.incremental.OrderedWitness
import studio.script.compiler.incremental.ProjectionFiles
import studio.script.compiler.incremental.SourceNames
import studio.script.compiler.incremental.WitnessedPack

class CompileCacheTest {
    @get:Rule val temp = TemporaryFolder()

    private lateinit var manifest: File
    private lateinit var cast: File
    private lateinit var episodes: List<EpisodeSource>
    private val compiled = mutableListOf<String>()
    private val checks = mutableListOf<Map<String, EpisodeSummary>>()
    private val directory get() = File(temp.root, ".packs.compile-cache")

    private fun input(name: String, content: String) = temp.newFile(name).apply { writeText(content) }

    @Before fun setup() {
        manifest = input("manifest", "m")
        cast = input("cast", "c")
        val selectors = listOf(
            null, null,
            EpisodeSummary(flags = setOf("x")),
            EpisodeSummary(pins = setOf("x")),
            EpisodeSummary(threads = setOf("x")),
            null,
        )
        episodes = selectors.mapIndexed { index, reads ->
            val id = (index + 1).toString()
            EpisodeSource(id, input("s$id", "v$id"), input("b$id", "b$id"), reads)
        }
    }

    // Reopen the disk cache every time. This stand-in consumes only synthetic byte snapshots.
    private fun build(version: String = "a"): Map<String, ByteArray> {
        compiled.clear()
        return CompileCache(File(temp.root, "packs"), version).build(
            manifest, cast, episodes,
            compile = { inputs ->
                compiled += inputs.id
                val script = inputs.script.bytes()
                val lines = script.decodeToString().lines()
                fun names(prefix: String) = lines.filter { it.startsWith(prefix) }
                    .map { it.removePrefix(prefix) }.toSet()
                val summary = EpisodeSummary(names("p="), names("f="), names("t="))
                val pack = byteArrayOf(0, -1) + script + inputs.bindings.bytes() +
                    inputs.manifest.bytes() + inputs.cast.bytes() +
                    inputs.earlier.toString().encodeToByteArray()
                CompiledEpisode(pack, summary)
            },
            checkSeason = { checks += it.toMap() },
        )
    }

    private fun assertPacks(expected: Map<String, ByteArray>, actual: Map<String, ByteArray>) {
        assertEquals(expected.keys.toList(), actual.keys.toList())
        for ((id, bytes) in expected) assertArrayEquals(id, bytes, actual.getValue(id))
    }

    @Test fun sharedInventoryIsCapturedOnceAndRefreshedEvenWithTheSameTimestamp() {
        val register = input("register", "q1:0=A\nq2:0=B")
        val stamp = register.lastModified()
        val sources = episodes.mapIndexed { index, source ->
            if (index < 2) source.copy(inventory = File(register.path)) else source
        }
        val cache = CompileCache(File(temp.root, "packs"), "scope")
        fun lower(): Map<String, ByteArray> {
            compiled.clear()
            var first: InputSnapshot? = null
            return cache.build(manifest, cast, sources, { inputs ->
                compiled += inputs.id
                val rows = inputs.inventory
                if (rows != null) {
                    if (first == null) first = rows else assertSame(first, rows)
                }
                CompiledEpisode(rows?.bytes() ?: inputs.script.bytes(), EpisodeSummary())
            }, {})
        }
        assertEquals(6, lower().size)
        register.writeText("q1:0=B\nq2:0=A")
        assertTrue(register.setLastModified(stamp))
        val changed = lower()
        assertEquals(listOf("1", "2"), compiled)
        for (id in compiled) assertArrayEquals(register.readBytes(), changed.getValue(id))
        assertPacks(changed, lower())
        assertTrue(compiled.isEmpty())
        assertTrue(directory.deleteRecursively())
        assertPacks(changed, lower())
    }

    @Test fun repeatedPromptsUsePhysicalInventoryEvenWhenBindingsRunBackwards() {
        val first = input("inside", "tag=A")
        val second = input("outside", "tag=B")
        val files = linkedMapOf(4 to second, 2 to first)
        episodes[1].script.writeText("open\nmessage\nSelect\nclose\nSelect")
        episodes[1].bindings.writeText("4\n2")
        val sources = listOf(episodes[0], episodes[1].copy(questionInventories = files))
        val cache = CompileCache(File(temp.root, "packs"), "questions")
        var plan = emptyList<Pair<String, String>>()
        fun current() = cache.matchesPlan(manifest, cast, sources, plan, checks.last())
        fun lower(): Map<String, ByteArray> {
            compiled.clear()
            val result = cache.buildWithWitness(manifest, cast, sources, { inputs, key ->
                compiled += inputs.id
                val rows = inputs.questionInventories
                val pack = if (inputs.id == "1") inputs.script.bytes() else {
                    assertEquals(listOf(2, 4), rows.keys.toList())
                    inputs.bindings.bytes().decodeToString().lines().joinToString("/") { index ->
                        rows.getValue(index.toInt()).bytes().decodeToString()
                    }.encodeToByteArray()
                }
                val witness = OrderedWitness(key, InputHashes.sha256(pack).toHexString(), pack)
                CompiledEpisode(pack, EpisodeSummary(), witness)
            }, { checks += it })
            plan = result.map { it.key to it.value.witness.generation }
            return result.mapValues { it.value.pack }
        }
        val original = lower()
        assertEquals("tag=B/tag=A", original.getValue("2").decodeToString())
        files.clear()
        files.putAll(mapOf(2 to first, 4 to second))
        assertTrue(current())
        assertPacks(original, lower())
        assertTrue(compiled.isEmpty())
        files[3] = files.remove(2)!!
        assertTrue(!current())
        files.remove(3)
        files[2] = second
        files[4] = first
        assertTrue(!current())
        assertEquals("tag=A/tag=B", lower().getValue("2").decodeToString())
        assertEquals(listOf("2"), compiled)
        first.appendText("\ntag=A")
        assertTrue(!current())
        val duplicate = lower()
        assertEquals("tag=A\ntag=A/tag=B", duplicate.getValue("2").decodeToString())
        assertEquals(listOf("2"), compiled)
        assertTrue(directory.deleteRecursively())
        assertPacks(duplicate, lower())
        assertTrue(first.delete())
        assertTrue(!current())
        episodes[0].script.appendText("edit")
        assertThrows(java.io.IOException::class.java) { lower() }
        assertTrue(compiled.isEmpty())
    }

    @Test fun reversedBindingsRejectCapturedDuplicatesEvenAfterARepairDuringLowering() {
        val first = input("left", "a")
        val second = input("right", "b")
        val stamp = second.lastModified()
        episodes[1].script.writeText("Select\nSelect")
        episodes[1].bindings.writeText("1=b\n0=a")
        val source = episodes[1].copy(questionInventories = mapOf(0 to first, 1 to second))
        val cache = CompileCache(File(temp.root, "packs"), "reversed")
        fun lower(repair: Boolean = false): Map<String, ByteArray> {
            compiled.clear()
            return cache.build(manifest, cast, listOf(episodes.first(), source), { row ->
                compiled += row.id
                if (repair && row.id == "1") {
                    second.writeText("b")
                    assertTrue(second.setLastModified(stamp))
                }
                val pack = if (row.id == "1") row.script.bytes() else {
                    row.bindings.bytes().decodeToString().lines().map { binding ->
                        val index = binding.substringBefore('=').toInt()
                        val target = binding.substringAfter('=')
                        val facts = row.questionInventories.getValue(index).bytes().decodeToString().lines()
                        require(facts.count { it == target } == 1) { "choice $index" }
                        target
                    }.joinToString("/").encodeToByteArray()
                }
                CompiledEpisode(pack, EpisodeSummary())
            }, { checks += it })
        }

        second.writeText("b\nb")
        val error = assertThrows(IllegalArgumentException::class.java) { lower(repair = true) }
        assertEquals("choice 1", error.message)
        assertEquals(listOf("1", "2"), compiled)
        assertTrue(checks.isEmpty())
        val repaired = lower()
        assertEquals(listOf("2"), compiled)
        assertEquals("b/a", repaired.getValue("2").decodeToString())
        assertPacks(repaired, lower())
        assertTrue(compiled.isEmpty())
        assertTrue(directory.deleteRecursively())
        assertPacks(repaired, lower())
        assertEquals(listOf("1", "2"), compiled)
    }

    @Test fun sameSizeBindingEditRefreshesLocationsEvenWhenThePackIsUnchanged() {
        val cache = CompileCache(File(temp.root, "packs"), "locations")
        val bindings = episodes[1].bindings
        val target = "\t 'details(file(f23))'"
        val members = input("members", "peer")
        val source = episodes[1].copy(sourceNames = SourceNames("moved/s", "moved/b"), inventory = members)
        val sources = listOf(episodes[0], source)
        fun lower(): OrderedWitness {
            compiled.clear()
            return cache.buildWithWitness(manifest, cast, sources, { row, key ->
                compiled += row.id
                val location = row.inventory?.let {
                    val lines = row.bindings.bytes().decodeToString().lines()
                    val index = lines.indexOf(target)
                    check(index >= 0)
                    val column = lines[index].indexOf('\'') + 1
                    val ref = "${checkNotNull(row.sourceNames).bindings}:${index + 1}:$column"
                    require(it.bytes().decodeToString() == "peer") { ref }
                    ref
                } ?: row.id
                val pack = row.script.bytes()
                val witness = OrderedWitness(key, InputHashes.sha256(pack).toHexString(), location.encodeToByteArray())
                CompiledEpisode(pack, EpisodeSummary(), witness)
            }, { checks += it }).getValue(source.id).witness
        }

        bindings.writeText("targets = [\r\n$target\r\n# note\r\n]")
        val size = bindings.length()
        val stamp = bindings.lastModified()
        val old = lower()
        assertEquals("moved/b:2:3", old.bytes().decodeToString())
        bindings.writeText("targets = [\r\n# note\r\n$target\r\n]")
        assertEquals(size, bindings.length())
        assertTrue(bindings.setLastModified(stamp))
        val updated = lower()
        assertEquals(listOf("2"), compiled)
        assertEquals(old.packDigest, updated.packDigest)
        assertTrue(old.generation != updated.generation)
        assertEquals("moved/b:3:3", updated.bytes().decodeToString())
        members.writeText("gone")
        assertEquals("moved/b:3:3", assertThrows(IllegalArgumentException::class.java) { lower() }.message)
        assertEquals(listOf("2"), compiled)
        assertEquals(2, checks.size)
        members.writeText("peer")
        assertArrayEquals(updated.bytes(), lower().bytes())
        assertTrue(compiled.isEmpty())
        assertTrue(directory.deleteRecursively())
        assertArrayEquals(updated.bytes(), lower().bytes())
        assertEquals(listOf("1", "2"), compiled)
    }

    private inner class BindingSeason {
        val members = input("members", "peer\nally")
        private val source = episodes[1].copy(
            sourceNames = SourceNames("moved/s", "moved/b"), inventory = members,
        )
        private val sources = episodes.map { if (it.id == source.id) source else it }
        val good = "targets = [\r\n  'peer'\r\n# note\r\n]"
        val bad = "targets = [\r\n# note\r\n  'gone'\r\n]"
        val binding = source.bindings.apply { writeText(good) }
        private val stamp = binding.lastModified()

        fun save(text: String) {
            binding.writeText(text)
            assertEquals(good.length.toLong(), binding.length())
            assertTrue(binding.setLastModified(stamp))
        }

        fun matches(result: Map<String, WitnessedPack>, summaries: Map<String, EpisodeSummary>): Boolean {
            val plan = result.map { it.key to it.value.witness.generation }
            return CompileCache(File(temp.root, "packs"), "rejection").matchesPlan(
                manifest, cast, sources, plan, summaries,
            )
        }

        fun lower(
            output: String = "packs",
            onFirstLower: () -> Unit = {},
            beforeReport: () -> Unit = {},
        ): Map<String, WitnessedPack> {
            compiled.clear()
            val cache = CompileCache(File(temp.root, output), "rejection")
            return cache.buildWithWitness(manifest, cast, sources, { row, key ->
                compiled += row.id
                if (compiled.size == 1) onFirstLower()
                var exports = EpisodeSummary()
                val ref = row.inventory?.let { members ->
                    val target = row.bindings.bytes().decodeToString().substringAfter('\'').substringBefore('\'')
                    val valid = target in members.bytes().decodeToString().lines()
                    if (!valid) beforeReport()
                    // Resolve the excerpt after a save or withdrawal, still from this capture.
                    val lines = row.bindings.bytes().decodeToString().lines()
                    val line = lines.indexOfFirst { it.contains('\'') }
                    val path = checkNotNull(row.sourceNames).bindings
                    val entry = "$path:${line + 1}:${lines[line].indexOf('\'') + 1} ${lines[line].trim()}"
                    require(valid) { entry }
                    if (target == "ally") exports = EpisodeSummary(flags = setOf("x"))
                    entry
                } ?: row.id
                val pack = row.script.bytes() + row.earlier.toString().encodeToByteArray()
                val witness = OrderedWitness(key, InputHashes.sha256(pack).toHexString(), ref.encodeToByteArray())
                CompiledEpisode(pack, exports, witness)
            }, { checks += it })
        }
    }

    @Test fun deletingOrRestoringBindingsDuringRejectionKeepsTheCapturedDiagnostic() = with(BindingSeason()) {
        val first = lower()
        fun current() = matches(first, checks.first())
        assertTrue(current())
        for (restore in listOf(false, true)) {
            save(bad)
            assertTrue(!current())
            val failure = assertThrows(IllegalArgumentException::class.java) {
                lower {
                    assertTrue(binding.delete())
                    assertTrue(!current())
                    if (restore) save(good)
                }
            }
            assertEquals("moved/b:3:3 'gone'", failure.message)
            assertEquals(listOf("2"), compiled)
            assertEquals(restore, current())
            if (!restore) {
                assertThrows(java.io.IOException::class.java) { lower() }
                assertTrue(compiled.isEmpty())
            }
            assertEquals(1, checks.size)
        }
        val restored = lower()
        assertTrue(compiled.isEmpty())
        assertEquals(2, checks.size)
        assertEquals(first.map { it.value.witness.generation }, restored.map { it.value.witness.generation })
        assertEquals("moved/b:2:3 'peer'", restored.getValue("2").witness.bytes().decodeToString())
        assertArrayEquals(first.getValue("2").pack, restored.getValue("2").pack)
    }

    @Test fun replacingTheScriptWhileRestoringRejectedInputsInvalidatesItsOwnWitness() = with(BindingSeason()) {
        val first = lower()
        val script = episodes[1].script
        val stamp = script.lastModified()
        save(bad)
        val failure = assertThrows(IllegalArgumentException::class.java) {
            lower {
                assertTrue(script.delete())
                save(good)
                assertTrue(!matches(first, checks.first()))
            }
        }
        assertEquals("moved/b:3:3 'gone'", failure.message)
        assertThrows(java.io.IOException::class.java) { lower() }
        assertTrue(compiled.isEmpty())
        script.writeText("w2")
        assertTrue(script.setLastModified(stamp))
        assertTrue(!matches(first, checks.first()))
        val repaired = lower()
        assertEquals(listOf("2"), compiled)
        assertWitnessedPacks(first - "2", repaired - "2")
        assertTrue(!first.getValue("2").pack.contentEquals(repaired.getValue("2").pack))
        assertTrue(matches(repaired, checks.last()))
        assertWitnessedPacks(lower("clean-script"), repaired)
        assertEquals(3, checks.size)
        assertEquals(1, checks.distinct().size)
    }

    @Test fun restoringBothInputsAfterRejectionRetainsAnEarlierWordingEdit() = with(BindingSeason()) {
        val first = lower()
        val facts = members.readBytes()
        val stamp = members.lastModified()
        episodes.first().script.writeText("v7")
        save(bad)
        val failure = assertThrows(IllegalArgumentException::class.java) {
            lower {
                assertTrue(binding.delete())
                assertTrue(members.delete())
            }
        }
        assertEquals("moved/b:3:3 'gone'", failure.message)
        assertEquals(listOf("1", "2"), compiled)
        members.writeBytes(facts)
        assertTrue(members.setLastModified(stamp))
        assertThrows(java.io.IOException::class.java) { lower() }
        assertTrue(compiled.isEmpty())
        assertEquals(1, checks.size)

        // Episode 1 finished before the rejection. Episode 2 can reuse its last valid evidence.
        save(good)
        val restored = lower()
        assertTrue(compiled.isEmpty())
        assertTrue(!matches(first, checks.first()))
        assertTrue(matches(restored, checks.last()))
        assertTrue(!first.getValue("1").pack.contentEquals(restored.getValue("1").pack))
        assertWitnessedPacks(first - "1", restored - "1")
        val clean = lower("clean-restored")
        assertEquals(episodes.map { it.id }, compiled)
        assertWitnessedPacks(clean, restored)
        assertEquals(3, checks.size)
        assertEquals(1, checks.distinct().size)
    }

    @Test fun differentTargetSavedDuringRejectionMatchesCleanDiagnosticAndWitness() = with(BindingSeason()) {
        val first = lower()
        save(bad)
        val cleanFailure = assertThrows(IllegalArgumentException::class.java) { lower("clean-bad") }
        assertEquals(listOf("1", "2"), compiled)
        assertEquals("moved/b:3:3 'gone'", cleanFailure.message)
        val failure = assertThrows(IllegalArgumentException::class.java) {
            lower { save(good.replace("peer", "ally")) }
        }
        assertEquals(cleanFailure.message, failure.message)
        assertEquals(listOf("2"), compiled)
        assertEquals(1, checks.size)
        assertTrue(!matches(first, checks.first()))

        val repaired = lower()
        assertEquals(listOf("2", "3", "6"), compiled)
        assertEquals(setOf("x"), checks.last().getValue("2").flags)
        assertTrue(matches(repaired, checks.last()))
        val previous = first.getValue("2")
        val current = repaired.getValue("2")
        assertArrayEquals(previous.pack, current.pack)
        assertTrue(previous.witness.generation != current.witness.generation)
        assertEquals("moved/b:2:3 'peer'", previous.witness.bytes().decodeToString())
        assertEquals("moved/b:2:3 'ally'", current.witness.bytes().decodeToString())
        for (reader in listOf("3", "6")) {
            assertTrue(!first.getValue(reader).pack.contentEquals(repaired.getValue(reader).pack))
        }

        val warm = lower()
        assertTrue(compiled.isEmpty())
        val clean = lower("clean-good")
        assertEquals(episodes.map { it.id }, compiled)
        assertEquals(4, checks.size)
        assertEquals(1, checks.drop(1).distinct().size)
        assertWitnessedPacks(clean, repaired)
        assertWitnessedPacks(clean, warm)
    }

    private fun assertWitnessedPacks(clean: Map<String, WitnessedPack>, result: Map<String, WitnessedPack>) {
        assertEquals(clean.keys.toList(), result.keys.toList())
        for ((id, expected) in clean) {
            val actual = result.getValue(id)
            assertArrayEquals(id, expected.pack, actual.pack)
            assertEquals(id, expected.witness.generation, actual.witness.generation)
            assertEquals(id, expected.witness.packDigest, actual.witness.packDigest)
            assertArrayEquals(id, expected.witness.bytes(), actual.witness.bytes())
        }
    }

    @Test fun inventoryChangeBeforeRecaptureInvalidatesARepairedBinding() = with(BindingSeason()) {
        val ally = good.replace("peer", "ally")
        save(ally)
        val first = lower()
        fun current() = matches(first, checks.first())
        assertEquals(setOf("x"), checks.first().getValue("2").flags)
        save(bad)
        val missing = assertThrows(IllegalArgumentException::class.java) { lower { save(ally) } }
        assertEquals("moved/b:3:3 'gone'", missing.message)
        assertEquals(listOf("2"), compiled)

        // Change only membership before the next capture. The original binding is back on disk.
        assertEquals(ally, binding.readText())
        val stamp = members.lastModified()
        val size = members.length()
        members.writeText("peer\ngone")
        assertEquals(size, members.length())
        assertTrue(members.setLastModified(stamp))
        assertTrue(!current())
        val stale = assertThrows(IllegalArgumentException::class.java) { lower() }
        assertEquals("moved/b:2:3 'ally'", stale.message)
        assertEquals(listOf("2"), compiled)
        val cold = assertThrows(IllegalArgumentException::class.java) { lower("clean-invalid") }
        assertEquals(stale.message, cold.message)
        assertEquals(listOf("1", "2"), compiled)
        val rejected = assertThrows(IllegalArgumentException::class.java) { lower { save(bad) } }
        assertEquals(cold.message, rejected.message)
        assertEquals(listOf("2"), compiled)
        assertEquals(1, checks.size)

        // The previously rejected target is now valid. Its flag readers lose x.
        val updated = lower()
        assertEquals(listOf("2", "3", "6"), compiled)
        assertTrue(checks.last().getValue("2").flags.isEmpty())
        assertTrue(!current())
        assertTrue(matches(updated, checks.last()))
        assertEquals("moved/b:3:3 'gone'", updated.getValue("2").witness.bytes().decodeToString())
        assertEquals("moved/b:2:3 'ally'", first.getValue("2").witness.bytes().decodeToString())
        for (reader in listOf("3", "6")) {
            assertTrue(!first.getValue(reader).pack.contentEquals(updated.getValue(reader).pack))
        }
        val retry = lower()
        assertTrue(compiled.isEmpty())
        val clean = lower("clean-updated")
        assertEquals(episodes.map { it.id }, compiled)
        assertEquals(4, checks.size)
        assertEquals(1, checks.drop(1).distinct().size)
        assertWitnessedPacks(clean, updated)
        assertWitnessedPacks(clean, retry)
    }

    @Test fun inventoryReplacedDuringLoweringCannotMixSeasonRevisions() = with(BindingSeason()) {
        lower()
        episodes.first().script.writeText("v7")
        save(bad.replace("gone", "ally"))
        val clean = lower("clean-before")
        val expected = checks.last()
        assertEquals(episodes.map { it.id }, compiled)
        assertEquals(setOf("x"), expected.getValue("2").flags)
        assertTrue(matches(clean, expected))

        val size = members.length()
        val stamp = members.lastModified()
        fun replaceMembers() {
            members.writeText("peer\ngone")
            assertEquals(size, members.length())
            assertTrue(members.setLastModified(stamp))
        }
        val captured = lower(onFirstLower = {
            assertEquals(listOf("1"), compiled)
            replaceMembers()
            assertTrue(!matches(clean, expected))
        })
        assertEquals(listOf("1", "2", "3", "6"), compiled)
        assertWitnessedPacks(clean, captured)
        assertEquals(expected, checks.last())
        assertTrue(!matches(captured, checks.last()))

        val cold = assertThrows(IllegalArgumentException::class.java) { lower("clean-after") }
        assertEquals(listOf("1", "2"), compiled)
        assertEquals("moved/b:3:3 'ally'", cold.message)
        val rejected = assertThrows(IllegalArgumentException::class.java) {
            lower {
                assertTrue(members.delete())
                save(good)
            }
        }
        assertEquals(listOf("2"), compiled)
        assertEquals(cold.message, rejected.message)
        assertThrows(java.io.IOException::class.java) { lower() }
        assertTrue(compiled.isEmpty())
        assertEquals(3, checks.size)

        replaceMembers()
        val repaired = lower()
        assertEquals(listOf("2", "3", "6"), compiled)
        assertTrue(checks.last().getValue("2").flags.isEmpty())
        assertTrue(matches(repaired, checks.last()))
        assertEquals("moved/b:2:3 'peer'", repaired.getValue("2").witness.bytes().decodeToString())
        assertEquals("moved/b:3:3 'ally'", captured.getValue("2").witness.bytes().decodeToString())
        val warm = lower()
        assertTrue(compiled.isEmpty())
        val fresh = lower("clean-repaired")
        assertEquals(episodes.map { it.id }, compiled)
        assertEquals(6, checks.size)
        assertEquals(1, checks.takeLast(3).distinct().size)
        assertWitnessedPacks(fresh, repaired)
        assertWitnessedPacks(fresh, warm)
    }

    @Test fun oneLineEditOnlyRebuildsTheEditedPack() {
        val original = build()
        assertEquals(episodes.map { it.id }, compiled)
        assertPacks(original, build())
        assertTrue(compiled.isEmpty())
        episodes[1].script.writeText("v7")
        val nanos = measureNanoTime { build() }
        assertEquals(listOf("2"), compiled)
        println("Synthetic one-line edit across six episodes took ${nanos / 1_000_000.0} ms")
        assertTrue("Synthetic edit exceeded 300 ms", nanos < 300_000_000L)
        assertEquals(3, checks.size)
        assertEquals(checks.first(), checks.last())
    }

    @Test fun addedAndRemovedNamesInvalidateOnlyPossibleReadersByCategory() {
        build()
        val source = episodes[1].script
        source.appendText("\nf=x")
        build()
        assertEquals(listOf("2", "3", "6"), compiled)
        assertEquals(setOf("x"), checks.last().getValue("2").flags)
        source.appendText("\np=x")
        build()
        assertEquals(listOf("2", "4", "6"), compiled)
        source.appendText("\nt=x")
        build()
        assertEquals(listOf("2", "5", "6"), compiled)
        source.writeText("v2\np=x\nt=x")
        build()
        assertEquals(listOf("2", "3", "6"), compiled)
    }

    @Test fun recheckingAPlanUsesTheSameExactFlagNamesAsLowering() {
        val flags = sortedSetOf(String.CASE_INSENSITIVE_ORDER, "ally")
        val sources = listOf(episodes[0], episodes[1].copy(reads = EpisodeSummary(flags = flags)))
        val cache = CompileCache(File(temp.root, "packs"), "selectors")
        fun current(result: Map<String, WitnessedPack>) = cache.matchesPlan(
            manifest, cast, sources, result.map { it.key to it.value.witness.generation }, checks.last(),
        )
        fun lower(): Map<String, WitnessedPack> {
            compiled.clear()
            return cache.buildWithWitness(manifest, cast, sources, { row, generation ->
                compiled += row.id
                val pack = byteArrayOf(row.earlier.size.toByte())
                val exports = if (row.id == "1") EpisodeSummary(flags = setOf("ally")) else EpisodeSummary()
                CompiledEpisode(pack, exports, OrderedWitness(generation, InputHashes.sha256(pack).toHexString(), pack))
            }, { checks += it })
        }
        val first = lower()
        assertTrue(current(first))
        assertArrayEquals(byteArrayOf(1), first.getValue("2").pack)
        flags.clear()
        flags += "ALLY"
        assertTrue(!current(first))
        val edited = lower()
        assertEquals(listOf("2"), compiled)
        assertTrue(current(edited))
        assertArrayEquals(byteArrayOf(0), edited.getValue("2").pack)
        assertWitnessedPacks(edited, lower())
        assertTrue(compiled.isEmpty())
        assertTrue(directory.deleteRecursively())
        assertWitnessedPacks(edited, lower())
        flags.clear()
        flags += "ally"
        assertTrue(!current(edited))
        assertTrue(current(first))
        assertWitnessedPacks(first, lower())
        assertEquals(listOf("2"), compiled)
    }

    @Test fun cacheDeletionAndMixedHitsProduceIdenticalBytesAndChecks() {
        episodes[1].script.appendText("\nf=z\nf=x\np=x\nt=x")
        val initial = build()
        assertPacks(initial, build())
        assertTrue(compiled.isEmpty())
        episodes.last().bindings.writeText("new")
        val mixed = build()
        assertEquals(listOf("6"), compiled)
        assertTrue(directory.deleteRecursively())
        assertPacks(mixed, build())
        assertEquals(episodes.map { it.id }, compiled)
        assertEquals(4, checks.size)
        assertEquals(1, checks.distinct().size)
    }

    @Test fun movedSourceRetiresOnlyItsOwnReferencesEvenWhenPackBytesMatch() {
        val cache = CompileCache(File(temp.root, "packs"), "refs")
        val summaries = mutableMapOf<String, EpisodeSummary>()
        val (first, second) = episodes
        fun lower(names: SourceNames): Map<String, WitnessedPack> {
            compiled.clear()
            episodes = listOf(first, second.copy(sourceNames = names))
            return cache.buildWithWitness(manifest, cast, episodes, { input, key ->
                compiled += input.id
                val pack = input.script.bytes()
                val refs = input.sourceNames?.let { it.script + "\n" + it.bindings } ?: input.id
                val witness = OrderedWitness(key, InputHashes.sha256(pack).toHexString(), refs.encodeToByteArray())
                CompiledEpisode(pack, EpisodeSummary(), witness)
            }, { summaries.putAll(it) })
        }
        val original = SourceNames("a/s", "a/b")
        val initial = lower(original)
        val plan = initial.map { it.key to it.value.witness.generation }
        lower(original)
        assertTrue(compiled.isEmpty())
        assertTrue(cache.matchesPlan(manifest, cast, episodes, plan, summaries))
        val renamed = original.copy(script = "b/s")
        val moved = lower(renamed)
        assertEquals(listOf("2"), compiled)
        assertTrue(!cache.matchesPlan(manifest, cast, episodes, plan, summaries))
        assertArrayEquals(initial.getValue("2").pack, moved.getValue("2").pack)
        assertEquals("b/s\na/b", moved.getValue("2").witness.bytes().decodeToString())
        val rebound = lower(renamed.copy(bindings = "b/b"))
        assertEquals(listOf("2"), compiled)
        assertEquals("b/s\nb/b", rebound.getValue("2").witness.bytes().decodeToString())
    }

    @Test fun failedRebindNeverRelabelsPreviousEvidenceOrSkipsMissingInputs() {
        val cache = CompileCache(File(temp.root, "packs"), "rebind")
        val members = input("members", "peer")
        val old = episodes[1].copy(
            sourceNames = SourceNames("a/s", "a/b"), questionInventories = mapOf(0 to members),
        )
        val folder = temp.newFolder("moved")
        val moved = old.copy(
            script = old.script.copyTo(folder.resolve("s")),
            bindings = old.bindings.copyTo(folder.resolve("b")),
            sourceNames = SourceNames("moved/s", "moved/b"),
        )
        fun lower(source: EpisodeSource): OrderedWitness {
            compiled.clear()
            return cache.buildWithWitness(manifest, cast, listOf(episodes.first(), source), { input, key ->
                compiled += input.id
                val names = input.sourceNames
                val ref = if (names == null) input.id else {
                    require(input.questionInventories.getValue(0).bytes().isNotEmpty()) { names.bindings }
                    "${names.script}/${names.bindings}"
                }
                val pack = input.script.bytes()
                val evidence = OrderedWitness(key, InputHashes.sha256(pack).toHexString(), ref.encodeToByteArray())
                CompiledEpisode(pack, EpisodeSummary(), evidence)
            }, { checks += it }).getValue(source.id).witness
        }

        val first = lower(old)
        members.writeText("")
        assertEquals("moved/b", assertThrows(IllegalArgumentException::class.java) { lower(moved) }.message)
        assertEquals(listOf("2"), compiled)
        members.writeText("peer")
        assertArrayEquals(first.bytes(), lower(old).bytes())
        assertTrue(compiled.isEmpty())
        assertTrue(old.bindings.delete())
        episodes.first().script.writeText("v7")
        assertThrows(java.io.IOException::class.java) { lower(old) }
        assertTrue(compiled.isEmpty())
        assertEquals(2, checks.size)

        val rebound = lower(moved)
        assertEquals(listOf("1", "2"), compiled)
        assertEquals(first.packDigest, rebound.packDigest)
        assertTrue(first.generation != rebound.generation)
        assertEquals("moved/s/moved/b", rebound.bytes().decodeToString())
        assertArrayEquals(rebound.bytes(), lower(moved).bytes())
        assertTrue(compiled.isEmpty())
        assertTrue(directory.deleteRecursively())
        assertArrayEquals(rebound.bytes(), lower(moved).bytes())
        assertEquals(listOf("1", "2"), compiled)
    }

    @Test fun missingHistoryStopsEvenAWarmBuildBeforeAnyEpisodeIsLowered() {
        val history = input("history", "")
        val projection = ProjectionFiles(input("options", "a"), history)
        episodes = listOf(episodes.first(), episodes.last().copy(projection = projection))
        val warm = build()
        assertTrue(history.delete())
        assertThrows(java.io.IOException::class.java) { build() }
        assertTrue(compiled.isEmpty())
        episodes.first().script.writeText("changed")
        assertThrows(java.io.IOException::class.java) { build() }
        assertTrue(compiled.isEmpty())
        assertEquals(1, checks.size)
        history.writeText("")
        assertArrayEquals(warm.getValue("6"), build().getValue("6"))
        assertEquals(listOf("1"), compiled)
    }

    @Test fun titleAndCompilerChangesInvalidateEveryPack() {
        val ids = episodes.map { it.id }
        build()
        manifest.writeText("n")
        build()
        assertEquals(ids, compiled)
        cast.writeText("d")
        build()
        assertEquals(ids, compiled)
        build(version = "b")
        assertEquals(ids, compiled)
    }

    @Test fun corruptEntryIsRepairedWithoutInvalidatingUnrelatedPacks() {
        val original = build()
        val file = directory.listFiles()!!.first()
        val bytes = file.readBytes()
        bytes[bytes.lastIndex] = bytes.last().inc()
        file.writeBytes(bytes)
        assertPacks(original, build())
        assertEquals(1, compiled.size)
        assertPacks(original, build())
        assertTrue(compiled.isEmpty())
    }

    @Test fun transitiveConsumersTrackOnlyTheirOwnCategoryEvenWhenTimestampsMatch() {
        val sources = listOf(
            episodes[0],
            episodes[1].copy(reads = EpisodeSummary(flags = setOf("x"))),
            episodes[2].copy(reads = EpisodeSummary(threads = setOf("y"))),
            episodes[3], // Only reads the pin named x.
            episodes[4].copy(reads = EpisodeSummary()),
        )
        fun lower(): Map<String, ByteArray> {
            compiled.clear()
            return CompileCache(File(temp.root, "packs"), "chain").build(manifest, cast, sources, { input ->
                compiled += input.id
                val exports = when {
                    input.id == "1" && input.script.bytes().decodeToString() == "on" ->
                        EpisodeSummary(flags = setOf("x"))
                    input.id == "2" && "x" in input.earlier["1"]?.flags.orEmpty() ->
                        EpisodeSummary(threads = setOf("y"))
                    else -> EpisodeSummary()
                }
                CompiledEpisode(input.script.bytes() + input.earlier.toString().encodeToByteArray(), exports)
            }, { checks += it.toMap() })
        }
        val original = lower()
        val script = sources.first().script
        val before = script.lastModified()
        script.writeText("on")
        assertTrue(script.setLastModified(before))
        val changed = lower()
        assertEquals(listOf("1", "2", "3"), compiled)
        assertEquals(setOf("y"), checks.last().getValue("2").threads)
        assertTrue(!original.getValue("3").contentEquals(changed.getValue("3")))
        assertPacks(changed, lower())
        assertTrue(compiled.isEmpty())
        assertTrue(directory.deleteRecursively())
        assertPacks(changed, lower())
        script.writeText("v1")
        assertPacks(original, lower())
        assertEquals(listOf("1", "2", "3"), compiled)
    }

    @Test fun savesDuringLoweringAreVisibleTogetherOnTheNextBuild() {
        val flags = mutableSetOf("x")
        val later = episodes[1].copy(reads = EpisodeSummary(flags = flags))
        val sources = mutableListOf(episodes[0], later)
        fun lower() = CompileCache(File(temp.root, "packs"), "snap").build(manifest, cast, sources, { input ->
            compiled += input.id
            if (input.id == "1") {
                later.script.writeText("v3")
                later.bindings.writeText("b3")
                flags.clear()
            }
            val data = input.script.bytes() + input.bindings.bytes() + input.earlier.size.toByte()
            CompiledEpisode(data, EpisodeSummary(flags = setOf("x")))
        }, { checks += it.toMap() })
        assertArrayEquals("v2b2".encodeToByteArray() + 1.toByte(), lower().getValue("2"))
        compiled.clear()
        val updated = lower()
        assertEquals(listOf("2"), compiled)
        assertArrayEquals("v3b3".encodeToByteArray() + 0.toByte(), updated.getValue("2"))
        assertTrue(directory.deleteRecursively())
        assertPacks(updated, lower())
    }

    @Test fun cachedAndCleanPacksAgreeWhenLoweringReusesItsBuffer() {
        val buffer = ByteArray(2)
        fun lower() = CompileCache(File(temp.root, "packs"), "buffer").build(manifest, cast, episodes, { input ->
            input.script.bytes().copyInto(buffer)
            CompiledEpisode(buffer, EpisodeSummary())
        }, { checks += it.toMap() })
        val cold = lower()
        buffer.fill(0)
        assertArrayEquals(episodes.first().script.readBytes(), cold.getValue("1"))
        assertPacks(cold, lower())
    }

    @Test fun oneConsumerCannotChangeSharedInputsForTheNext() {
        fun lower() = CompileCache(File(temp.root, "packs"), "guard").build(manifest, cast, episodes, { input ->
            compiled += input.id
            if (input.id == "1") input.manifest.digest.fill(0)
            if (input.id == "2" || input.id == "3") {
                val flags = input.earlier.getValue("1").flags
                assertThrows(UnsupportedOperationException::class.java) { (flags as MutableSet).clear() }
            }
            CompiledEpisode(input.script.bytes(), EpisodeSummary(flags = setOf("x")))
        }, { checks += it.toMap() })
        val cold = lower()
        compiled.clear()
        assertPacks(cold, lower())
        assertTrue(compiled.isEmpty())
        assertEquals(setOf("x"), checks.last().getValue("1").flags)
    }
}

/** Test-only bridge. The CLI sees captured values, never compiler internals. */
class WatchSeason(temp: TemporaryFolder, binding: String? = null) {
    val members = temp.newFile("members")
    val bindings = temp.newFile("b").apply { writeText(binding.orEmpty()) }
    val lowered = mutableListOf<String>()
    val checked = mutableListOf<Set<String>>()
    private val manifest = temp.newFile("manifest")
    private val cast = temp.newFile("cast")
    private val episodes = listOf(EpisodeSource("2", temp.newFile("s"), bindings, inventory = members,
        sourceNames = SourceNames("moved/s", "moved/b")))
    private val cache = CompileCache(temp.root.resolve("packs"), "watch")
    private val useInventory = binding == null

    class Result(val pack: ByteArray, val path: String, val rebuilt: List<String>, val current: () -> Boolean)

    fun build(): Result {
        val rebuilt = mutableListOf<String>()
        var summaries = emptyMap<String, EpisodeSummary>()
        val item = cache.buildWithWitness(manifest, cast, episodes, { row, key ->
            val inventory = checkNotNull(row.inventory).bytes()
            val members = inventory.decodeToString()
            lowered += members
            rebuilt += row.id
            val pack = if (useInventory) inventory else row.bindings.bytes()
            val path = checkNotNull(row.sourceNames).bindings.encodeToByteArray()
            val witness = OrderedWitness(key, InputHashes.sha256(pack).toHexString(), path)
            CompiledEpisode(pack, EpisodeSummary(flags = members.lines().toSet()), witness)
        }, {
            summaries = it
            checked += it.getValue("2").flags
        }).getValue("2")
        val plan = listOf("2" to item.witness.generation)
        return Result(item.pack, item.witness.bytes().decodeToString(), rebuilt) {
            cache.matchesPlan(manifest, cast, episodes, plan, summaries)
        }
    }
}
