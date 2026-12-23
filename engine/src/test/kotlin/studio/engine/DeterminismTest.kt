package studio.engine

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.script.model.CanonicalJson
import java.io.File
import java.net.URLClassLoader
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val RUNS = 1_000
private const val CROSS_PROCESS = 50
private const val CHILD_TIMEOUT_SECONDS = 60L
private const val OK_EXIT = 0
private val inputs = ListSerializer(Input.serializer())

internal class DeterminismTest {
    @Test
    fun reproducesEveryStepAndRepeatsFiftyJournalsInAnotherJvm() {
        val (title, pack) = sample()
        val childInputs = mutableListOf<String>()
        val childExpected = mutableListOf<String>()
        repeat(RUNS) { index ->
            val seed = index.toLong()
            val start = World.start(title, pack, seed = seed)
            val live = mutableListOf<String>()
            val journal = randomPlay(pack, start, seed) { live.add(WorldHash.of(it.world)) }
            var replay = Vm.run(pack, start)
            assertEquals(live.first(), WorldHash.of(replay.world), "seed $seed, initial world")
            journal.forEachIndexed { position, input ->
                replay = validStep(pack, replay.world, input)
                assertEquals(live[position.inc()], WorldHash.of(replay.world), "seed $seed, input $position")
            }
            if (index < CROSS_PROCESS) {
                childInputs.add("$seed\t${CanonicalJson.encode(inputs, journal).decodeToString()}")
                childExpected.add(live.last())
            }
        }
        assertEquals(childExpected, childHashes(childInputs))
        System.out.appendLine(
            "Determinism: $RUNS journals matched at every step; $CROSS_PROCESS matched in a fresh JVM",
        )
    }

    private fun childHashes(journals: List<String>): List<String> {
        val urls =
            generateSequence(javaClass.classLoader) { it.parent }
                .filterIsInstance<URLClassLoader>()
                .flatMap { it.getURLs().asSequence() }
                .filter { it.protocol == "file" }
                .map { File(it.toURI()).path }
        val classpath =
            (
                urls.toList() +
                    System.getProperty(
                        "java.class.path",
                    )
            ).distinct().joinToString(File.pathSeparator)
        val executable = File(System.getProperty("java.home"), "bin/java").path
        val process =
            ProcessBuilder(executable, "-cp", classpath, "studio.engine.DeterminismTestKt")
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start()
        return try {
            process.outputStream.bufferedWriter().use { writer -> journals.forEach { writer.appendLine(it) } }
            assertTrue(process.waitFor(CHILD_TIMEOUT_SECONDS, TimeUnit.SECONDS), "Determinism JVM timed out")
            assertEquals(OK_EXIT, process.exitValue())
            process.inputStream.bufferedReader().use { it.readLines() }
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }
}

/** Test-process entry point. Only canonical hashes are printed. */
internal fun main() {
    val (title, pack) = sample()
    System.`in`.bufferedReader().useLines { lines ->
        for (line in lines) {
            val seed = line.substringBefore('\t').toLong()
            val journal = Json.decodeFromString(inputs, line.substringAfter('\t'))
            var step = Vm.run(pack, World.start(title, pack, seed = seed))
            for (input in journal) step = validStep(pack, step.world, input)
            System.out.appendLine(WorldHash.of(step.world))
        }
    }
}
