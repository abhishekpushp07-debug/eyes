package studio.apps.chat

import studio.apps.chat.media.ArtworkKey
import studio.apps.chat.media.RevealedArtwork
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack

/** Two indistinguishable photos and a mixed album. A skipped photo precedes them. */
@Suppress("MagicNumber") // Synthetic pack operation addresses and story clock.
internal class ArtworkEpisode(
    episode: Int = 1,
    omitLoadedPage: Boolean = false,
) {
    private val title = TitleId("demo")
    private val season = SeasonId("s1")
    private val date = StoryDate(2028, 1, 1)
    private val sender = Contact(ContactId("artist"), "Artist")
    private val player = Contact(ContactId("player"), "Player", kind = ContactKind.ME)
    val thread = ThreadId("studio")
    private val chat =
        ThreadDef(thread, "Studio", ThreadKind.CHAT, "Studio", AppId("chat"), listOf(player.id, sender.id))
    private val cast = Cast(listOf(player, sender), listOf(chat))
    private val manifest = TitleManifest(title, "Demo", 1, EngineApi.CURRENT, seasons = emptyList())
    private val entry = CatalogEntry(title, "Demo", 1, "", null, emptyList(), EngineApi.CURRENT)
    private val titlePack = TitlePack(manifest, cast, emptyMap(), entry, emptyMap(), emptyMap(), false)
    private val at = StoryInstant(date, StoryClock(750))
    private val photo = Op.Say(sender.id, Body.Media("photo"), at)
    private val album = Op.Say(sender.id, Body.Media("photo", count = 2), at)
    private val ops =
        listOf(
            Op.Enter(OpContext.InThread(thread)),
            Op.Jump(3),
            photo,
            photo,
            photo,
            album,
            Op.Lock("Finish", true),
        )
    private val images =
        buildList {
            add(AssetRef("skipped", "image", true, op = 2))
            add(AssetRef("wide", "image", true, "4:3", WIDE_CUE, op = 3))
            add(AssetRef("tall", "image", true, "3:4", TALL_CUE, op = 4))
            if (!omitLoadedPage) add(AssetRef("loaded", "image", false, hash = "a".repeat(64), op = 5))
            add(AssetRef("last", "image", true, op = 5))
        }
    private val header = PackHeader(title, season, episode, "Demo", date, "Demo")
    private val bytes = PackCodec.V1.encode(EpisodePack(header, ops).withAssets(false, images))
    private val expected = PackExpectation(title, season, episode, cast)
    val pack = checkNotNull(PackReader.read(bytes, expected).getOrNull())
    val start = World.start(titlePack, pack)
    val step = run()
    val events = step.emits.filterIsInstance<Emit.ItemAdded>().filter { it.mediaOrigin != null }
    val keys = events.map { ArtworkKey(step.world.episode, thread, it.item.seq) }

    fun run(): Step = Vm.run(pack, start).also { check(it.block == Block.Ended) }

    fun scope(
        visible: Set<ArtworkKey> = keys.toSet(),
        snapshot: World = step.world,
        source: EpisodePack = pack,
    ): RevealedArtwork = RevealedArtwork(source, snapshot, visible)

    companion object {
        const val WIDE_CUE = "A white kite crosses a wide field of blue sky. Keep the horizon low in the frame."
        const val TALL_CUE = "A row of sunflowers rises above a garden gate. Include the curved tops of the petals."
    }
}
