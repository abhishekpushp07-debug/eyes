package studio.script.compiler.read

import java.nio.file.Path
import studio.kernel.Outcome
import studio.script.model.TitleManifest

class TitleSource internal constructor(
    internal val fileManifest: Outcome<TomlSource?>,
    val titleDir: Path = Path.of("."),
    val scripts: List<Path> = emptyList(),
) {
    val manifest = TitleManifest()
    val cast = Unit
}
