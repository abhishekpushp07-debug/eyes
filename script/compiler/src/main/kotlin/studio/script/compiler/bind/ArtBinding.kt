package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Slug
import studio.script.compiler.ast.Item
import studio.script.model.ir.Target

public data class Region(
    val id: String,
    val shape: String,
    val coords: List<Double>,
    val altLabel: String?,
)

public data class ArtBinding(
    val item: Item,
    val block: BindingBlock,
    val regions: List<Region>,
) {
    public val assets: List<String> get() = block.strings("assets")
    public val aspect: String? get() = block["aspect"]
    public val depth: String? get() = block["depth"]
    public val alt: String? get() = block["alt"]
    public val taken: String? get() = block["taken"]
    public val sent: String? get() = block["sent"]
    public val device: String? get() = block["device"]

    public companion object {
        public fun read(
            anchors: Anchors,
            block: BindingBlock,
        ): Outcome<ArtBinding> {
            val found = anchors.at(block["at"].orEmpty(), block.ref)
            val item = found.getOrNull() ?: return Outcome.Err(found.problemsOrEmpty())
            val media =
                anchors.episode.media[item.ref]
                    ?.media
                    .orEmpty()
            if (item !is Item.Pin &&
                media.isEmpty()
            ) {
                return Outcome.Err(listOf(invalid(block.ref, "Expected media or pin")))
            }
            val regions = block.children("regions").map(BindingBlock::region)
            val art = ArtBinding(item, block, regions)
            if (art.assets.isEmpty() || art.aspect?.matches(ASPECT) == false) {
                return Outcome.Err(listOf(invalid(block.ref, "Expected assets and a positive aspect ratio")))
            }
            // The pack holds a name in this one form. With any other the whole chapter could not be read back.
            val strange = art.assets.firstOrNull { AssetId.of(it).getOrNull() == null }
            if (strange != null) {
                val name = Slug.of(strange.substringAfterLast('/').removeSuffix(".webp"))
                val form = "\"$strange\" cannot be the name of a picture. Small letters, digits and single dashes can"
                return Outcome.Err(
                    listOf(invalid(block.at("assets"), "$form, without a folder or an ending: \"$name\"")),
                )
            }
            val issue = Geometry.validate(regions)
            if (issue != null) return Outcome.Err(listOf(invalid(block.ref, "Check region bounds and overlap", issue)))
            return Outcome.Ok(art)
        }

        public fun comparable(
            a: ArtBinding,
            b: ArtBinding,
        ): Boolean = ratio(a.aspect) == ratio(b.aspect)

        /** How many times as wide as high. */
        internal fun ratio(written: String?): Double {
            val aspect = written?.takeIf(ASPECT::matches) ?: "4:3"
            return aspect.substringBefore(':').toDouble() / aspect.substringAfter(':').toDouble()
        }
    }
}

private const val PAIR_SIZE = 2
private val ASPECT = Regex("[1-9][0-9]*:[1-9][0-9]*")

internal fun BindingBlock.region(): Region {
    val coords = strings("coords").map { it.toDoubleOrNull() ?: Double.NaN }
    return Region(this["id"].orEmpty(), this["shape"] ?: "rect", coords, this["altLabel"])
}

/** A single targeted image cannot identify the separate reference photograph. */
internal fun Overrides.comparisons(): List<Problem> {
    val assets = art.values.flatMap { media -> media.assets.map { it to media } }.toMap()
    return choices.values.mapNotNull { choice ->
        val block = choice.block
        val pair = if ("compare" in block.data) block.strings("compare") else inferredPair(choice)
        if (pair.isEmpty() && "compare" !in block.data) return@mapNotNull null
        val images = pair.distinct().mapNotNull(assets::get)
        if (pair.size == PAIR_SIZE && images.size == PAIR_SIZE &&
            ArtBinding.comparable(
                images.first(),
                images.last(),
            )
        ) {
            null
        } else {
            invalid(block.ref, "Compare two declared pictures of the same aspect ratio")
        }
    }
}

/**
 * A picture that stands in two blocks has the same places and the same shape in both. The phone takes the block that comes last
 * in the story, the checks the one that stands last in the file: he would touch the right place and miss.
 */
internal fun Overrides.picturesTwice(): List<Problem> {
    val first = mutableMapOf<String, ArtBinding>()
    return art.values.flatMap { media ->
        media.assets.mapNotNull { picture ->
            val other = first.getOrPut(picture) { media }
            val same = other.regions.toSet() == media.regions.toSet() && ArtBinding.comparable(other, media)
            if (same) {
                null
            } else {
                invalid(
                    media.block.ref,
                    "The art of '$picture' stands in two blocks: give both the same regions and aspect",
                )
            }
        }
    }
}

private fun Overrides.inferredPair(choice: InteractionBinding): List<String> {
    if (choice.block["tool"] != "compare") return emptyList()
    val ids =
        choice.item.options
            .flatMap { targets[it.ref].orEmpty() }
            .filterIsInstance<Target.Hotspot>()
            .map { it.asset.value }
            .distinct()
    return ids.takeIf { it.size >= PAIR_SIZE }.orEmpty()
}
