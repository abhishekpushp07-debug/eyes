package studio.script.compiler

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.kernel.Severity
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.emit.writeTitle
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.words
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Op
import studio.script.model.pack.PackCodec
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmTable
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path

private const val ID = "p69"

/**
 * `titles/_fixtures/p69` as it was first written, and after its second look. The script stands there once and `after/`
 * is laid over it. Only the film has no row in a binding file yet and waits in `after/stand-in.json`. With `[[film]]` it
 * moves to `e1.bind.toml`, and [look] goes away.
 */
internal object CartTitle {
    val folder: Path = Fixtures.repoRoot().resolve("titles/_fixtures/$ID")
    private val more: StandIn by lazy { Json.decodeFromString(Files.readString(folder.resolve("after/stand-in.json"))) }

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

    fun build(
        source: TitleSource,
        after: Boolean,
    ): PreparedTitle {
        val prepared = Emitter.prepare(source, CompileOptions())
        val broken = prepared.compilation.problems.filter { it.severity == Severity.ERROR }
        check(broken.isEmpty()) { broken.joinToString("\n") }
        if (!after) return prepared
        val film = prepared.assets.files.find { it.id == more.film.id.value }
        val files = prepared.files.mapValues { (name, bytes) -> if (name == "title.pack") bytes else look(bytes, film) }
        return prepared.copy(files = files)
    }

    /** Every episode carries the film, and the one that says these words shows it there. */
    private fun look(
        bytes: ByteArray,
        film: AssetFile?,
    ): ByteArray =
        with(checkNotNull(PackCodec.V1.decode(bytes).getOrNull())) {
            val beat = ops.indices.firstOrNull { (ops[it] as? Op.Say)?.words().orEmpty().startsWith(more.shown) }
            val name = more.film.id.value
            val ref = beat?.let { AssetRef(name, "clip", placeholder = film == null, hash = film?.sha256, op = it) }
            val films = FilmTable.TABLE.run { mapOf(this.name to encode(FilmTable(listOf(more.film)))) }
            val shown = withAssets(header.release, header.assetRefs + listOfNotNull(ref))
            // As the compiler lays every table: only a picture stands outside the hash that keeps a saved game.
            if (FilmTable.TABLE.picture) shown.withTables(tables, films) else shown.withTables(tables + films)
        }.let(PackCodec.V1::encode)

    /** What `[[film]]` will say, and the first words of the message that the film hangs on. */
    @Serializable
    private class StandIn(
        val film: FilmDef,
        val shown: String,
    )
}

/** Writes both as compiled titles, `before/p69` and `after/p69`, for whoever wants to play them. */
internal fun main(args: Array<String>) {
    val out = Path.of(args.single())
    val desk = Files.createTempDirectory("cart")
    for (after in listOf(false, true)) {
        val name = if (after) "after" else "before"
        val source = CartTitle.lay(desk.resolve(name), after)
        writeTitle(source, out.resolve(name), CartTitle.build(source, after))
    }
    desk.toFile().deleteRecursively()
}
