package studio.script.cli.round

import kotlinx.serialization.json.JsonObject
import studio.panel.round.OwnersWord
import studio.panel.round.Round
import studio.panel.round.RoundStory
import studio.panel.round.StandIn
import studio.panel.round.StandInRow
import studio.panel.round.StandIns
import studio.script.cli.EpisodeFile
import studio.script.cli.ReleasedTitle
import studio.script.cli.json
import studio.script.cli.nameThe
import studio.script.cli.words
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetRecord
import studio.script.compiler.emit.Lack
import studio.script.compiler.emit.Need
import studio.script.compiler.emit.digest
import studio.script.compiler.emit.thing

/**
 * What a player of the round meets, each with where he meets it first. The list of the compiler knows a thing by the line
 * that shows it, but a wallpaper of the phone may be sent as a photo only days later, and a picture in a binding has no
 * line at all. So it stands where the build of the round, or else the first episode, names it.
 */
internal fun ReleasedTitle.met(
    whole: List<EpisodeFile>,
    needs: List<Need>,
    files: List<AssetFile>,
    record: (AssetFile) -> AssetRecord?,
): List<Pair<Need, StandIn>> {
    // A photo in Files is met on the evening on which it opens, and the pack of that evening names it.
    val phone = JsonObject(folder.pack.json() - "assets" - "files").words(plainKeys = false)
    return needs.map { need ->
        val thing = files.thing(need.kind, need.id)
        val id = thing.firstOrNull()?.id ?: need.id
        val parts = if (thing.singleOrNull() == null) thing.map { it.called(record(it)) } else emptyList()
        val shows = whole.firstOrNull { it.words.nameThe(id) }
        val season = numberOf(shows?.season ?: need.season?.value)
        val met = StandIn(shows?.number ?: need.episode, need.kind, id, thing.digest(), season = season, files = parts)
        // A picture of the phone itself needs no words. The line that sends it does, and it may come after the round.
        val own = if (shows?.slot in episodes) need else need.copy(lacks = need.lacks - Lack.WORDS)
        if (phone.nameThe(id)) own to met.copy(episode = TITLE, season = FIRST) else need to met
    }
}

private fun AssetFile.called(record: AssetRecord?) =
    path.substringAfterLast('/') + if (record?.standIn == true) " (a stand-in)" else ""

/** A round says `2` for the season that the title calls `s2`. What has no such name is asked about in every round. */
private fun numberOf(season: String?): Int = season?.removePrefix("s")?.toIntOrNull() ?: FIRST

/** What the owner may be asked about: what is not the real one yet, and the real ones, marked as such. */
internal fun List<Pair<Need, StandIn>>.standIns(): List<StandIn> =
    map { (need, thing) -> thing.copy(real = Lack.FILE !in need.lacks && Lack.STAND_IN !in need.lacks) }

/**
 * What a player of this round would meet that is not ready, or that the owner has not agreed to. The build of the round
 * is asked, because the compiler does not know what the phone itself shows, nor which real file he accepted.
 */
internal fun RoundTitle.open(story: RoundStory): List<RoundFinding> {
    val others =
        met.filter { (_, thing) -> story.holds(thing.season, thing.episode) }.flatMap { (need, thing) ->
            (need.lacks - setOf(Lack.FILE, Lack.STAND_IN)).map { lack ->
                val who = if (lack == Lack.WORDS) Clears.WRITER else Clears.US
                RoundFinding(who, "${thing.placeIn(story)}: ${thing.kind} ${thing.asset} ${lack.says}")
            }
        }
    return StandIns(story, met.standIns()).open.map { it.finding(story) } + others
}

private fun StandInRow.finding(story: RoundStory): RoundFinding {
    val what = "${standIn.placeIn(story)}: ${standIn.kind} ${standIn.asset}"
    val digest = standIn.digest ?: return RoundFinding(Clears.US, "$what has no file, so nobody can look at it")
    val why = if (word == OwnersWord.NOTHING) "is a stand-in" else "was exchanged since the yes to it"
    val where = if (standIn.real) ACCEPTED else Round.FILE
    val all = if (standIn.files.isEmpty()) "" else ". It is one for all of ${standIn.files.joinToString()}"
    return RoundFinding(Clears.OWNER, "$what $why. A yes to it in $where names the digest $digest$all")
}

internal fun StandIn.placeIn(story: RoundStory): String =
    when {
        episode == TITLE -> "The title itself"
        season == story.season -> "Episode $episode"
        else -> "Season $season, episode $episode"
    }

internal const val ACCEPTED = "${Round.FILE} under \"accepted\""
private const val TITLE = 0
private const val FIRST = 1
