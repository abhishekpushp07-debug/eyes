package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.SoundsBinding
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class SoundsBindingTest {
    @Test
    fun emptyAndAbsentTablesInheritEveryCue() {
        val installed = Fixtures.repoRoot().resolve("titles/tareekh")
        val map = assertNotNull(SoundsBinding.read(installed).getOrNull())
        assertEquals(null, map.overrides)
        assertEquals(COUNT, map.cues.size)
        assertEquals(setOf("room-tone", "crowd"), map.beds.keys)
        temporary { root ->
            assertEquals(map, SoundsBinding.read(root).getOrNull())
            Files.writeString(root.resolve("sounds.toml"), "")
            assertEquals(map, SoundsBinding.read(root).getOrNull())
            val typo = SoundsBinding.read(root, listOf("ui.recieve"))
            assertEquals(ProblemCode.BIND_CUE_UNKNOWN, typo.problemsOrEmpty().single().code)
        }
    }

    @Test
    fun oversizedBedIsRejectedBeforeDecoding() =
        temporary { root ->
            Files.write(root.resolve("assets/bed.ogg"), ByteArray(TOO_BIG))
            Files.writeString(root.resolve("sounds.toml"), "[bed.room]\nfile='bed.ogg'\nloopEndMs=30000\n")
            assertEquals(
                ProblemCode.ASSET_AUDIO_TOO_LARGE,
                SoundsBinding
                    .read(root)
                    .problemsOrEmpty()
                    .single()
                    .code,
            )
        }

    @Test
    fun cueUsesARealMonoVorbisAssetAndCannotEscapeTheTitle() =
        temporary { root ->
            val name = "sounds.toml"
            val cue = Fixtures.repoRoot().resolve("media/src/main/assets/cues/ui.pin.ogg")
            Files.copy(cue, root.resolve("assets/pin.ogg"))
            val config = "[cue.'ui.pin']\nfile='pin.ogg'\ngain=0.5\n[contact]\nfriend='ui.pin'\n"
            Files.writeString(root.resolve(name), config)
            val map = assertNotNull(SoundsBinding.read(root).getOrNull())
            assertNotNull(map.overrides)
            assertEquals(HALF, map.cues.getValue("ui.pin").gain)
            assertEquals("ui.pin", map.contacts["friend"])
            Files.writeString(root.resolve(name), config.replace("pin.ogg", "../pin.ogg"))
            assertEquals(
                ProblemCode.ASSET_INVALID,
                SoundsBinding
                    .read(root)
                    .problemsOrEmpty()
                    .single()
                    .code,
            )
        }

    private fun temporary(check: (Path) -> Unit) {
        val dir = Files.createTempDirectory("audio-binding-")
        try {
            Files.createDirectory(dir.resolve("assets"))
            check(dir)
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    private companion object {
        const val COUNT = 13
        const val HALF = 0.5f
        const val TOO_BIG = 700_001
    }
}
