package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.SoundsBinding
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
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
    fun stageKeysResolveToTheirOwnersAndOnlyLocalMediaEnterTheManifest() =
        temporary { root ->
            val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
            for (name in listOf("title.toml", "cast.toml")) Files.copy(mini.resolve(name), root.resolve(name))
            val bindings = Files.createDirectories(root.resolve("seasons/s1")).resolve("e1.bind.toml")
            val stage = "[[stage]]\ncue='sting.removed'\nambient='room-tone'\n[[stage]]\ncue='ui.pin'\nambient='none'\n"

            fun collect() = AssetManifest.collect(assertNotNull(ManifestReader.read(root).getOrNull()))
            val before = collect().missing
            Files.writeString(bindings, stage)
            assertEquals(before, collect().missing)
            val cue = Fixtures.repoRoot().resolve("media/src/main/assets/cues/ui.pin.ogg")
            val file = Files.createDirectories(root.resolve("assets/audio/cue")).resolve("local.ogg")
            Files.copy(cue, file)
            Files.writeString(root.resolve("sounds.toml"), "[cue.'ui.pin']\nfile='audio/cue/local.ogg'\n")
            assertEquals(emptyList(), collect().problems.filter { it.code == ProblemCode.ASSET_UNUSED })
            Files.delete(file)
            assertEquals(
                true,
                collect().problems.any {
                    it.code == ProblemCode.ASSET_MISSING &&
                        "local.ogg" in it.message
                },
            )
            Files.writeString(root.resolve("sounds.toml"), "")
            Files.writeString(bindings, stage.replace("room-tone", "not-a-bed"))
            assertEquals(true, collect().problems.any { it.code == ProblemCode.BIND_CUE_UNKNOWN })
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

    @Test
    fun heartbeatPolicySurvivesTheBindingAndRejectsTypos() =
        temporary { root ->
            val file = root.resolve("sounds.toml")
            for (mode in listOf("auto", "bound", "off")) {
                Files.writeString(file, "[heartbeat]\nmode = '$mode'\n")
                val map = assertNotNull(SoundsBinding.read(root).getOrNull())
                assertEquals("{\"mode\":\"$mode\"}", map.overrides?.get("heartbeat").toString())
                assertEquals(COUNT, map.cues.size)
            }
            for (entry in listOf("mode = 'always'", "mode = false", "mood = 'auto'", "mode = 'off'\nextra = 1")) {
                Files.writeString(file, "[heartbeat]\n$entry\n")
                val errors = SoundsBinding.read(root).problemsOrEmpty()
                assertEquals(ProblemCode.ASSET_INVALID, errors.single().code)
            }
        }

    @Test
    fun effectsWithoutAudioFilesReachTheVerifiedEpisode() =
        temporary { root ->
            val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
            check(mini.toFile().copyRecursively(root.toFile()))
            Files.writeString(root.resolve("sounds.toml"), "[heartbeat]\nmode = 'bound'\n[tension]\nrampMs = 900\n")
            val title = assertNotNull(ManifestReader.read(root).getOrNull())
            val season = title.manifest.seasons.first()
            val expected = PackExpectation(title.manifest.id, season.id, season.episodes.first().number, title.cast)
            val result = Emitter.prepare(title, CompileOptions())
            val bytes = assertNotNull(result.files["s1/e01.pack"])
            val episode = assertNotNull(PackReader.read(bytes, expected).getOrNull())
            val sounds = assertNotNull(episode.direction["sounds"])
            assertEquals("""{"mode":"bound"}""", sounds["heartbeat"].toString())
            assertEquals("""{"rampMs":900}""", sounds["tension"].toString())
        }

    @Test
    fun tensionRampMustFitAnIntegerDuration() =
        temporary { root ->
            val file = root.resolve("sounds.toml")
            Files.writeString(file, "[tension]\nrampMs = 0\n")
            assertNotNull(SoundsBinding.read(root).getOrNull())
            for (invalid in listOf("-1", "0.5", "'800'", "2147483648")) {
                Files.writeString(file, "[tension]\nrampMs = $invalid\n")
                val errors = SoundsBinding.read(root).problemsOrEmpty()
                assertEquals(ProblemCode.ASSET_INVALID, errors.single().code)
            }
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
