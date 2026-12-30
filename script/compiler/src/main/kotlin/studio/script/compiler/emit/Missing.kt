package studio.script.compiler.emit

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.RoundRelease
import studio.script.compiler.bind.assets
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import java.nio.file.Files
import java.nio.file.Path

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
@Suppress("LongParameterList") // One row of the list.
public data class Need(
    val episode: Int,
    val kind: String,
    val id: String,
    val lacks: Set<Lack>,
    val place: SourceRef,
    /** Every season counts its episodes from one. The title itself has none. */
    val season: SeasonId? = null,
) {
    override fun toString(): String =
        "$place · $kind $id " + if (lacks.isEmpty()) "is ready" else lacks.joinToString(", ") { it.says }
}

/**
 * What keeps a release from being built, in the order of the story. A size is reported where it is measured. A yes of the
 * owner lets one stand-in of the [files] pass, as long as the file is the one he looked at.
 */
internal fun List<Need>.stops(
    round: RoundRelease = RoundRelease(),
    files: List<AssetFile> = emptyList(),
): List<Problem> =
    flatMap { need ->
        val seen = files.any { it.kind == need.kind && it.matches(need.id) && it.id to it.sha256 in round.yes }
        val passed = if (seen) setOf(Lack.LIMIT, Lack.STAND_IN) else setOf(Lack.LIMIT)
        (need.lacks - passed).map { lack ->
            Problem(ProblemCode.ASSET_MISSING, Severity.ERROR, "${lack.says}: ${need.kind} ${need.id}", need.place)
        }
    }

/** Everything a title shows or plays, in the order in which the player meets it. */
public class Missing(
    private val shelf: AssetManifest,
    private val record: (AssetFile) -> AssetRecord?,
) {
    private val large = shelf.places(ProblemCode.ASSET_TOO_LARGE)

    public fun needs(
        seasons: List<CheckedSeason>,
        packs: List<EpisodePack>,
    ): List<Need> {
        val places = seasons.flatMap { it.episodes }.associate { it.pack.header.place to it.sources.refs }
        val written =
            seasons
                .map { it.tree }
                .flatMap { tree ->
                    tree.episodes.map { episode ->
                        val story =
                            episode.bindings.overrides.file
                                ?.story
                        val refs = story?.assets().orEmpty().associate { (it.id to it.kind) to it.ref }
                        (tree.season.id to episode.number) to refs
                    }
                }.toMap()
        val order = seasons.map { it.tree.season.id }
        val met =
            packs.sortedWith(compareBy({ order.indexOf(it.header.season) }, { it.header.episode })).flatMap { pack ->
                val refs = places.getValue(pack.header.place)
                val tables = written[pack.header.place].orEmpty()
                pack.header.assetRefs.map { asset ->
                    pack.need(asset, asset.op?.let(refs::getOrNull) ?: tables[asset.id to asset.kind])
                }
            }
        return title(met) + met.distinctBy { it.kind to it.id }
    }

    /** The pictures of the phone itself: seen before the first line of the first episode. */
    private fun title(met: List<Need>): List<Need> {
        val unused = shelf.places(ProblemCode.ASSET_UNUSED)
        val absent = shelf.missing.filter { name -> met.none { it.id == name } }
        val files = shelf.files.filter { file -> file.path !in unused && met.none { file.matches(it.id) } }
        return absent.map { Need(TITLE, "file", it, setOf(Lack.FILE), SourceRef("title.toml", FIRST)) } +
            files.map { Need(TITLE, it.kind, it.id, lacks(it), SourceRef(it.path, FIRST)) }
    }

    private fun EpisodePack.need(
        asset: AssetRef,
        place: SourceRef?,
    ): Need {
        val file = shelf.files.firstOrNull { it.kind == asset.kind && it.matches(asset.id) }
        val lacks = if (file == null) setOf(Lack.FILE) else lacks(file)
        val silent = if (tells(asset)) emptySet() else setOf(Lack.WORDS)
        val at = place ?: SourceRef(asset.id, FIRST)
        return Need(header.episode, asset.kind, asset.id, lacks + silent, at, header.season)
    }

    private val PackHeader.place get() = season to episode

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
