package studio.app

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
    private val episode: Int = 1,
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
    val titlePack = TitlePack(manifest, cast, emptyMap(), entry, emptyMap(), emptyMap(), false)
    val pack = EpisodePack(PackHeader(title, season, episode, "Demo", date, "Demo"), emptyList())
    val start = World.start(titlePack, pack)
}
