package studio.script.compiler

import java.nio.file.Path
import studio.kernel.Outcome
import studio.script.compiler.ast.AstBuilder
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.*
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef

// No file or title access. The test enters at resolve with parser-produced episodes.
object Compiler {
    fun load(source: TitleSource, path: Path): Outcome<Unit> = error("unexpected file load")
}
class Input(val file: String, val lines: List<String>)
fun readLines(input: Unit): Outcome<Input> = error("unexpected file read")

internal fun linkedSeason(vararg scripts: String): SeasonTree {
    val files = scripts.mapIndexed { i, script ->
        val entry = EpisodeRef(i + 1, "ep${i + 1}")
        val raw = checkNotNull(EpisodeParser.parse(Lexer.lines(script), entry.file).getOrNull())
        SeasonEpisode(entry, checkNotNull(AstBuilder.build(raw).getOrNull()), emptyList())
    }
    return SeasonAssembler.resolve(
        TitleSource(Outcome.Ok(null)), SeasonDef(files.map { it.entry }), files, strict = true, pattern = null,
    )
}
