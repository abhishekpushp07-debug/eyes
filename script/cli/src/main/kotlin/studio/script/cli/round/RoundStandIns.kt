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
 * What of a title is not the real one yet, for the owner to say yes to. The list of the compiler knows a thing by the
 * line that shows it, but a wallpaper of the phone may be sent as a photo only days later, and a picture in a binding has
 * no line at all. So it stands where the build of the round, or else the first episode, names it.
 */
internal fun ReleasedTitle.standIns(
    whole: List<EpisodeFile>,
    needs: List<Need>,
    files: List<AssetFile>,
): List<StandIn> {
    val phone = JsonObject(folder.pack.json() - "assets").words(plainKeys = false)
    return needs.filter { Lack.FILE in it.lacks || Lack.STAND_IN in it.lacks }.map { need ->
        val file = files.firstOrNull { it.kind == need.kind && it.matches(need.id) }
        val id = file?.id ?: need.id
        val shows = whole.firstOrNull { it.words.nameThe(id) }?.run { pack.header.episode }
        StandIn(if (phone.nameThe(id)) TITLE else shows ?: need.episode, need.kind, id, file?.sha256)
    }
}

private const val TITLE = 0
