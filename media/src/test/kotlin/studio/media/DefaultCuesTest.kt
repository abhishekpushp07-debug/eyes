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
        assertEquals(15, files.size)
        for (file in files) {
            assertTrue(file.length() in 1..12_000L)
            checkFormat(file)
            val command =
                ProcessBuilder(
                    "ffmpeg",
                    "-nostdin",
                    "-v",
                    "error",
                    "-xerror",
                    "-i",
                    file.absolutePath,
                    "-f",
                    "s16le",
                    "pipe:1",
                ).redirectError(ProcessBuilder.Redirect.INHERIT).start()
            val size = command.inputStream.use { it.readBytes().size }
            assertEquals(0, command.waitFor())
            assertTrue(size in 1..19_200)
        }
    }

    private fun checkFormat(file: File) {
        val probe =
            ProcessBuilder(
                "ffprobe",
                "-v",
                "error",
                "-show_entries",
                "stream=codec_name,sample_rate,channels:format=format_name",
                "-of",
                "default=noprint_wrappers=1",
                file.absolutePath,
            ).redirectError(ProcessBuilder.Redirect.INHERIT).start()
        val fields = probe.inputStream.bufferedReader().use { it.readLines() }
        assertEquals(file.name, 0, probe.waitFor())
        assertEquals(
            file.name,
            listOf("channels=1", "codec_name=vorbis", "format_name=ogg", "sample_rate=24000"),
            fields.sorted(),
        )
    }
}
