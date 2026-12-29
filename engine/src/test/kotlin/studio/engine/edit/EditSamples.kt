@file:Suppress("MagicNumber")

package studio.engine.edit

import kotlinx.coroutines.flow.first
import studio.engine.CheckedVm
import studio.engine.director.DirectorSnapshot
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.compact
import studio.engine.vm.StoryRows
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.engine.world.save
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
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
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.StoryLine

internal val dusk = StoryInstant(30_002_380)
private val season = SeasonId("s")
internal val ann = Contact(ContactId("ann"), "Ann")
internal val cal = Contact(ContactId("cal"), "Cal")
internal val player = Contact(ContactId("self"), "Player", kind = ContactKind.ME)
internal val well = ThreadId("well")
internal val yard = ThreadId("yard")
internal val open = OpContext.InThread(well)
internal val threads = mapOf(well to ann, yard to cal)
internal val cast =
    Cast(
        listOf(ann, cal, player),
        threads.map { (id, peer) ->
            ThreadDef(id, peer.name, ThreadKind.CHAT, peer.name, AppId("chat"), listOf(peer.id, player.id), id == yard)
        },
    )
internal val manifest =
    TitleManifest(
        TitleId("sample"),
        "A",
        1,
        1,
        seasons =
            listOf(
                SeasonDef(
                    season,
                    "S",
                    (1..2).map {
                        EpisodeRef(EpisodeId("e$it"), it, "")
                    },
                ),
            ),
    )

/**
 * Cal wrote them long before the story, so they stand in every episode again. In the second one the number of the last is
 * that of "Nothing here" in the season, and the number of the first belongs to no other line of the thread.
 */
private val old =
    listOf("Last winter", "Last spring").mapIndexed {
        row,
        words,
        ->
        SeedEntry(row - 2L, yard, dusk + -90_000, cal.id, words)
    }
internal val title =
    TitlePack(
        manifest,
        cast,
        emptyMap(),
        CatalogEntry.from(manifest),
        emptyMap(),
        emptyMap(),
        false,
        seeds = SeedHistory(old),
    )

internal fun line(
    pc: Int,
    episode: Int = 1,
) = StoryLine(season, episode, pc)

internal fun edited(
    who: Contact,
    words: String,
    minute: Long,
) = Op.Sys(SysEvent(Edit.EDITED, mapOf("who" to who.name, "text" to words)), dusk + minute)

internal fun episode(
    number: Int,
    ops: List<Op>,
    vararg edits: Edit,
) = EpisodePack(
    PackHeader(manifest.id, season, number, "", StoryDate(2027, 1, 16), ""),
    ops + Op.Lock("End", true),
    direction = mapOf(EditTable.TABLE.name to EditTable.TABLE.encode(EditTable(edits.toList()))),
)

/** The operation and the sequence of a line are the same up to the first change of the thread. The last edit names nobody. */
internal val evening =
    episode(
        1,
        listOf(
            Op.Enter(open),
            Op.Say(ann.id, Body.Text("The gate is open"), dusk),
            Op.Say(ann.id, Body.Text("Bring the lamp"), dusk + 1),
            edited(ann, "Bring the rope", 2),
            Op.Enter(OpContext.InThread(yard)),
            Op.Say(cal.id, Body.Text("Nothing here"), dusk + 3),
            Op.Enter(open),
            Op.Sys(SysEvent(Edit.EDITED, mapOf("text" to "Bring nobody")), dusk + 4),
        ),
        Edit(line(3), line(2)),
        Edit(line(7), line(2)),
    )

internal class Night(
    val pack: EpisodePack,
    before: SeasonState = SeasonState(),
) {
    private val step = CheckedVm.run(pack, World.start(title, pack, before.carryFor(pack.header.episode)))
    private val rows = StoryRows.Builder().record(step).build()
    val world get() = step.world

    fun at(
        revealed: Int = world.seq,
        vararg pins: PlayerPin,
    ): SessionState {
        val held = world.copy(inventory = pins.fold(world.inventory) { all, pin -> all.save(pin) })
        val view = RevealedWorld(held, revealed, pack, rows)
        return SessionState(view, DirectorState(revealed = revealed), SessionStatus.PLAYING)
    }
}

internal fun SessionState.kept(seq: Int) = kept(PlayerPin(well, seq, 1))

internal fun List<Item>.words() =
    map { item ->
        when (item) {
            is Item.Bubble -> (item.body as Body.Text).text
            is Item.Pill -> "(${item.event.fields["text"]})"
            else -> "-"
        }
    }

internal val morning =
    episode(
        2,
        listOf(
            Op.Enter(open),
            Op.Say(ann.id, Body.Text("Good morning"), dusk + 600),
            edited(ann, "Bring everybody", 601),
            Op.Enter(OpContext.InThread(yard)),
            edited(cal, "Something here", 602),
        ),
        Edit(line(2, 2), line(2)),
    )

internal fun finished(
    pack: EpisodePack,
    before: SeasonState = SeasonState(),
): SaveFile {
    val world = Night(pack, before).world
    val ended = DirectorSnapshot(revealed = world.seq, ended = true)
    val run =
        CurrentEpisode(world.episode, "", "", director = ended, opIndex = world.cursor.pc, totalOps = pack.ops.size)
    return SaveFile(manifest.id, 1, season = before, current = run).compact(title, pack, world)
}
