package studio.script.compiler

import studio.kernel.Outcome
import studio.script.compiler.ast.AstBuilder
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.model.Vocab
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class AstFixture(
    val source: TitleSource,
    val episodes: List<EpisodeAst>,
) {
    val items: List<Item> = episodes.flatMap { it.items }

    companion object {
        fun load(path: String = "titles/tareekh"): AstFixture {
            val root = Fixtures.repoRoot().resolve(path)
            val source = assertNotNull(ManifestReader.read(root).getOrNull())
            val episodes =
                source.scripts.map { file ->
                    val relative = root.relativize(root.resolve(file)).toString().replace('\\', '/')
                    val result = parse(Files.readString(root.resolve(file)), relative, source.manifest.vocab)
                    assertTrue(result.problemsOrEmpty().isEmpty(), result.problemsOrEmpty().toString())
                    assertNotNull(result.getOrNull())
                }
            return AstFixture(source, episodes.sortedBy { it.number })
        }

        fun parse(
            text: String,
            file: String = "fixture.story",
            vocab: Vocab = Vocab(),
        ): Outcome<EpisodeAst> = EpisodeParser.parse(Lexer.lines(text), file, vocab).flatMap(AstBuilder::build)
    }
}
