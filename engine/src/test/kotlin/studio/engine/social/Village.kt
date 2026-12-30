@file:Suppress("MagicNumber")

package studio.engine.social

import studio.engine.CheckedVm
import studio.engine.director.DirectorSnapshot
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.compact
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.TitlePack
import studio.script.model.story.EditTable
import studio.script.model.story.SocialTable

/** Two pages of one social app and one chat: all that a feed needs of a title. */
internal val square = AppId("square")
internal val chat = AppId("chat")
internal val talk = ThreadId("talk")
internal val lake = ThreadId("lake")
internal val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
private val people = listOf(me, Contact(ann, "Ann"), Contact(bo, "Bo"))
private val manifest =
    TitleManifest(
        TitleId("sample"),
        "A",
        1,
        1,
        seasons = listOf(SeasonDef(SeasonId("winter"), "W", (1..2).map { EpisodeRef(EpisodeId("e$it"), it, "") })),
        apps = listOf(AppDef(chat, "chat", "Chat"), AppDef(square, "social", "Square")),
    )

internal val villageTitle =
    TitlePack(
        manifest = manifest,
        cast =
            Cast(
                people,
                listOf(
                    ThreadDef(pond, "Ann", ThreadKind.APP, "Ann", square, people.map { it.id }, preexisting = true),
                    ThreadDef(lake, "Bo", ThreadKind.APP, "Bo", square, people.map { it.id }),
                    ThreadDef(talk, "Bo", ThreadKind.CHAT, "Bo", chat, listOf(me.id, bo)),
                ),
            ),
        lexicon = emptyMap(),
        catalog = CatalogEntry.from(manifest),
        places = emptyMap(),
        assets = emptyMap(),
        release = false,
        seeds = SeedHistory(listOf(SeedEntry(-1, pond, day(1, 9), ann, "Last winter"))),
    )

internal fun say(
    text: String,
    at: StoryInstant,
    from: ContactId = ann,
) = Op.Say(from, Body.Text(text), at)

internal fun pack(
    episode: Int,
    ops: List<Op>,
    social: SocialTable = SocialTable(),
    edits: EditTable = EditTable(),
) = EpisodePack(PackHeader(manifest.id, SeasonId("winter"), episode, "", StoryDate(2030, 3, episode), ""), ops)
    .withTables(
        emptyMap(),
        mapOf(
            SocialTable.TABLE.name to SocialTable.TABLE.encode(social),
            EditTable.TABLE.name to EditTable.TABLE.encode(edits),
        ),
    )

/** The save of somebody who has played [pack], the first evening, to its end. */
internal fun finished(pack: EpisodePack): SaveFile {
    val world = CheckedVm.run(pack, World.start(villageTitle, pack)).world
    val ended = DirectorSnapshot(revealed = world.seq, ended = true)
    val run =
        CurrentEpisode(world.episode, "", "", director = ended, opIndex = world.cursor.pc, totalOps = pack.ops.size)
    return SaveFile(villageTitle.manifest.id, 1, current = run).compact(villageTitle, pack, world)
}
