package studio.sim

import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.TitleId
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
        ): Outcome<CompiledInputs> =
            readTitle(directory, recordDigest).flatMap { title ->
                val episodes = mutableListOf<EpisodePack>()
                for (season in title.manifest.seasons) {
                    val id = SeasonId.of(season.id.value).getOrNull() ?: return@flatMap invalid()
                    if (season.episodes.isEmpty()) continue
                    val path = directory.resolve(id.value)
                    if (!Files.isDirectory(path, NOFOLLOW_LINKS)) return@flatMap invalid()
                    for (episode in season.episodes) {
                        val result = readEpisode(title, path, id, episode.number, recordDigest)
                        if (result is Outcome.Err) return@flatMap result
                        episodes.add(requireNotNull(result.getOrNull()))
                    }
                }
                Outcome.Ok(CompiledInputs(title, episodes.toList()))
            }

        private fun readTitle(
            directory: Path,
            recordDigest: ((String) -> Unit)?,
        ): Outcome<TitlePack> {
            val titleId = TitleId.of(directory.fileName?.toString() ?: return invalid()).getOrNull() ?: return invalid()
            val header = bytes(directory.resolve("title.pack")) ?: return invalid()
            recordDigest?.invoke(Hash.sha256(header).hex)
            return PackReader.readTitle(header, titleId)
        }

        private fun readEpisode(
            title: TitlePack,
            directory: Path,
            season: SeasonId,
            number: Int,
            recordDigest: ((String) -> Unit)?,
        ): Outcome<EpisodePack> {
            val name = "e" + number.toString().padStart(DIGITS, '0') + ".pack"
            val bytes = bytes(directory.resolve(name)) ?: return invalid()
            recordDigest?.invoke(Hash.sha256(bytes).hex)
            val expected = PackExpectation(title.manifest.id, season, number, title.cast, title.release)
            return PackReader.read(bytes, expected)
        }

        private fun bytes(file: Path): ByteArray? =
            try {
                if (Files.isRegularFile(file, NOFOLLOW_LINKS)) {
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
