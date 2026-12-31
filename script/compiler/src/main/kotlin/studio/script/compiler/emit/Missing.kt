package studio.script.compiler.emit

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.RoundRelease
import studio.script.compiler.bind.FieldSpecs
import studio.script.compiler.bind.NamedAsset
import studio.script.compiler.bind.Overrides
import studio.script.compiler.bind.assets
import studio.script.compiler.film.FilmRows
import studio.script.compiler.film.ShownFilms
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString

/** What the record beside a file, `<name>.asset.toml`, says of it. [speaker] is the id in the cast of who is heard. */
public data class AssetRecord(
    val licence: String?,
    val standIn: Boolean,
    val speaker: String? = null,
)

public enum class Lack(
    public val says: String,
) {
    FILE("has no file"),
    ROW("has no [[film]] in the binding file of its evening"),
    MOTION("does not move, and its line promises a moving picture"),
    STAND_IN("is a stand-in"),
    LIMIT("is over its limit"),
    RECORD("has no record of where it comes from"),
    LICENCE("has no licence"),
    SPEAKER("does not say who speaks"),
    VOICE("is spoken by somebody else"),
    WORDS("has no words for somebody who cannot see or hear it"),
    ;

    internal companion object {
        /** What the line lacks that shows the file, and not the file. */
        val ofItsLine = setOf(ROW, MOTION, VOICE, WORDS)
    }
}

/** One thing the player meets and what it still lacks. Without a lack it can ship. Episode 0 is the title itself. */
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
        "${place.file}:${place.line} · $kind $id " +
            if (lacks.isEmpty()) "is ready" else lacks.joinToString(", ") { it.says }
}

/**
 * What keeps a release from being built, in the order of the story. A size is reported where it is measured. A yes of
 * the owner lets one stand-in of the [files] pass, as long as the file is the one he looked at.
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
    private val asked: (String) -> SourceRef = { SourceRef(TITLE_FILE, FIRST) },
    private val record: (AssetFile) -> AssetRecord?,
) {
    private val large = shelf.places(ProblemCode.ASSET_TOO_LARGE)

    public fun needs(
        seasons: List<CheckedSeason>,
        packs: List<EpisodePack>,
        /** Whether the build has the episode of a need. One that is cut away asks for no words. */
        holds: (Need) -> Boolean = { true },
    ): List<Need> {
        // Episode 1 of the second season is another one than episode 1 of the first.
        val finished = packs.associateBy { it.header.season to it.header.episode }
        val met =
            seasons.flatMap { season ->
                val bound = season.tree.episodes.associate { it.number to it.bindings.overrides }
                // An app remembers the evenings of its season: a reel may show a film that an earlier one has brought.
                val brought = mutableSetOf<String>()
                season.episodes.flatMap { own ->
                    val header = own.pack.header
                    val pack = finished[header.season to header.episode]
                    brought += ShownFilms(own).names
                    pack?.shown(own, bound.getValue(header.episode), brought).orEmpty()
                }
            }
        // Shown twice, the file is the same. What its lines lack is named together, at the place that lacks most.
        val once =
            met.groupBy { it.kind to it.id }.values.map { all ->
                val asking = all.filter(holds).ifEmpty { all }
                val worst = asking.maxBy { it.lacks.size }
                worst.copy(lacks = asking.fold(worst.lacks) { lacks, need -> lacks + need.lacks })
            }
        return title(met) + once
    }

    /** What one episode shows, line by line of its script. An opening film comes first, last what only a table has. */
    private fun EpisodePack.shown(
        own: LoweredEpisode,
        bound: Overrides,
        brought: Set<String>,
    ): List<Need> {
        val films = ShownFilms(own)
        val messages = header.assetRefs.mapNotNull { file -> file.op?.let { need(file, own.sources.refs[it], bound) } }
        val tables =
            bound.file
                ?.assets()
                .orEmpty()
                .map { it.need(this, films, brought) }
        val (opening, later) = tables.partition { films.opens(it.id) }
        val (told, rest) = later.partition { films.line(it.id) != null }
        val rowless = messages.filter { Lack.ROW in it.lacks }.map { it.id }
        val script = messages + cards(bound).filterNot { it.id in films || it.id in rowless } + told
        return opening + script.sortedBy { it.place.line } + rest
    }

    /** Only a film says in its table what is to be seen and heard. For other tables their own rules ask. */
    private fun NamedAsset.need(
        pack: EpisodePack,
        films: ShownFilms,
        brought: Set<String>,
    ): Need {
        val file = shelf.files.firstOrNull { it.kind == kind && it.matches(id) }
        // The film for large screens and the views of a place are parts of it.
        val parts = shelf.files.filter { it == file || (it.serves(id) && !it.matches(id)) }
        val silent = kind == "clip" && films.silent(id, sounds = file != null && file.facts.channels >= FIRST)
        // A call looks in the evening that rings, a page of an app in the evenings before it too.
        val rowless = playsFrames() && !films.has(id) && (table == CALL || id !in brought)
        val lacks =
            setOfNotNull(
                Lack.FILE.takeIf { file == null },
                Lack.ROW.takeIf { rowless },
                Lack.WORDS.takeIf { silent },
            )
        return Need(
            pack.header.episode,
            kind,
            id,
            lacks + parts.flatMap(::lacks),
            films.line(id) ?: ref,
            pack.header.season,
        )
    }

    /** The row needs no other row, an order in the field counts its frames itself, and an answer shows nothing. */
    private fun NamedAsset.playsFrames() = kind == "clip" && !answer && table !in OWN_FRAMES

    /** Pictures on cards come from the binding alone; no message carries them. */
    private fun EpisodePack.cards(bound: Overrides): List<Need> =
        bound.art.flatMap { (place, art) ->
            art.assets.map { need(AssetRef(it, "image", false, picture = art.pictureMetadata(it)), place, bound) }
        }

    /** The pictures of the phone itself: seen before the first line of the first episode. */
    private fun title(met: List<Need>): List<Need> {
        val unused = shelf.places(ProblemCode.ASSET_UNUSED)
        val absent = shelf.missing.filter { name -> met.none { it.id == name } }
        val files = shelf.files.filter { file -> file.path !in unused && met.none { file.serves(it.id) } }
        return absent.map { Need(TITLE, "file", it, setOf(Lack.FILE), asked(it)) } +
            files.map { Need(TITLE, it.kind, it.id, lacks(it), SourceRef(it.path, FIRST)) }
    }

    private fun EpisodePack.need(
        asset: AssetRef,
        place: SourceRef,
        bound: Overrides,
    ): Need {
        val file = shelf.files.firstOrNull { it.kind == asset.kind && it.matches(asset.id) }
        val lacks = if (file == null) setOf(Lack.FILE) else lacks(file) + setOfNotNull(voice(asset, file))
        val still =
            bound.models[place]
                ?.block
                ?.children("stills")
                ?.firstOrNull { it["asset"] == asset.id }
        val silent = if (still?.get("alt").isNullOrBlank() && !tells(asset)) setOf(Lack.WORDS) else emptySet()
        // The line of a film asks only when its table does not.
        val row = setOfNotNull(Lack.ROW.takeIf { asset.kind == "clip" })
        val motion = setOfNotNull(Lack.MOTION.takeIf { file != null && promisesMotion(asset) && !file.moves() })
        return Need(header.episode, asset.kind, asset.id, lacks + row + motion + silent, place, header.season)
    }

    private fun EpisodePack.promisesMotion(asset: AssetRef): Boolean =
        ((asset.op?.let(ops::getOrNull) as? Op.Say)?.body as? Body.Media)?.kind == "video.loop"

    /** The bubble in the chat plays nothing else and says of any other file that it is not available. */
    private fun AssetFile.moves() = facts.durationMs in FIRST..LONGEST_LOOP_MS && size <= LOOP_BYTES

    /** A voice note is spoken by whoever sends it. Whose a forwarded one is, the script does not say. */
    private fun EpisodePack.voice(
        asset: AssetRef,
        file: AssetFile,
    ): Lack? {
        val line = asset.op?.let(ops::getOrNull) as? Op.Say
        val told = record(file)
        return when {
            asset.kind != "voice" || line == null || told == null -> null
            told.speaker.isNullOrBlank() -> Lack.SPEAKER
            told.speaker != line.from.value && !line.meta.forwarded -> Lack.VOICE
            else -> null
        }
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
        private const val CALL = "call"
        private const val LOOP_BYTES = 2_000_000L
        private const val LONGEST_LOOP_MS = 6_000L
        private val OWN_FRAMES = setOf(FilmRows.TABLE.name, FieldSpecs.TABLE.name)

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

        /** A record nobody can read is no record. Only a plain false, or nothing, says that a file is no stand-in. */
        private fun read(path: Path): AssetRecord? =
            TomlSource.read(path).getOrNull()?.let { told ->
                val standIn = told.keys.filter { it.filter(Char::isLetter).lowercase() == "standin" }
                AssetRecord(
                    told.string("licence"),
                    standIn.any { told.data[it].toString() != "false" },
                    told.string("speaker"),
                )
            }

        private fun AssetManifest.places(code: ProblemCode): Set<String> =
            problems.filter { it.code == code }.mapNotNullTo(mutableSetOf()) { it.ref?.file }
    }
}
