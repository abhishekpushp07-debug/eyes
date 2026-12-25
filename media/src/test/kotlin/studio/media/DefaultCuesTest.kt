package studio.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@Suppress("MagicNumber") // Fixed encoded and decoded byte budgets.
internal class DefaultCuesTest {
    @Test
    fun shippedCuesDecodeToBoundedMonoAudio() {
        val src = File("src/main/assets/cues")
        val folder = if (src.isDirectory) src else File("media/src/main/assets/cues")
        val files = folder.listFiles { f -> f.extension == "ogg" }.orEmpty()
        assertEquals(13, files.size)
        for (file in files) {
            assertTrue(file.length() in 1..12_000L)
            val command =
                ProcessBuilder(
                    "ffmpeg",
                    "-nostdin",
                    "-v",
                    "error",
                    "-xerror",
                    "-i",
                    file.absolutePath,
                    "-ac",
                    "1",
                    "-ar",
                    "24000",
                    "-f",
                    "s16le",
                    "pipe:1",
                ).redirectError(ProcessBuilder.Redirect.INHERIT).start()
            val size = command.inputStream.use { it.readBytes().size }
            assertEquals(0, command.waitFor())
            assertTrue(size in 1..19_200)
        }
    }
}
