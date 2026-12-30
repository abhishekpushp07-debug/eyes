package studio.script.compiler.bind

import studio.kernel.FlagId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.story.SuspectTable
import kotlin.test.assertEquals

/** What one player has read and set so far, and the names he was asked about at the end of the evening. */
private data class Player(
    val read: Set<String> = emptySet(),
    val flags: Set<FlagId> = emptySet(),
    val asked: List<String>? = null,
)

internal fun InteractionDef.isNight(): Boolean = tool == SuspectTable.NIGHT

internal fun InteractionDef.names(): List<String> = options.map { it.label }.dropLast(ONE)

/** Every way to take the questions of one evening, step by step as a phone does it. */
private fun EpisodePack.play(
    player: Player,
    from: Int = ops.indices.first,
): List<Player> {
    val op = ops.getOrNull(from) ?: return listOf(player)
    val next = from.inc()
    return when (op) {
        is Op.JumpUnless -> {
            play(player, if (op.expr.holds(player.flags)) next else op.to)
        }

        is Op.Say -> {
            play(player.copy(read = player.read + (op.body as? Body.Text)?.text.orEmpty()), next)
        }

        is Op.Ask -> {
            val question = interactions[op.interaction]
            val here = if (question.isNight()) player.copy(asked = question.names()) else player
            question.options
                .map { it.flags }
                .distinct()
                .flatMap { play(here.copy(flags = here.flags + it), next) }
        }

        else -> {
            play(player, next)
        }
    }
}

/**
 * Walks every road and holds the names of each night against a second count: who has said the line of [met] on this road.
 * Gives what was asked on each night.
 */
internal fun List<EpisodePack>.nights(met: Map<String, (Set<String>) -> Boolean>): List<Set<List<String>?>> {
    var players = listOf(Player())
    return map { pack ->
        players = players.flatMap { pack.play(it.copy(asked = null)) }.distinct()
        for (player in players) {
            val known = met.filterValues { it(player.read) }.keys.toList()
            val names = known.takeIf { it.size > ONE && pack !== last() }
            assertEquals(names, player.asked, "episode ${pack.header.episode} on the road ${player.flags}")
        }
        players.map { it.asked }.toSet()
    }
}

/** Under two names nobody is asked, and one option is nobody. */
internal const val ONE = 1
