package verification

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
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

/** Each test keeps one compiler cache through failure and repair. Changes are supplied explicitly. */
class RehearsalRecoveryTest {
    @Test fun repairedRehearsalMatchesFreshClasses() = recover()
    @Test fun repairingJumpLinkAlsoRebuildsEditedStrip() = recover("JumpLink")
    @Test fun repairingStripAlsoRebuildsEditedLink() = recover("RehearsalStrip")

    private fun recover(brokenInPair: String? = null) {
        val work = File(System.getProperty("rehearsal.work"))
        val root = work.resolve("recovery")
        val build = root.resolve(if (brokenInPair == null) "build" else "build-$brokenInPair")
        val inputs = build.resolve("inputs").apply { mkdirs() }
        val classes = build.resolve("classes")
        val cache = build.resolve("cache")
        val snapshots = ClasspathSnapshotFiles(emptyList(), build.resolve("snapshots").apply { mkdirs() })
        val actions = mapOf("JumpLink" to ::stageJumpLink, "RehearsalStrip" to ::stageRehearsalStrip)
        val staged = actions.keys.associateWith { build.resolve("generated/rehearsal/$it/$it.kt") }
        val sources = staged.values + root.resolve("src/RehearsalBuild.kt")
        fun inventory(dir: File) = dir.walk().filter { it.extension == "class" }
            .associate { it.relativeTo(dir).invariantSeparatorsPath to it.readBytes() }
        val fresh = inventory(work.resolve("hub"))
        val iterations = mutableListOf<Triple<Boolean, Set<File>, ExitCode>>()
        val reporter = object : ICReporter by DoNothingICReporter {
            override fun reportCompileIteration(incremental: Boolean, sourceFiles: Collection<File>, exitCode: ExitCode) {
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
            val emitted = mutableMapOf<String, File>()
            val messages = object : MessageCollector by diagnostics {
                override fun report(
                    severity: CompilerMessageSeverity,
                    message: String,
                    location: CompilerMessageSourceLocation?,
                ) {
                    if (severity != CompilerMessageSeverity.OUTPUT) {
                        return diagnostics.report(severity, message, location)
                    }
                    val output = requireNotNull(OutputMessageUtil.parseOutputMessage(message))
                    val file = requireNotNull(output.outputFile)
                    if (file.extension == "class") {
                        val path = file.relativeTo(classes).invariantSeparatorsPath
                        check(emitted.put(path, output.sourceFiles.single()) == null) { "Duplicate class $path" }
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
            assertEquals(Triple(changed != null, dirty.toSet(), expected), iterations.single())
            if (broken != null) {
                assertTrue(log.toString().lineSequence().any {
                    broken.path in it && "syntax error" in it
                }, log.toString())
            }
            return emitted
        }

        val originals = staged.keys.associateWith { root.resolve("src/$it.kt").readText() }
        fun stage(name: String, text: String = originals.getValue(name)) {
            val input = inputs.resolve("$name.kt")
            val output = staged.getValue(name)
            input.writeText(text)
            actions.getValue(name)(input, output.parentFile)
            assertContentEquals(input.readBytes(), output.readBytes())
        }
        for ((name, text) in originals) {
            val declaration = if (name == "JumpLink") "internal object $name" else "public class $name"
            val old = text.replaceFirst(declaration, "@Deprecated(\"fixture\")\n$declaration")
            stage(name, "$old\ninternal class Obsolete$name { class Nested }\n")
        }
        val owners = compile()
        val initial = inventory(classes)
        assertEquals(initial.keys, owners.keys)
        val obsolete = staged.keys.associateWith { name ->
            val path = fresh.keys.single { it.endsWith("/$name.class") }
            assertTrue(!fresh.getValue(path).contentEquals(initial.getValue(path)), path)
            val pkg = path.substringBeforeLast('/')
            setOf("$pkg/Obsolete$name.class", "$pkg/Obsolete$name\$Nested.class")
        }
        assertEquals(obsolete.values.flatten().toSet(), initial.keys - fresh.keys)
        assertTrue(initial.keys.containsAll(fresh.keys))
        for ((name, source) in staged) {
            if (brokenInPair != null && name != brokenInPair) continue
            val edits = if (brokenInPair == null) mapOf(name to source) else staged
            val dirty = edits.values.toList()
            val before = inventory(classes)
            val removed = edits.keys.flatMap { obsolete.getValue(it) }.toSet()
            val siblings = before.filterKeys { owners.getValue(it) !in dirty }
            for (other in edits.keys - name) stage(other)
            stage(name, originals.getValue(name) + "\ninternal class Broken$name {\n")
            assertEquals(emptyMap(), compile(dirty, broken = source))
            val failed = inventory(classes)
            assertEquals(siblings.keys, failed.keys)
            stage(name)
            // Only the repaired file changed again. The compiler must remember its valid peer.
            val emitted = compile(listOf(source), dirty)
            assertEquals(owners.filter { (path, owner) -> owner in dirty && path in fresh }, emitted)
            val repaired = inventory(classes)
            assertEquals(before.keys - removed, repaired.keys)
            for ((path, bytes) in siblings) {
                assertContentEquals(bytes, failed[path], path)
                assertContentEquals(bytes, repaired[path], path)
            }
            println("broken=$name dirty=${dirty.map { it.name }} emitted=${emitted.size} " +
                "classes before=${before.size} failed=${failed.size} repaired=${repaired.size}")
        }
        val final = inventory(classes)
        assertEquals(fresh.keys, final.keys)
        for ((path, bytes) in fresh) assertContentEquals(bytes, final[path], path)
    }
}
