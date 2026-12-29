package studio.script.compiler.emit

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.Overrides
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString

/** What the record beside a file, `<name>.asset.toml`, says of it. */
public data class AssetRecord(
    val licence: String?,
    val standIn: Boolean,
)

public enum class Lack(
    public val says: String,
) {
    FILE("has no file"),
    STAND_IN("is a stand-in"),
    LIMIT("is over its limit"),
    RECORD("has no record of where it comes from"),
    LICENCE("has no licence"),
    WORDS("has no words for somebody who cannot see or hear it"),
}

/** One thing the player meets and what it still lacks. Nothing lacking means it can ship. Episode 0 is the title itself. */
public data class Need(
    val episode: Int,
    val kind: String,
    val id: String,
    val lacks: Set<Lack>,
    val place: SourceRef,
) {
    override fun toString(): String =
        "${place.file}:${place.line} · $kind $id " +
            if (lacks.isEmpty()) "is ready" else lacks.joinToString(", ") { it.says }
}

/** What keeps a release from being built, in the order of the story. A size is reported where it is measured. */
internal fun List<Need>.stops(): List<Problem> =
    flatMap { need ->
        (need.lacks - Lack.LIMIT).map { lack ->
            Problem(ProblemCode.ASSET_MISSING, Severity.ERROR, "${lack.says}: ${need.kind} ${need.id}", need.place)
        }
    }

/** Everything a title shows or plays, in the order in which the player meets it. */
public class Missing(
    private val shelf: AssetManifest,
    private val asked: (String) -> SourceRef = { SourceRef(TITLE_FILE, FIRST) },
    private val record: (AssetFile) -> AssetRecord?,
) {
    private val large = shelf.places(ProblemCode.ASSET_TOO_LARGE)

    public fun needs(
        seasons: List<CheckedSeason>,
        packs: List<EpisodePack>,
    ): List<Need> {
        val places = seasons.flatMap { it.episodes }.associate { it.pack.header.episode to it.sources.refs }
        val bound = seasons.flatMap { it.tree.episodes }.associate { it.number to it.bindings.overrides }
        val met =
            packs.sortedBy { it.header.episode }.flatMap { pack ->
                val refs = places.getValue(pack.header.episode)
                val own = bound.getValue(pack.header.episode)
                val shown = pack.header.assetRefs.map { asset -> pack.need(asset, asset.op?.let(refs::getOrNull), own) }
                (shown + pack.cards(own)).sortedBy { it.place.line }
            }
        // Shown twice, the file is the same: only the words can be missing in one place and not in the other.
        val once = met.groupBy { it.kind to it.id }.values.map { all -> all.maxBy { it.lacks.size } }
        return title(met) + once
    }

    /** Pictures on cards come from the binding alone; no message carries them. */
    private fun EpisodePack.cards(bound: Overrides): List<Need> =
        bound.art.flatMap { (place, art) ->
            art.assets.map { need(AssetRef(it, "image", false, picture = art.pictureMetadata(it)), place, bound) }
        }

    /** The pictures of the phone itself: seen before the first line of the first episode. */
    private fun title(met: List<Need>): List<Need> {
        val unused = shelf.places(ProblemCode.ASSET_UNUSED)
        val absent = shelf.missing.filter { name -> met.none { it.id == name } }
        val files = shelf.files.filter { file -> file.path !in unused && met.none { file.matches(it.id) } }
        return absent.map { Need(TITLE, "file", it, setOf(Lack.FILE), asked(it)) } +
            files.map { Need(TITLE, it.kind, it.id, lacks(it), SourceRef(it.path, FIRST)) }
    }

    private fun EpisodePack.need(
        asset: AssetRef,
        place: SourceRef?,
        bound: Overrides,
    ): Need {
        val file = shelf.files.firstOrNull { it.kind == asset.kind && it.matches(asset.id) }
        val lacks = if (file == null) setOf(Lack.FILE) else lacks(file)
        val still =
            bound.models[place]
                ?.block
                ?.children("stills")
                ?.firstOrNull { it["asset"] == asset.id }
        val silent = if (still?.get("alt").isNullOrBlank() && !tells(asset)) setOf(Lack.WORDS) else emptySet()
        return Need(header.episode, asset.kind, asset.id, lacks + silent, place ?: SourceRef(asset.id, FIRST))
    }

    private fun EpisodePack.tells(asset: AssetRef): Boolean =
        when (asset.kind) {
            "image" -> !asset.picture?.alt.isNullOrBlank()
            "voice" -> !((asset.op?.let(ops::getOrNull) as? Op.Say)?.body as? Body.Media)?.transcript.isNullOrBlank()
            else -> true
        }

    private fun lacks(file: AssetFile): Set<Lack> {
        val told = record(file)
        return setOfNotNull(
            Lack.STAND_IN.takeIf { told?.standIn == true },
            Lack.LIMIT.takeIf { file.path in large },
            Lack.RECORD.takeIf { told == null },
            Lack.LICENCE.takeIf { told != null && told.licence.isNullOrBlank() },
        )
    }

    public companion object {
        private const val TITLE = 0
        private const val FIRST = 1
        private const val TITLE_FILE = "title.toml"

        public const val RECORD_FILE: String = ".asset.toml"

        /** Faults this list names itself, so they do not keep it from being written. */
        internal val told = setOf(ProblemCode.ASSET_MISSING, ProblemCode.ASSET_TOO_LARGE)

        /** All files of one thing share one record: `yard.mp4` and `yard.large.mp4` have `yard.asset.toml`. */
        public fun records(titleDir: Path): (AssetFile) -> AssetRecord? =
            { file ->
                val path = titleDir.resolve(file.path)
                val beside = path.resolveSibling(path.fileName.toString().substringBefore('.') + RECORD_FILE)
                if (Files.exists(beside)) read(beside) else null
            }

        /** The first line of a title that asks for a file, so that whoever makes it can see what it is for. */
        public fun lines(source: TitleSource): (String) -> SourceRef =
            { name ->
                val files = listOf(TITLE_FILE, "cast.toml").map(source.titleDir::resolve).filter(Files::exists)
                (files + source.bindings).firstNotNullOfOrNull { file ->
                    val line = Files.readAllLines(file).withIndex().firstOrNull { "\"$name\"" in it.value }
                    val path = source.titleDir.relativize(file).invariantSeparatorsPathString
                    line?.let { SourceRef(path, it.index + FIRST) }
                } ?: SourceRef(TITLE_FILE, FIRST)
            }

        /** A record nobody can read is no record. */
        private fun read(path: Path): AssetRecord? =
            TomlSource.read(path).getOrNull()?.let {
                AssetRecord(
                    it.string("licence"),
                    it.data["stand_in"].toString() == "true",
                )
            }

        private fun AssetManifest.places(code: ProblemCode): Set<String> =
            problems.filter { it.code == code }.mapNotNullTo(mutableSetOf()) { it.ref?.file }
    }
}
