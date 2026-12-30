package studio.script.compiler.read

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.validate
import studio.script.compiler.resolve.PhoneCast
import studio.script.model.Cast
import studio.script.model.TitleManifest
import studio.script.model.phoneColorRoles
import java.io.IOException
import java.io.UncheckedIOException
import java.nio.file.Path
import kotlin.io.path.nameWithoutExtension

private const val FIRST_LINE = 1

/** Paths are resolved against titleDir. The source index refers only to the two manifests. */
public class TitleSource internal constructor(
    public val titleDir: Path,
    public val manifest: TitleManifest,
    // As cast.toml has it, before each phone gets its own conversations.
    public val written: Cast,
    private val refs: Map<String, SourceRef>,
    files: List<Path>,
) {
    public val scripts: List<Path> = files.filter { it.endsIn(".txt") || it.endsIn(".story") }
    internal val seeds: Path? = files.firstOrNull { it == titleDir.resolve("seeds.toml") }
    public val bindings: List<Path> = files.filter { it.endsIn(".bind.toml") }

    /** The files of book/ by name without extension, so book/facts.toml is "facts". */
    internal val book: Map<String, Path> =
        files.filter { it.parent == titleDir.resolve("book") }.associateBy { it.nameWithoutExtension }

    /** Null while the title is told on one phone. */
    internal val phones: PhoneCast? by lazy { PhoneCast.of(this) }

    /** On several phones, with a conversation for every heading on every phone. */
    public val cast: Cast get() = phones?.cast ?: written

    /** Keep all seasons of one compilation on the same validated directory snapshot. */
    internal val fileManifest: Outcome<TomlSource?> by lazy {
        val path = files.singleOrNull { it == titleDir.resolve("files.toml") }
        if (path == null) Outcome.Ok(null) else TomlSource.read(path)
    }

    /** A conversation that follows from the script has no line of its own in the cast. */
    internal fun ref(field: String): SourceRef = refs[field] ?: refs.getValue(field.substringBefore('['))

    private fun Path.endsIn(suffix: String): Boolean = fileName.toString().endsWith(suffix)
}

public object ManifestReader {
    private val decoder = Json { ignoreUnknownKeys = true }

    public fun readManifest(titleDir: Path): Outcome<TitleManifest> = title(titleDir).map { it.value }

    public fun read(titleDir: Path): Outcome<TitleSource> {
        val manifest = title(titleDir)
        val cast = readPart(titleDir.resolve("cast.toml"), Cast.serializer()) { it.validate() }
        return manifest.zip(cast).flatMap { (title, people) ->
            try {
                val files = TitleWalker.files(titleDir)
                val refs = title.refs + people.refs
                Outcome.Ok(TitleSource(titleDir, title.value, people.value, refs, files))
            } catch (error: IOException) {
                failure(error.message, title.refs.getValue("seasons"))
            } catch (error: UncheckedIOException) {
                failure(error.message, title.refs.getValue("seasons"))
            }
        }
    }

    private fun title(dir: Path): Outcome<Located<TitleManifest>> =
        readPart(dir.resolve("title.toml"), TitleManifest.serializer()) { it.validate(phoneColorRoles) }

    private fun <T> readPart(
        path: Path,
        serializer: DeserializationStrategy<T>,
        validateModel: (T) -> Outcome<T>,
    ): Outcome<Located<T>> =
        TomlSource.read(path).flatMap { source ->
            val file = path.fileName.toString()
            val refs = source.lines.mapValues { SourceRef(file, it.value) }
            val checked = validate { ManifestSchema(file, source, this).check(serializer.descriptor) }
            checked.flatMap {
                try {
                    val value = decoder.decodeFromJsonElement(serializer, source.data)
                    validateModel(value).located(refs, file)
                } catch (error: SerializationException) {
                    failure(error.message, SourceRef(file, FIRST_LINE))
                }
            }
        }

    private fun failure(
        message: String?,
        ref: SourceRef,
    ): Outcome.Err =
        Outcome.Err(listOf(Problem(ProblemCode.PARSE_VALUE_INVALID, Severity.ERROR, message.orEmpty(), ref)))

    private fun <T> Outcome<T>.located(
        refs: Map<String, SourceRef>,
        file: String,
    ): Outcome<Located<T>> {
        val problems =
            problemsOrEmpty().map { problem ->
                val field = problem.ref?.file.orEmpty()
                val ref = refs[field] ?: refs[field.substringBefore('.')] ?: SourceRef(file, FIRST_LINE)
                problem.copy(ref = ref)
            }
        return when (this) {
            is Outcome.Ok -> Outcome.Ok(Located(value, refs), problems)
            is Outcome.Err -> Outcome.Err(problems)
        }
    }

    private class Located<T>(
        val value: T,
        val refs: Map<String, SourceRef>,
    )
}
