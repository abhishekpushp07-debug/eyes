package studio.script.compiler.report

import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import java.nio.file.Files
import java.nio.file.Path

@Suppress("LongParameterList")
public data class ArtBriefRow(
    val asset: String,
    val episode: Int,
    val location: String,
    val speaker: String,
    val description: String?,
    val aspect: String,
    val depth: Boolean,
    val regions: Boolean,
    val status: String,
    val ref: SourceRef,
)

/** Author material for local build reports. */
public object ArtBrief {
    public fun write(
        source: TitleSource,
        seasons: List<SeasonTree>,
        directory: Path,
    ): List<ArtBriefRow> {
        val assets = AssetManifest.collect(source)
        val rows = seasons.flatMap { tree -> tree.episodes.flatMap { rows(tree, it, assets) } }
        val header =
            listOf(
                "asset",
                "episode",
                "location",
                "speaker",
                "description",
                "aspect",
                "depth",
                "regions",
                "status",
                "brief",
            )
        writeBriefCsv(directory.resolve("art-brief.csv"), header, rows.map { it.cells() })
        val regions = seasons.flatMap { tree -> tree.episodes.flatMap { regionRows(it) } }
        writeBriefCsv(
            directory.resolve("art-regions.csv"),
            listOf("episode", "asset", "region", "shape", "coordinates", "alt"),
            regions,
        )
        return rows
    }

    private fun regionRows(episode: SeasonEpisode): List<List<Any?>> =
        episode.bindings.overrides.art.values.flatMap { binding ->
            binding.assets.flatMap { asset ->
                binding.regions.map {
                    listOf(
                        episode.number,
                        asset,
                        it.id,
                        it.shape,
                        it.coords.joinToString(" "),
                        it.altLabel,
                    )
                }
            }
        }

    private fun rows(
        tree: SeasonTree,
        episode: SeasonEpisode,
        assets: AssetManifest,
    ): List<ArtBriefRow> {
        val notes = episode.notes.art.groupBy { it.target }
        val overrides = episode.bindings.overrides
        return episode.ast?.items.orEmpty().flatMap { item ->
            val binding = overrides.art[item.ref]
            val descriptions = notes[item.ref].orEmpty()
            val photoCount =
                episode.media[item.ref]
                    ?.media
                    .orEmpty()
                    .filterIsInstance<Media.Photo>()
                    .sumOf { it.count }
            val card = overrides.pins[item.ref]?.card
            val names = binding?.assets.orEmpty().ifEmpty { listOfNotNull(card) }
            val count = maxOf(photoCount, descriptions.size, names.size)
            List(count) { index ->
                val asset = names.getOrNull(index) ?: briefAssetId("image", episode, item.ref, index.inc())
                val status = assetStatus(asset, assets)
                ArtBriefRow(
                    asset,
                    episode.number,
                    location(item, tree),
                    (item as? Item.Message)?.who.orEmpty(),
                    descriptions.getOrNull(index)?.text ?: descriptions.firstOrNull()?.text,
                    binding?.aspect ?: "4:3",
                    binding?.depth != null,
                    !binding?.regions.isNullOrEmpty(),
                    status,
                    item.ref,
                )
            }
        }
    }

    private fun location(
        item: Item,
        tree: SeasonTree,
    ): String =
        when (item) {
            is Item.Pin -> {
                item.id.value
            }

            is Item.Message -> {
                val thread = tree.resolved.contexts[item.ref] as? Context.InThread
                val name =
                    thread?.id?.let {
                        tree.resolved.threads.threads[it]
                            ?.written
                    }
                listOfNotNull(name, item.time).joinToString(" · ")
            }

            else -> {
                "line ${item.ref.line}"
            }
        }

    private fun assetStatus(
        asset: String,
        manifest: AssetManifest,
    ): String {
        val file =
            manifest.files.firstOrNull {
                it.path == asset ||
                    it.path.substringAfterLast('/').substringBeforeLast('.') == asset
            }
        return when {
            file == null -> "missing"
            manifest.problems.any { it.code.name == "ASSET_TOO_LARGE" && it.ref?.file == file.path } -> "over limit"
            else -> "present"
        }
    }

    private fun ArtBriefRow.cells(): List<Any?> =
        listOf(
            asset,
            episode,
            location,
            speaker,
            description,
            aspect,
            depth,
            regions,
            status,
            if (description == null) "no brief written" else "written",
        )
}

internal fun briefAssetId(
    kind: String,
    episode: SeasonEpisode,
    ref: SourceRef,
    ordinal: Int,
): String = "$kind-e${episode.number}-l${ref.line}-$ordinal"

internal fun writeBriefCsv(
    path: Path,
    header: List<String>,
    rows: List<List<Any?>>,
) {
    Files.createDirectories(path.parent)
    val contents =
        (listOf(header) + rows).joinToString("\n", postfix = "\n") { row ->
            row.joinToString(",") { cell -> "\"${cell?.toString().orEmpty().replace("\"", "\"\"")}\"" }
        }
    Files.writeString(path, contents)
}
