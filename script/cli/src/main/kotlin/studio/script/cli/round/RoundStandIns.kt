package studio.script.cli.round

import kotlinx.serialization.json.JsonObject
import studio.panel.round.StandIn
import studio.script.cli.EpisodeFile
import studio.script.cli.ReleasedTitle
import studio.script.cli.json
import studio.script.cli.nameThe
import studio.script.cli.words
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.Lack
import studio.script.compiler.emit.Need

/**
 * What a player of the round meets, each with where he meets it first. The list of the compiler knows a thing by the line
 * that shows it, but a wallpaper of the phone may be sent as a photo only days later, and a picture in a binding has no
 * line at all. So it stands where the build of the round, or else the first episode, names it.
 */
internal fun ReleasedTitle.met(
    whole: List<EpisodeFile>,
    needs: List<Need>,
    files: List<AssetFile>,
): List<Pair<Need, StandIn>> {
    val phone = JsonObject(folder.pack.json() - "assets").words(plainKeys = false)
    return needs.map { need ->
        val file = files.firstOrNull { it.kind == need.kind && it.matches(need.id) }
        val id = file?.id ?: need.id
        val shows = whole.firstOrNull { it.words.nameThe(id) }?.run { pack.header.episode }
        need to StandIn(if (phone.nameThe(id)) TITLE else shows ?: need.episode, need.kind, id, file?.sha256)
    }
}

/** What the owner may be asked about: what is not the real one yet, and the real ones, marked as such. */
internal fun List<Pair<Need, StandIn>>.standIns(): List<StandIn> =
    map { (need, thing) -> thing.copy(real = Lack.FILE !in need.lacks && Lack.STAND_IN !in need.lacks) }

private const val TITLE = 0
