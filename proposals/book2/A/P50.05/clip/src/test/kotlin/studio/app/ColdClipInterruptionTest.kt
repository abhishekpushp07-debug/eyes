package studio.app

import java.io.File
import java.nio.file.Files
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import studio.apps.evidence.PausedViewer
import studio.kernel.AssetId
import studio.media.video.ClipLeaseProbe
import studio.media.video.api.PlaybackState

class ColdClipInterruptionTest {
    @Test fun freshDecoderStartsAtThePausedFrame() = interrupt("decoder")
    @Test fun unavailableDecoderUsesSilentStills() = interrupt("stills")
    @Test fun unrelatedRouteOrRevisionStartsCoveredAtZero() = interrupt("identity")

    @Test fun closedViewerCannotOverwriteTheNextRevision() {
        val file = Files.createTempFile("revision-", ".bin").toFile()
        try {
            val old = ClipProcess.pause(ClipLeaseProbe())
            old.close()
            val current = ClipProcess.pause(ClipLeaseProbe())
            current.persist(file, "route-a", 8)
            current.close()
            val saved = file.readBytes()
            assertFailsWith<IllegalStateException> { old.persist(file, "route-a", 7) }
            assertContentEquals(saved, file.readBytes())
        } finally {
            Files.deleteIfExists(file.toPath())
        }
    }

    private fun interrupt(mode: String) {
        val trial = interruptionTrials().single {
            it.point == InterruptionPoint(null, CheckpointKind.PAUSED_CLIP) && it.interruption == Interruption.KILL
        }
        val file = Files.createTempFile("paused-", ".bin").toFile()
        fun child(action: String) = ProcessBuilder(
            File(System.getProperty("java.home"), "bin/java").path,
            "-XX:-UsePerfData", "-XX:ActiveProcessorCount=1", "-Xmx80m",
            "-Djava.io.tmpdir=" + System.getProperty("java.io.tmpdir"),
            "-cp", System.getProperty("java.class.path"), ClipProcess::class.java.name, action, file.path,
        ).redirectError(ProcessBuilder.Redirect.INHERIT)

        try {
            val writer = child("write").start()
            try {
                val signal = CompletableFuture.supplyAsync { writer.inputStream.bufferedReader().readLine() }
                assertEquals("saved", signal.get(15, SECONDS))
                assertTrue(writer.isAlive)
            } finally {
                writer.destroyForcibly()
                assertTrue(writer.waitFor(15, SECONDS))
            }
            assertTrue(writer.exitValue() != 0, "$trial writer returned normally")
            val before = file.readBytes()
            val reader = child(mode).redirectOutput(ProcessBuilder.Redirect.INHERIT).start()
            try {
                assertTrue(reader.waitFor(15, SECONDS))
                assertEquals(0, reader.exitValue())
            } finally {
                if (reader.isAlive) reader.destroyForcibly().waitFor(15, SECONDS)
            }
            assertContentEquals(before, file.readBytes())
        } finally {
            Files.deleteIfExists(file.toPath())
        }
    }
}

private object ClipProcess {
    @JvmStatic fun main(args: Array<String>) {
        val file = File(args[1])
        when (val action = args[0]) {
            "write" -> {
                val host = ClipLeaseProbe()
                val viewer = pause(host)
                viewer.persist(file, "route-a", 7)
                host.quiet(4_608)
                println("saved")
                System.out.flush()
                System.`in`.read()
                error("Writer survived")
            }
            "identity" -> {
                val host = ClipLeaseProbe()
                val clip = host.clip
                for ((item, route, revision) in listOf(
                    Triple(clip, "route-b", 7),
                    Triple(clip, "route-a", 8),
                    Triple(clip.copy(assetId = AssetId("other")), "route-a", 7),
                    Triple(clip.copy(fps = 25), "route-a", 7),
                    Triple(clip.copy(frameCount = 119), "route-a", 7),
                )) {
                    val fresh = PausedViewer.restore(host, item, file, route, revision)
                    assertEquals(-1, fresh.draw(51))
                    assertEquals(0, fresh.draw(0))
                    host.quiet(0, 0)
                    fresh.close()
                    host.closed()
                }
            }
            "decoder", "stills" -> {
                val host = ClipLeaseProbe()
                val restored = PausedViewer.restore(host, host.clip.copy(hasLarge = false), file, "route-a", 7)
                assertEquals(-1, restored.draw(0))
                restored.toggle()
                host.advance(60_000)
                host.quiet(0, 0)
                assertEquals(PlaybackState.Paused(51), restored.state)
                assertEquals(51, restored.draw(51))
                val result = finish(host, restored, action == "stills", cold = true)
                val control = ClipLeaseProbe()
                val expected = finish(control, pause(control), stills = false, cold = false)
                assertEquals(listOf(51, 63, 119), expected)
                assertEquals(expected, result)
            }
            else -> error("Unknown clip process")
        }
    }

    fun pause(host: ClipLeaseProbe): PausedViewer {
        val viewer = PausedViewer(host, host.clip)
        assertEquals(0, viewer.draw(0))
        viewer.toggle()
        host.playing(1, false)
        host.advance(2_125)
        assertEquals(51, viewer.draw())
        viewer.toggle()
        assertEquals(PlaybackState.Paused(51), viewer.state)
        return viewer
    }

    private fun finish(host: ClipLeaseProbe, viewer: PausedViewer, stills: Boolean, cold: Boolean): List<Int> {
        host.advance(1_000)
        val paused = viewer.draw()
        host.quiet(if (cold) 0L else 4_608L, if (cold) 0 else 1)
        if (stills) host.refuseDecoder()
        viewer.toggle()
        host.playing(1, stills, start = if (stills) -1 else if (cold) 51 else 0)
        host.picture(51, if (stills) 48 else 51)
        host.advance(500)
        val next = viewer.draw()
        host.picture(63, if (stills) 72 else 63)
        host.advance(5_000)
        val end = viewer.draw()
        assertEquals(PlaybackState.Ended, viewer.state)
        host.picture(119, if (stills) 96 else 119)
        viewer.close()
        host.closed()
        return listOf(paused, next, end)
    }
}
