package verification

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.PrintStream
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.kotlin.build.report.BuildReporter
import org.jetbrains.kotlin.build.report.DoNothingICReporter
import org.jetbrains.kotlin.build.report.ICReporter
import org.jetbrains.kotlin.build.report.metrics.DoNothingBuildMetricsReporter
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.common.arguments.K2JVMCompilerArguments
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.common.messages.MessageRenderer
import org.jetbrains.kotlin.cli.common.messages.OutputMessageUtil
import org.jetbrains.kotlin.cli.common.messages.PrintingMessageCollector
import org.jetbrains.kotlin.incremental.ChangedFiles
import org.jetbrains.kotlin.incremental.ClasspathChanges
import org.jetbrains.kotlin.incremental.ClasspathSnapshotFiles
import org.jetbrains.kotlin.incremental.IncrementalJvmCompilerRunner
import org.jetbrains.kotlin.incremental.storage.FileLocations

private val actions = mapOf("JumpLink" to ::stageJumpLink, "RehearsalStrip" to ::stageRehearsalStrip)

/** Run only the copy under a file-size limit. A plain copy must first leave a real prefix. */
private object LimitedCopy {
    @JvmStatic fun main(args: Array<String>) {
        val input = File(args[0])
        val output = File(args[1])
        val prefix = input.resolveSibling("prefix")
        val expected = assertFailsWith<IOException> { input.copyTo(prefix) }
        assertTrue(prefix.length() in 1 until input.length())
        assertContentEquals(input.readBytes().copyOf(prefix.length().toInt()), prefix.readBytes())
        val failure = assertFailsWith<IOException> { actions.getValue(input.nameWithoutExtension)(input, output) }
        assertEquals(expected.message, failure.message)
        println("limited=${input.name} bytes=${input.length()} prefix=${prefix.length()}")
    }
}

/** Each test keeps one compiler cache through failure and repair. Changes are supplied explicitly. */
class RehearsalRecoveryTest {
    private enum class Failure { MISSING, PARTIAL, ABANDONED }

    @Test fun repairedRehearsalMatchesFreshClasses() = recover()
    @Test fun repairingJumpLinkAlsoRebuildsEditedStrip() = recover("JumpLink")
    @Test fun repairingStripAlsoRebuildsEditedLink() = recover("RehearsalStrip")
    @Test fun linkFailsThenStripFailsBeforeRecovery() = recover("JumpLink", "RehearsalStrip")
    @Test fun stripFailsThenLinkFailsBeforeRecovery() = recover("RehearsalStrip", "JumpLink")
    @Test fun missingLinkBetweenFailuresKeepsEditedStrip() = recover("JumpLink", "JumpLink")
    @Test fun missingStripBetweenFailuresKeepsEditedLink() = recover("RehearsalStrip", "RehearsalStrip")
    @Test fun partialLinkCopyKeepsEditedStrip() = recover("JumpLink", "JumpLink", failure = Failure.PARTIAL)
    @Test fun partialStripCopyKeepsEditedLink() = recover("RehearsalStrip", "RehearsalStrip", failure = Failure.PARTIAL)
    @Test fun abandonedLinkKeepsEditedStrip() = recover("JumpLink", "JumpLink", failure = Failure.ABANDONED)
    @Test fun abandonedStripKeepsEditedLink() = recover("RehearsalStrip", "RehearsalStrip", failure = Failure.ABANDONED)

    private fun abandonedCopy(input: File, staged: File, peer: File, checkPeer: () -> Unit) {
        val output = staged.parentFile
        val source = input.readBytes()
        val prefix = source.copyOf(source.size / 2)
        // Model a stopped writer after removing its own stale target and writing a prefix.
        Files.delete(staged.toPath())
        val part = Files.createTempFile(output.toPath(), input.name, ".part")
        Files.write(part, prefix)
        val live = Files.createTempFile(peer.parentFile.toPath(), peer.name, ".part")
        val inspection = Files.createTempDirectory(input.parentFile.toPath(), "inspection-")
        val occupied = Files.writeString(inspection.resolve(part.fileName), "unrelated")
        val recovered = inspection.resolve("inspected.part")
        Files.newOutputStream(live).use { writer ->
            writer.write(1)
            repeat(2) {
                val refusal = assertFailsWith<IllegalStateException> {
                    actions.getValue(input.nameWithoutExtension)(input, output)
                }
                assertTrue("Unexpected files in $output" in refusal.message.orEmpty())
                assertEquals(listOf(part), output.listFiles()?.map { it.toPath() })
                assertContentEquals(prefix, Files.readAllBytes(part))
                assertContentEquals(source, input.readBytes())
                assertContentEquals(byteArrayOf(1), Files.readAllBytes(live))
                checkPeer()
            }
            // Only the inspected path moves. An existing destination must survive.
            assertFailsWith<FileAlreadyExistsException> { Files.move(part, occupied) }
            Files.move(part, recovered)
            assertEquals(emptyList(), output.list()?.toList())
            assertEquals("unrelated", Files.readString(occupied))
            assertContentEquals(prefix, Files.readAllBytes(recovered))
            checkPeer()
            writer.write(2)
        }
        assertContentEquals(byteArrayOf(1, 2), Files.readAllBytes(live))
        Files.move(live, inspection.resolve(live.fileName))
        println("inspected=${input.name} prefix=${prefix.size} blocked=2 peerWriter=2")
    }

    private fun failCopy(input: File, output: File, text: String) {
        val padded = text + " ".repeat(4096)
        input.writeText(padded)
        val process = ProcessBuilder(
            "bash", "-c", "trap '' XFSZ && ulimit -f 1 && exec \"\$@\"", "copy",
            File(System.getProperty("java.home"), "bin/java").path, "-XX:-UsePerfData", "-Xmx64m",
            "-cp", System.getProperty("java.class.path"), LimitedCopy::class.java.name, input.path, output.path,
        ).redirectErrorStream(true).start()
        val log = process.inputStream.bufferedReader().use { it.readText() }
        assertEquals(0, process.waitFor(), log)
        print(log)
        assertContentEquals(padded.toByteArray(), input.readBytes())
        assertEquals(emptyList(), output.list()?.toList(), "Partial output for ${input.name}")
    }

    private fun recover(vararg failuresInPair: String, failure: Failure = Failure.MISSING) {
        val work = File(System.getProperty("rehearsal.work"))
        val root = work.resolve("recovery")
        val prefix = when (failure) {
            Failure.MISSING -> "build"
            Failure.PARTIAL -> "build-limited"
            Failure.ABANDONED -> "build-abandoned"
        }
        val build = root.resolve((listOf(prefix) + failuresInPair).joinToString("-"))
        val inputs = build.resolve("inputs").apply { mkdirs() }
        val classes = build.resolve("classes")
        val cache = build.resolve("cache")
        val snapshots = ClasspathSnapshotFiles(emptyList(), build.resolve("snapshots").apply { mkdirs() })
        val staged = actions.keys.associateWith { build.resolve("generated/rehearsal/$it/$it.kt") }
        val sources = staged.values + root.resolve("src/RehearsalBuild.kt")
        fun inventory(dir: File) = dir.walk().filter { it.extension == "class" }
            .associate { it.relativeTo(dir).invariantSeparatorsPath to it.readBytes() }
        val fresh = inventory(work.resolve("hub"))
        val iterations = mutableListOf<Triple<Boolean, Set<File>, ExitCode>>()
        val reporter = object : ICReporter by DoNothingICReporter {
            override fun reportCompileIteration(
                incremental: Boolean, sourceFiles: Collection<File>, exitCode: ExitCode,
            ) {
                iterations += Triple(incremental, sourceFiles.toSet(), exitCode)
            }
        }
        fun compile(
            changed: List<File>? = null,
            dirty: List<File> = changed ?: sources,
            broken: File? = null,
        ): Map<String, File> {
            val expected = if (broken == null) ExitCode.OK else ExitCode.COMPILATION_ERROR
            val args = K2JVMCompilerArguments().apply {
                noStdlib = true
                noReflect = true
                classpath = System.getProperty("rehearsal.stdlib")
                destination = classes.path
                moduleName = "main"
                jvmTarget = "17"
                incrementalCompilation = true
                reportOutputFiles = true
            }
            val log = ByteArrayOutputStream()
            val diagnostics = PrintingMessageCollector(PrintStream(log), MessageRenderer.PLAIN_FULL_PATHS, false)
            val emissions = mutableListOf<Pair<String, List<File>>>()
            val syntaxErrors = mutableSetOf<String>()
            val messages = object : MessageCollector by diagnostics {
                override fun report(
                    severity: CompilerMessageSeverity,
                    message: String,
                    location: CompilerMessageSourceLocation?,
                ) {
                    if (severity != CompilerMessageSeverity.OUTPUT) {
                        if (severity.isError && message.contains("syntax error", ignoreCase = true)) {
                            syntaxErrors += location?.path.orEmpty()
                        }
                        return diagnostics.report(severity, message, location)
                    }
                    val output = requireNotNull(OutputMessageUtil.parseOutputMessage(message))
                    val file = requireNotNull(output.outputFile)
                    if (file.extension == "class") {
                        val path = file.relativeTo(classes).invariantSeparatorsPath
                        emissions += path to output.sourceFiles.toList()
                    }
                }
            }
            val runner = IncrementalJvmCompilerRunner(
                cache, BuildReporter(reporter, DoNothingBuildMetricsReporter), listOf(classes, cache),
                ClasspathChanges.ClasspathSnapshotEnabled.IncrementalRun.NoChanges(snapshots),
            )
            val changes = if (changed == null) ChangedFiles.Unknown else
                ChangedFiles.DeterminableFiles.Known(changed, emptyList())
            iterations.clear()
            val result = runner.compile(sources, args, messages, changes, FileLocations(root, build))
            assertEquals(expected, result, log.toString())
            assertEquals(setOfNotNull(broken?.path), syntaxErrors, log.toString())
            // Throwing in a compiler callback can itself trigger a fallback.
            val duplicates = emissions.groupingBy { it.first }.eachCount().filterValues { it > 1 }
            assertTrue(duplicates.isEmpty(), "Repeated outputs $duplicates in $iterations")
            assertEquals(listOf(Triple(changed != null, dirty.toSet(), expected)), iterations)
            return emissions.associate { (path, files) -> path to files.single() }
        }

        val originals = staged.keys.associateWith { root.resolve("src/$it.kt").readText() }
        fun stage(name: String, text: String = originals.getValue(name)) {
            val input = inputs.resolve("$name.kt")
            val output = staged.getValue(name)
            input.writeText(text)
            actions.getValue(name)(input, output.parentFile)
            assertContentEquals(input.readBytes(), output.readBytes())
        }
        for (name in staged.keys) stage(name)
        val cleanOwners = compile()
        assertEquals(fresh.keys, cleanOwners.keys)
        for ((name, text) in originals) {
            val declaration = if (name == "JumpLink") "internal object $name" else "public class $name"
            val old = text.replaceFirst(declaration, "@Deprecated(\"fixture\")\n$declaration")
            stage(name, "$old\ninternal class Obsolete$name { class Nested }\n")
        }
        val edited = compile(staged.values.toList())
        val owners = cleanOwners.filterValues { it !in staged.values } + edited
        val initial = inventory(classes)
        assertEquals(initial.keys, owners.keys)
        assertEquals(cleanOwners, owners.filterKeys { it in fresh })
        val obsolete = staged.keys.associateWith { name ->
            val path = fresh.keys.single { it.endsWith("/$name.class") }
            assertTrue(!fresh.getValue(path).contentEquals(initial.getValue(path)), path)
            val pkg = path.substringBeforeLast('/')
            setOf("$pkg/Obsolete$name.class", "$pkg/Obsolete$name\$Nested.class")
        }
        assertEquals(obsolete.values.flatten().toSet(), initial.keys - fresh.keys)
        assertTrue(initial.keys.containsAll(fresh.keys))
        val paired = failuresInPair.isNotEmpty()
        val sequences = if (paired) listOf(failuresInPair.toList()) else staged.keys.map { listOf(it) }
        for (failures in sequences) {
            val edits = if (paired) staged else staged.filterKeys { it in failures }
            val dirty = edits.values.toList()
            val before = inventory(classes)
            val removed = edits.keys.flatMap { obsolete.getValue(it) }.toSet()
            val siblings = before.filterKeys { owners.getValue(it) !in dirty }
            fun checkValidPeer(name: String) {
                for ((peer, file) in edits - name) {
                    val expected = originals.getValue(peer).toByteArray()
                    assertContentEquals(expected, inputs.resolve(file.name).readBytes(), peer)
                    assertContentEquals(expected, file.readBytes(), peer)
                }
            }
            fun checkSurvivors(name: String) {
                checkValidPeer(name)
                val failed = inventory(classes)
                assertEquals(siblings.keys, failed.keys)
                for ((path, bytes) in siblings) assertContentEquals(bytes, failed[path], path)
            }
            for ((index, name) in failures.withIndex()) {
                val broken = staged.getValue(name)
                val changed = if (name == failures.getOrNull(index - 1)) {
                    // Fail staging between edits. Do not restage or resubmit the valid peer.
                    val input = inputs.resolve("$name.kt")
                    when (failure) {
                        Failure.PARTIAL -> failCopy(input, broken.parentFile, originals.getValue(name))
                        Failure.ABANDONED -> abandonedCopy(input, broken, (edits - name).values.single()) {
                            checkSurvivors(name)
                        }
                        Failure.MISSING -> {
                            assertTrue(input.delete())
                            val error = assertFailsWith<IllegalStateException> {
                                actions.getValue(name)(input, broken.parentFile)
                            }
                            assertTrue(input.name in error.message.orEmpty())
                        }
                    }
                    assertFalse(broken.exists())
                    checkSurvivors(name)
                    val reason = failure.name.lowercase()
                    println("$reason=$name kept=${(edits.keys - name).single()} classes=${siblings.size}")
                    listOf(broken)
                } else {
                    for (other in edits.keys - name) stage(other)
                    dirty
                }
                stage(name, originals.getValue(name) + "\ninternal class Broken$name$index {\n")
                assertEquals(emptyMap(), compile(changed, dirty, broken))
                checkSurvivors(name)
                println("broken=$name changed=${changed.map { it.name }} emitted=0 classes=${siblings.size}")
            }
            // Only the last broken file changes again. Its valid peer is still dirty.
            stage(failures.last())
            checkValidPeer(failures.last())
            val emitted = compile(listOf(staged.getValue(failures.last())), dirty)
            checkValidPeer(failures.last())
            assertEquals(cleanOwners.filterValues { it in dirty }, emitted)
            val repaired = inventory(classes)
            assertEquals(before.keys - removed, repaired.keys)
            for ((path, bytes) in siblings) assertContentEquals(bytes, repaired[path], path)
            println("failures=$failures repaired=${failures.last()} emitted=${emitted.size} " +
                "classes before=${before.size} repaired=${repaired.size}")
        }
        val final = inventory(classes)
        assertEquals(fresh.keys, final.keys)
        for ((path, bytes) in fresh) assertContentEquals(bytes, final[path], path)
    }
}
