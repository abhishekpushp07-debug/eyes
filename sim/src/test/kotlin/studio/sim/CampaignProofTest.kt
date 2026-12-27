package studio.sim

import org.junit.Test
import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.Hash
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import studio.script.model.Vocab
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.pack.PackReader
import studio.script.model.pack.StructureHash
import studio.script.model.pack.TitlePack
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal fun checkCampaignSource(
    source: EpisodePack,
    packed: EpisodePack,
) {
    check(StructureHash.of(source) == StructureHash.of(packed))
    // The emitter adds info pages and resolved media after lowering. Everything else must match.
    val expected = source.withInfoPages(packed.infoPages).withAssets(true, packed.header.assetRefs).withHashes()
    check(expected.header.contentHash == packed.header.contentHash) { "Campaign source differs from release pack" }
}

internal fun checkCampaignManifest(
    source: TitleManifest,
    packed: TitlePack,
) {
    check(source == packed.manifest) { "Campaign manifest differs from release title" }
    check(packed.catalog == CatalogEntry.from(source)) { "Campaign catalog differs from release manifest" }
    checkShippingSeason(packed.manifest.seasons)
}

// CompiledInputs flattens seasons, but playEpisode starts with empty carry at each boundary.
private fun checkShippingSeason(seasons: List<SeasonDef>) {
    val season = seasons.singleOrNull { it.episodes.isNotEmpty() }
    check(season?.episodes?.map { it.number } == (FIRST..CAMPAIGN_EPISODES).toList()) {
        "Expected one carried season with episodes 1 through $CAMPAIGN_EPISODES in order"
    }
}

// Only a passing shippingSeason emits this line. The pack order is title, then manifest episodes.
internal fun campaignProof(
    revision: String,
    digests: List<String>,
    metrics: String,
    table: String,
): String {
    check(digests.size == CAMPAIGN_EPISODES.inc())
    val jsonHash = Hash.sha256(metrics.encodeToByteArray()).hex
    val tableHash = Hash.sha256(table.encodeToByteArray()).hex
    return "campaignProof=$revision packs=${digests.joinToString(",")} metrics=$jsonHash table=$tableHash"
}

internal class CampaignProofTest {
    @Test
    fun sameStructureCannotCertifyAStaleLockLine() {
        val header = PackHeader(TitleId("mini"), SeasonId("s01"), FIRST, "test", StoryDate(FIRST, FIRST, FIRST), "")
        val source = EpisodePack(header, listOf(Op.Lock("current", true)))
        val media = listOf(AssetRef("sample", "image", false, hash = Hash.sha256(byteArrayOf()).hex))
        val packed = source.withAssets(true, media).withHashes()
        checkCampaignSource(source, packed)
        val stale = EpisodePack(header, listOf(Op.Lock("stale", true))).withAssets(true, media).withHashes()
        assertEquals(StructureHash.of(source), StructureHash.of(stale))
        assertFailsWith<IllegalStateException> { checkCampaignSource(source, stale) }
    }

    @Test
    fun sameSeasonCannotCertifyStaleVocabulary() {
        fun title(
            me: String,
            prefix: String = "e",
        ): TitleManifest {
            val rows = (FIRST..CAMPAIGN_EPISODES).map { EpisodeRef(EpisodeId("$prefix$it"), it, "e$it") }
            val seasons = listOf(SeasonDef(SeasonId("s01"), "Sample", rows))
            return TitleManifest(TitleId("mini"), "Sample", FIRST, FIRST, seasons = seasons, vocab = Vocab(me = me))
        }

        val cast = Cast(listOf(Contact(ContactId("me"), "Me", kind = ContactKind.ME)))

        fun release(manifest: TitleManifest) =
            TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), release = true)

        val source = title("ME")
        val current = release(source)
        checkCampaignManifest(source, current)
        assertFailsWith<IllegalStateException> { checkCampaignManifest(source, release(title("OLD"))) }
        val stale = current.copy(catalog = CatalogEntry.from(title("ME", "old")))
        val decoded = checkNotNull(PackReader.readTitle(stale.encode(), source.id, release = true).getOrNull())
        assertFailsWith<IllegalStateException> { checkCampaignManifest(source, decoded) }
    }

    @Test
    fun shippingRequiresOneContinuousSeason() {
        val rows = (FIRST..CAMPAIGN_EPISODES).map { EpisodeRef(EpisodeId("e$it"), it, "e$it") }

        fun season(
            id: String,
            episodes: List<EpisodeRef>,
        ) = SeasonDef(SeasonId(id), id, episodes)

        checkShippingSeason(listOf(season("a", rows)))
        checkShippingSeason(listOf(season("empty", emptyList()), season("a", rows)))
        val first = season("a", rows.dropLast(FIRST))
        val lastEpisode = rows.last()
        for (last in listOf(lastEpisode.copy(number = FIRST), lastEpisode)) {
            val split = listOf(first, season("b", listOf(last)))
            assertFailsWith<IllegalStateException> { checkShippingSeason(split) }
        }
        val skipped = first.episodes + lastEpisode.copy(number = CAMPAIGN_EPISODES.inc())
        for (invalid in listOf(first.episodes, rows.reversed(), skipped)) {
            assertFailsWith<IllegalStateException> { checkShippingSeason(listOf(season("a", invalid))) }
        }
    }

    @Test
    fun proofRequiresAllPacksInOrderAndBothReportsByteForByte() {
        val revision = "a".repeat(CAMPAIGN_REVISION_LENGTH)
        val packs = (NONE..CAMPAIGN_EPISODES).map { Hash.sha256(it.toString().encodeToByteArray()).hex }
        val metrics = "{}"
        val table = "Sample\n"
        val proof = campaignProof(revision, packs, metrics, table)
        assertTrue(proof.startsWith("campaignProof=$revision packs=${packs.joinToString(",")} metrics="))
        assertNotEquals(proof, campaignProof(revision, packs.reversed(), metrics, table))
        assertNotEquals(proof, campaignProof(revision, packs, "$metrics\n", table))
        assertNotEquals(proof, campaignProof(revision, packs, metrics, table.trimEnd()))
        assertFailsWith<IllegalStateException> { campaignProof(revision, packs.dropLast(FIRST), metrics, table) }
    }
}

private const val FIRST = 1
private const val NONE = 0
