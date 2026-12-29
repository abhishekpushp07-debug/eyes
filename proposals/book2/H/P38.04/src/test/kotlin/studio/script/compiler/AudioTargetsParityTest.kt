package studio.script.compiler

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Test
import studio.script.compiler.assets.AudioChecks
import studio.script.compiler.assets.AudioProvenance.Use

class AudioTargetsParityTest {
    @Test fun compareEveryBusWithOfflineIntake() {
        val path = Path.of(System.getProperty("audio.targets", "proposals/book2/H/P38.02/tools/audio/targets.toml"))
        // Accept only the current integer tables. Reject duplicate keys and unrecognised settings.
        val actual = mutableMapOf<String, MutableMap<String, Long>>()
        var section: MutableMap<String, Long>? = null
        for (raw in Files.readAllLines(path)) {
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty()) continue
            if (section == null && line.startsWith("ffmpeg_sha256 = ")) continue
            if (line.startsWith('[') && line.endsWith(']')) {
                section = mutableMapOf()
                require(actual.put(line.drop(1).dropLast(1), section) == null)
            } else {
                val key = line.substringBefore('=').trim()
                val value = line.substringAfter('=').trim().toLong()
                require(requireNotNull(section).put(key, value) == null)
            }
        }
        val targets = AudioChecks.intakeTargets()
        assertEquals(Use.entries.toSet(), targets.keys)
        val expected = targets.mapKeys { it.key.name.lowercase() }.mapValues { (_, target) ->
            buildMap {
                target.lufs?.let { put("lufs", it.longValueExact()) }
                put("peak", (target.cuePeak ?: target.peakExclusive).longValueExact())
                if (target.maxBytes != Long.MAX_VALUE) put("bytes", target.maxBytes)
            }
        }
        assertEquals(expected, actual)
    }
}
