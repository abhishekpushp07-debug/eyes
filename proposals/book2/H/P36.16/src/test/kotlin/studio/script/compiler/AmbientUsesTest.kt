package studio.script.compiler

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.report.MediaBudget
import studio.script.compiler.report.ambientUses
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader

internal class AmbientUsesTest {
    private val file = AssetFile(
        "assets/audio/voice/e1/tone.ogg", "voice", 47,
        "e7f86d3f77270e4c052531f123075a01091833a54d0e401f85e2fa22202b467f",
        AssetFacts(durationMs = 1000, channels = 1),
    )
    private val measured = MediaBudget.Asset(file.path, file.kind, file.size, file.sha256)
    private val registry = buildJsonObject {
        putJsonObject("bed") {
            putJsonObject("hum") {
                put("file", file.path.removePrefix("assets/"))
                put("loopEndMs", 1000)
                put("overlapMs", 250)
            }
        }
    }
    private val manifest = AssetManifest(listOf(file), emptySet(), emptyList())

    private fun pack(n: Int, name: String?, registry: JsonObject? = this.registry): EpisodePack {
        val header = PackHeader(TitleId("wave"), SeasonId("s1"), n, "E$n", StoryDate(2026, 1, n), "0")
        val direction = buildMap {
            if (registry != null) put("sounds", registry)
            if (name != null) put("stage.0", JsonObject(mapOf("ambient" to JsonPrimitive(name))))
        }
        return EpisodePack(header, listOf(Op.Narrate(listOf("0"))), direction = direction)
    }

    @Test fun chargeTheSelectedPathPerEpisodeAndPreserveItsNonSpeechUse() {
        val packs = listOf(pack(1, "hum"), pack(2, "hum"), pack(3, "none"), pack(4, null))
        val beds = packs.associate { it.header.episode to it.ambientUses(manifest) }
        check(beds == mapOf(1 to setOf(measured), 2 to setOf(measured), 3 to emptySet(), 4 to emptySet()))
        val spoken = mapOf(1 to listOf(measured), 3 to listOf(measured))
        val budget = MediaBudget(beds.mapValues { (n, ambient) -> spoken[n].orEmpty() + ambient })
        check(budget.rows.map { it.audio } == listOf(47L, 47L, 47L, 0L))
        check(budget.total == 141L)
        check(pack(1, "room-tone", null).ambientUses(manifest).isEmpty())
    }

    @Test fun requireAnExactUnambiguousMeasuredPath() {
        val episode = pack(2, "hum")
        val alias = file.copy(path = "assets/audio/voice/e2/tone.ogg")
        val twin = file.copy(path = "assets/audio/cue/hum.ogg", kind = "cue")
        check(episode.ambientUses(manifest.copy(files = listOf(twin, file))) == setOf(measured))
        for (files in listOf(
            listOf(alias), listOf(twin), listOf(file, file), listOf(file, alias.copy(sha256 = "0".repeat(64))),
            listOf(file.copy(kind = "image")),
        )) {
            assertThrows(IllegalArgumentException::class.java) { episode.ambientUses(manifest.copy(files = files)) }
        }
        assertThrows(IllegalArgumentException::class.java) { pack(2, "tone").ambientUses(manifest) }
        assertThrows(IllegalArgumentException::class.java) { pack(2, "hum", null).ambientUses(manifest) }
    }
}
