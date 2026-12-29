package studio.sim

import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.TitleId
import studio.script.compiler.CheckedSeason
import studio.script.compiler.emit.DraftTitle
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

/** Compiled inputs use the same checksum, API and invariant checks as a device. */
internal class CompiledInputs private constructor(
    val title: TitlePack,
    val episodes: List<EpisodePack>,
) {
    companion object {
        fun read(
            directory: Path,
            recordDigest: ((String) -> Unit)? = null,
        ): Outcome<CompiledInputs> {
            val titleId = TitleId.of(directory.fileName?.toString() ?: return invalid()).getOrNull() ?: return invalid()
            return read(titleId, recordDigest) { bytes(directory.resolve(it)) }
        }

        /** [bytes] is what lies under a name in the folder of the game, or null. */
        fun read(
            titleId: TitleId,
            recordDigest: ((String) -> Unit)? = null,
            bytes: (String) -> ByteArray?,
        ): Outcome<CompiledInputs> {
            val header = bytes("title.pack") ?: return invalid()
            recordDigest?.invoke(Hash.sha256(header).hex)
            return PackReader.readTitle(header, titleId).flatMap { title ->
                val episodes = mutableListOf<EpisodePack>()
                for (season in title.manifest.seasons) {
                    val id = SeasonId.of(season.id.value).getOrNull() ?: return@flatMap invalid()
                    if (season.episodes.isEmpty()) continue
                    for (episode in season.episodes) {
                        val name = "${id.value}/e" + episode.number.toString().padStart(DIGITS, '0') + ".pack"
                        val pack = bytes(name) ?: return@flatMap invalid()
                        recordDigest?.invoke(Hash.sha256(pack).hex)
                        val expected =
                            PackExpectation(title.manifest.id, id, episode.number, title.cast, title.release)
                        val result = PackReader.read(pack, expected)
                        if (result is Outcome.Err) return@flatMap result
                        episodes.add(requireNotNull(result.getOrNull()))
                    }
                }
                Outcome.Ok(CompiledInputs(title, episodes.toList()))
            }
        }

        private fun bytes(file: Path): ByteArray? =
            try {
                if (Files.isDirectory(file.parent, NOFOLLOW_LINKS) && Files.isRegularFile(file, NOFOLLOW_LINKS)) {
                    Files.newInputStream(file, NOFOLLOW_LINKS).use { input ->
                        input.readNBytes(MAX_PACK_BYTES.inc()).takeIf { it.size <= MAX_PACK_BYTES }
                    }
                } else {
                    null
                }
            } catch (_: IOException) {
                null
            }

        private fun invalid() =
            Outcome.Err(
                listOf(Problem(ProblemCode.PACK_INVARIANT, Severity.ERROR, "Missing or invalid simulation input")),
            )

        // PackEnvelope checks this same encoded limit after loading the bytes.
        private const val MAX_PACK_BYTES = 4 * 1024 * 1024
        private const val DIGITS = 2
    }
}

/** The packs of a draft with the lines of their source, which no pack holds. */
internal fun CompiledInputs.traced(draft: DraftTitle): List<LoweredEpisode> =
    episodes.map { pack ->
        val number = pack.header.episode
        val lines = draft.season(pack).episodes.single { it.pack.header.episode == number }.sources
        check(lines.refs.size == pack.ops.size) { "The steps of episode $number have lost their lines" }
        LoweredEpisode(pack, lines)
    }

internal fun DraftTitle.season(pack: EpisodePack): CheckedSeason =
    seasons.single { it.tree.season.id.value == pack.header.season.value }
