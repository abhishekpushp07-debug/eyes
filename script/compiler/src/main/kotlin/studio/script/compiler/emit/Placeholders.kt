package studio.script.compiler.emit

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.ArtBinding
import studio.script.compiler.bind.InfoPages
import studio.script.compiler.bind.NamedAsset
import studio.script.compiler.bind.assets
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.film.ShownFilms
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.TitleSource
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.Op
import studio.script.model.ir.PictureDetails
import studio.script.model.ir.PictureMetadata
import studio.script.model.ir.PinDef

public object Placeholders {
    public fun resolve(
        source: TitleSource,
        season: CheckedSeason,
        assets: AssetManifest,
        release: Boolean = false,
        /** The last episode of the season in the build: a later one may lack files, and then it is none for players. */
        through: Int = Int.MAX_VALUE,
    ): Outcome<List<EpisodePack>> {
        val problems = mutableListOf<Problem>()
        val directory = source.fileDeclarations().getOrNull()
        val packs =
            season.episodes.map { lowered ->
                val header = lowered.pack.header
                require(header.title == source.manifest.id)
                val episode = season.tree.episodes.first { it.number == header.episode }
                val needed = release && header.episode <= through
                val resolver = MediaRefs(lowered, Anchors(season.tree, episode), assets, needed, problems)
                val info = InfoPages.forEpisode(source.cast, season.tree, episode)
                problems.addAll(info.problemsOrEmpty())
                val filed = directory?.pictures(season.tree, header.episode, source.phones).orEmpty()
                val pack =
                    lowered.pack
                        .withInfoPages(info.getOrNull().orEmpty().values)
                        .withAssets(needed, resolver.resolve(filed))
                pack.withContentHash(digest(pack.encode()))
            }
        return if (problems.any { it.severity == Severity.ERROR }) {
            Outcome.Err(problems)
        } else {
            Outcome.Ok(packs, problems)
        }
    }
}

private class MediaRefs(
    val lowered: LoweredEpisode,
    val anchors: Anchors,
    val assets: AssetManifest,
    val release: Boolean,
    val problems: MutableList<Problem>,
) {
    private val episode = anchors.episode
    private val overrides = episode.bindings.overrides
    private val refs = mutableListOf<AssetRef>()
    private val films = ShownFilms(lowered)

    /** A picture in [filed] is asked for by its name alone, so the one that a message or a table shows already is enough. */
    fun resolve(filed: List<NamedAsset>): List<AssetRef> {
        lowered.pack.ops.forEachIndexed { pc, op ->
            val ref = lowered.sources.refs[pc]
            when (op) {
                is Op.Say -> (op.body as? Body.Media)?.let { message(it, pc, ref) }
                is Op.Grant -> objectAssets(ref, pc)
                else -> Unit
            }
        }
        val named =
            overrides.file
                ?.assets()
                .orEmpty()
        // A recording that an answer names is there already when a message carries it.
        val carried = refs.filter { it.kind == "voice" }.map { it.id }
        named
            .filterNot { it.answer && it.id in carried }
            .map(::heard)
            .distinctBy { it.id to it.kind }
            .mapTo(refs, ::fromTable)
        filed.filterNot { file -> refs.any { it.id == file.id && it.kind == file.kind } }.mapTo(refs, ::fromTable)
        return refs.toList()
    }

    private fun objectAssets(
        ref: SourceRef,
        pc: Int,
    ) {
        val model = overrides.models[ref]
        val id =
            model
                ?.binding
                ?.source
                ?.asset
                ?.value ?: overrides.pins[ref]?.model ?: return
        add(id, "model", pc, ref)
        // Grant regions live in model.<pc>. Only a bound media message can own picture metadata or details.
        model?.regions?.keys?.forEach { add(it.value, "image", pc, ref) }
    }

    private fun message(
        body: Body.Media,
        pc: Int,
        ref: SourceRef,
    ) {
        val kind =
            when (body.kind) {
                "voice" -> "voice"
                "photo", "screenshot", "scan", "video.loop" -> "image"
                "video" -> return film(pc, ref)
                else -> return
            }
        val art = overrides.art[ref]
        val names = art?.assets.orEmpty()
        if (body.count !in MIN_COUNT..MAX_COUNT) {
            problems.add(Problem(ProblemCode.ASSET_INVALID, Severity.ERROR, "Invalid media count", ref))
            return
        }
        repeat(body.count) { index ->
            val bound = names.getOrNull(index)
            val name = bound ?: unboundName(kind, episode.number, ref.line, index)
            add(name, kind, pc, ref, if (kind == "image" && bound != null) art else null)
        }
    }

    /** Its row asks for a film, its poster and its strip. Without a row the phone cannot play it, so its line asks. */
    private fun film(
        pc: Int,
        ref: SourceRef,
    ) {
        val names = overrides.art[ref]?.assets.orEmpty()
        if (names.any(films::has)) return
        add(names.firstOrNull() ?: unboundName(FILM, episode.number, ref.line, FIRST), FILM, pc, ref)
    }

    private fun add(
        id: String,
        kind: String,
        pc: Int,
        ref: SourceRef,
        image: ArtBinding? = null,
    ) {
        val asset = find(id, kind, ref)
        val aspect = aspect(ref, asset)
        val brief =
            if (!release && kind == "image" && asset == null) {
                cardUnder(pc, ref)?.description?.takeIf(String::isNotBlank) ?: publicLabel(pc, ref)
            } else {
                null
            }
        val waveform = if (kind == "voice") asset?.facts?.waveform else null
        refs.add(
            AssetRef(
                id,
                kind,
                asset == null,
                aspect,
                brief,
                asset?.sha256,
                pc,
                picture = image?.pictureMetadata(id),
                waveform = waveform,
                details = image?.pictureDetails(id),
            ),
        )
    }

    private fun find(
        id: String,
        kind: String,
        ref: SourceRef,
    ): AssetFile? {
        val asset = assets.files.firstOrNull { it.kind == kind && it.matches(id) }
        if (release && asset == null) {
            val message = "Episode ${episode.number} requires $kind $id"
            problems.add(Problem(ProblemCode.ASSET_MISSING, Severity.ERROR, message, ref))
        }
        return asset
    }

    /** An answer says that something happens in this frame, and not whether that is seen or only heard. */
    private fun heard(named: NamedAsset): NamedAsset =
        assets.files.of(named)?.let { named.copy(kind = it.kind) } ?: named

    /** A table does not say how a picture is cut, so the shape of the file counts. */
    private fun fromTable(named: NamedAsset): AssetRef {
        val asset = find(named.id, named.kind, named.ref)
        val shape = asset?.facts?.takeIf { it.width > NONE && it.height > NONE }?.run { "$width:$height" }
        val picture = named.alt?.let { PictureMetadata(it, emptyList()) }
        return AssetRef(
            named.id,
            named.kind,
            asset == null,
            shape ?: "4:3",
            hash = asset?.sha256,
            picture = picture,
        )
    }

    /** An artist note can request a placeholder, but its words never enter the player pack. */
    private fun publicLabel(
        pc: Int,
        ref: SourceRef,
    ): String? {
        if (episode.notes.art.none { it.target == ref }) return null
        val message = lowered.pack.ops[pc] as? Op.Say ?: return null
        val media = message.body as? Body.Media ?: return null
        if (media.caption.isNotBlank()) return media.caption
        val key =
            when (media.kind) {
                "scan" -> LexKeys.MEDIA_SCAN
                "screenshot" -> LexKeys.MEDIA_SCREENSHOT
                else -> LexKeys.CHAT_PHOTO
            }
        val kind = Lexicons.defaults.text(key)
        return message.at?.let { "$kind · ${it.clock.format()}" } ?: kind
    }

    /** The card under a photo: the player reads its words anyway. A declared source takes precedence over proximity. */
    private fun cardUnder(
        pc: Int,
        ref: SourceRef,
    ): PinDef? {
        if (lowered.pack.ops[pc] !is Op.Say) return null
        val next = pc.inc()
        val grant = lowered.pack.ops.getOrNull(next) as? Op.Grant ?: return null
        val words = lowered.pack.pins.firstOrNull { it.id == grant.pin }
        val card = lowered.sources.refs[next]
        if (card.file != ref.file || card.line != ref.line.inc()) return null
        val pin = overrides.pins[card]
        val source = pin?.source
        if (source != null) {
            val target = anchors.at(source, card).getOrNull()
            return words.takeIf { target?.ref == ref }
        }
        return words.takeUnless { card in overrides.models || pin?.model != null }
    }

    private fun aspect(
        ref: SourceRef,
        asset: AssetFile?,
    ): String {
        if (ref !in overrides.models) return overrides.art[ref]?.aspect ?: "4:3"
        if (asset?.kind != "image") return "1:1"
        return "${asset.facts.width}:${asset.facts.height}"
    }

    private companion object {
        const val FILM = "clip"
        const val FIRST = 0
        const val NONE = 0
        const val MIN_COUNT = 1
        const val MAX_COUNT = 1024
    }
}

/** What the file of a message is called when no block of the binding file names it. */
internal fun unboundName(
    kind: String,
    episode: Int,
    line: Int,
    index: Int,
): String = "$kind-e$episode-l$line-${index.inc()}"

/** Emit only player-facing fields for an explicitly bound image. Never copy the binding block. */
internal fun ArtBinding.pictureMetadata(asset: String): PictureMetadata? {
    if (asset !in assets) return null
    val description = alt?.takeUnless(String::isBlank)
    if (description == null && regions.isEmpty()) return null
    val areas = regions.map { ImageRegion(it.id, it.shape, it.coords, it.altLabel) }
    return PictureMetadata(description, areas)
}

/** File details are separate from picture geometry and never attached to a generated fallback ID. */
internal fun ArtBinding.pictureDetails(asset: String): PictureDetails? {
    if (asset !in assets) return null
    val captured = taken?.let { StoryClock.parse(it).getOrNull() }
    val dispatched = sent?.let { StoryClock.parse(it).getOrNull() }
    val camera = device?.trim()?.takeIf { it.isNotEmpty() && it.none(Char::isISOControl) }
    if (captured == null && dispatched == null && camera == null) return null
    return PictureDetails(captured, dispatched, camera)
}
