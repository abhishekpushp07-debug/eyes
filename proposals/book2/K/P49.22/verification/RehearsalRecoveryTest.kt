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
import org.jetbrains.kotlin.cli.common.messages.MessageRenderer
import org.jetbrains.kotlin.cli.common.messages.PrintingMessageCollector
import org.jetbrains.kotlin.incremental.ChangedFiles
import org.jetbrains.kotlin.incremental.ClasspathChanges
import org.jetbrains.kotlin.incremental.ClasspathSnapshotFiles
import org.jetbrains.kotlin.incremental.IncrementalJvmCompilerRunner
import org.jetbrains.kotlin.incremental.storage.FileLocations

/** One compiler cache for both failed edits and both repairs. Changes are supplied explicitly. */
class RehearsalRecoveryTest {
    @Test fun repairedRehearsalMatchesFreshClasses() {
        val work = File(System.getProperty("rehearsal.work"))
        val root = work.resolve("recovery")
        val build = root.resolve("build")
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
        fun compile(changed: File?, expected: ExitCode) {
            val args = K2JVMCompilerArguments().apply {
                noStdlib = true
                noReflect = true
                classpath = System.getProperty("rehearsal.stdlib")
                destination = classes.path
                moduleName = "main"
                jvmTarget = "17"
                incrementalCompilation = true
            }
            val log = ByteArrayOutputStream()
            val messages = PrintingMessageCollector(PrintStream(log), MessageRenderer.PLAIN_FULL_PATHS, false)
            val runner = IncrementalJvmCompilerRunner(
                cache, BuildReporter(reporter, DoNothingBuildMetricsReporter), listOf(classes, cache),
                ClasspathChanges.ClasspathSnapshotEnabled.IncrementalRun.NoChanges(snapshots),
            )
            val changes = if (changed == null) ChangedFiles.Unknown else
                ChangedFiles.DeterminableFiles.Known(listOf(changed), emptyList())
            iterations.clear()
            val result = runner.compile(sources, args, messages, changes, FileLocations(root, build))
            assertEquals(expected, result, log.toString())
            val files = if (changed == null) sources.toSet() else setOf(changed)
            assertEquals(Triple(changed != null, files, expected), iterations.single())
            if (expected == ExitCode.COMPILATION_ERROR) {
                val path = requireNotNull(changed).path
                assertTrue(log.toString().lineSequence().any {
                    path in it && "syntax error" in it
                }, log.toString())
            }
        }

        val originals = staged.keys.associateWith { root.resolve("src/$it.kt").readText() }
        fun stage(name: String, suffix: String) {
            val input = root.resolve("src/$name.kt")
            val output = staged.getValue(name)
            input.writeText(originals.getValue(name) + suffix)
            actions.getValue(name)(input, output.parentFile)
            assertContentEquals(input.readBytes(), output.readBytes())
        }
        for (name in staged.keys) stage(name, "\ninternal class Obsolete$name { class Nested }\n")
        compile(null, ExitCode.OK)
        val initial = inventory(classes)
        val obsolete = staged.keys.associateWith { name ->
            val pkg = fresh.keys.single { it.endsWith("/$name.class") }.substringBeforeLast('/')
            setOf("$pkg/Obsolete$name.class", "$pkg/Obsolete$name\$Nested.class")
        }
        assertEquals(obsolete.values.flatten().toSet(), initial.keys - fresh.keys)
        assertTrue(initial.keys.containsAll(fresh.keys))
        for ((name, source) in staged) {
            val before = inventory(classes)
            val removed = obsolete.getValue(name)
            val siblings = before.filterKeys {
                it !in removed && !it.endsWith("/$name.class") && "/$name\$" !in it
            }
            stage(name, "\ninternal class Broken$name {\n")
            compile(source, ExitCode.COMPILATION_ERROR)
            val failed = inventory(classes)
            assertEquals(siblings.keys, failed.keys)
            stage(name, "")
            compile(source, ExitCode.OK)
            val repaired = inventory(classes)
            assertEquals(before.keys - removed, repaired.keys)
            for ((path, bytes) in siblings) {
                assertContentEquals(bytes, failed[path], path)
                assertContentEquals(bytes, repaired[path], path)
            }
            println("$name classes before=${before.size} failed=${failed.size} repaired=${repaired.size}")
        }
        val final = inventory(classes)
        assertEquals(fresh.keys, final.keys)
        for ((path, bytes) in fresh) assertContentEquals(bytes, final[path], path)
    }
}
