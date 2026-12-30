package studio.sim

import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import java.nio.file.Path
import kotlin.test.assertNotNull

/** A folder of a title compiled as it ships, read as a phone reads it. The info pages are only in these packs. */
internal class EmittedTitle(
    root: Path,
    out: Path,
) {
    val inputs: CompiledInputs =
        ManifestReader.read(root).let { checkNotNull(it.getOrNull()) { "${it.problemsOrEmpty()}" } }.let { source ->
            val made = Emitter.emit(source, out)
            val stops = made.problemsOrEmpty().filter { it.severity == Severity.ERROR }
            val read = CompiledInputs.read(assertNotNull(made.getOrNull(), "$stops"))
            assertNotNull(read.getOrNull(), "${read.problemsOrEmpty()}")
        }

    /** With the lines of the script beside them. */
    val episodes: List<LoweredEpisode> by lazy {
        val lines = checkNotNull(DevelopmentInputs.read(root).getOrNull())
        inputs.episodes.zip(lines) { pack, origin -> LoweredEpisode(pack, origin.sources) }
    }
}
