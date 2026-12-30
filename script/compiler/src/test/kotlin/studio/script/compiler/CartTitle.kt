package studio.script.compiler

import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.emit.writeTitle
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path

private const val ID = "p69"

/**
 * `titles/_fixtures/p69` as it was first written, and after its second look. The script stands there once and `after/`
 * is laid over it.
 */
internal object CartTitle {
    val folder: Path = Fixtures.repoRoot().resolve("titles/_fixtures/$ID")

    fun lay(
        out: Path,
        after: Boolean,
    ): TitleSource {
        val title = out.resolve(ID).toFile()
        val over = title.resolve("after")
        folder.toFile().copyRecursively(title)
        if (after) over.copyRecursively(title, overwrite = true)
        over.deleteRecursively()
        return checkNotNull(ManifestReader.read(title.toPath()).getOrNull())
    }

    fun build(source: TitleSource): PreparedTitle {
        val prepared = Emitter.prepare(source, CompileOptions())
        val broken = prepared.compilation.problems.filter { it.severity == Severity.ERROR }
        check(broken.isEmpty()) { broken.joinToString("\n") }
        return prepared
    }
}

/** Writes both as compiled titles, `before/p69` and `after/p69`, for whoever wants to play them. */
internal fun main(args: Array<String>) {
    val out = Path.of(args.single())
    val desk = Files.createTempDirectory("cart")
    for (after in listOf(false, true)) {
        val name = if (after) "after" else "before"
        val source = CartTitle.lay(desk.resolve(name), after)
        writeTitle(source, out.resolve(name), CartTitle.build(source))
    }
    desk.toFile().deleteRecursively()
}
