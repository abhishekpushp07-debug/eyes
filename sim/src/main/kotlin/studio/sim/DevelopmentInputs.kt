package studio.sim

import studio.kernel.Outcome
import studio.kernel.Severity
import studio.script.compiler.checkSeason
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.compiler.read.TitleSource
import java.nio.file.Path

/** Use the compiler's checked, bound timeline. Development source positions stay outside runtime packs. */
internal object DevelopmentInputs {
    fun read(title: Path): Outcome<List<LoweredEpisode>> =
        ManifestReader.read(title).flatMap(ManifestRules::validate).flatMap(::lower)

    private fun lower(source: TitleSource): Outcome<List<LoweredEpisode>> {
        val seasons = source.manifest.seasons.map { checkSeason(source, it) }
        val problems = seasons.flatMap { it.problems }.distinct()
        if (problems.any { it.severity == Severity.ERROR }) return Outcome.Err(problems)
        return Outcome.Ok(seasons.flatMap { it.episodes }, problems)
    }
}
