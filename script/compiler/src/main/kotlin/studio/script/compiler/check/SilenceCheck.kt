package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.script.compiler.bind.ArtBinding
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.report.Abilities.Panel
import studio.script.compiler.report.shows
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Silence

/**
 * Decision 141: he says nothing by letting the clock run out, or with a button that says it for him. Whoever listens to the
 * screen has no clock, so a question without a place for the button would wait for that silence for ever.
 */
internal object SilenceCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> =
        input.choices().filter { (choice, _) -> choice.silent.isNotEmpty() }.mapNotNull { (choice, asked) ->
            choice.fault(asked.question, asked.place)?.let { invalid(choice.block.ref, it) }
        }

    private fun InteractionBinding.fault(
        asked: InteractionDef,
        place: OpContext,
    ): String? {
        val end = onTimeout
        return when {
            end != null && end !in silent -> {
                "When the time is over he has said nothing, so onTimeout = true belongs to the option with nothing()"
            }

            // The page of an objection has its own word to let it pass, and counts the breath in which it can be said.
            asked.tool == OBJECTION && end != null -> {
                null
            }

            !asked.hasButton(place) -> {
                "Nobody can say nothing here once the clock is off. Ask it as a card"
            }

            else -> {
                null
            }
        }
    }

    /** On a card and in a chat each option is a button already. The line over the phone that carries the other one is not there in a scene. */
    private fun InteractionDef.hasButton(place: OpContext) =
        when (present) {
            Presentation.TOOL, Presentation.PROOF, Presentation.ACTION -> {
                place != OpContext.InScene && Silence.hasButton(present, tool)
            }

            else -> {
                true
            }
        }

    private const val OBJECTION = "objection"
}

/** A question in its pack, and where the story stands when it is asked. */
internal class AskedAt(
    val pack: EpisodePack,
    val index: Int,
    val place: OpContext,
    private val chats: Set<String>,
    private val gallery: Boolean,
) {
    val question: InteractionDef get() = pack.interactions[index]

    /** The files of the messages come into the pack only when it is written, so here the bindings say which pictures are sent. */
    fun panel(picture: String): Panel =
        when {
            AssetId.of(picture).getOrNull()?.let(pack::shows) == true -> Panel.GALLERY
            picture in chats -> if (gallery) Panel.GALLERY else Panel.CHAT_ONLY
            else -> Panel.NONE
        }
}

/** Every bound question of the season with the one in the packs that the story asks for it. */
internal fun SeasonInput.choices(): List<Pair<InteractionBinding, AskedAt>> {
    val gallery = source.manifest.apps.any { it.kind == GALLERY }
    return tree.episodes.flatMap { episode ->
        val told = episodes.find { it.pack.header.episode == episode.number }
        val bound = episode.bindings.overrides
        val chats = told?.sent(bound.art).orEmpty()
        bound.choices.values.mapNotNull { choice ->
            val asked = told?.asked(choice) { index, place -> AskedAt(told.pack, index, place, chats, gallery) }
            asked?.let { choice to it }
        }
    }
}

/** The kind of app in title.toml that is the gallery. */
private const val GALLERY = "photos"

private fun LoweredEpisode.sent(art: Map<SourceRef, ArtBinding>): Set<String> =
    pack.ops
        .zip(sources.refs)
        .filter { (op, _) -> (op as? Op.Say)?.body is Body.Media }
        .flatMapTo(mutableSetOf()) { (_, ref) -> art[ref]?.assets.orEmpty() }

private fun LoweredEpisode.asked(
    choice: InteractionBinding,
    at: (Int, OpContext) -> AskedAt,
): AskedAt? {
    var place: OpContext = OpContext.InScene
    for ((op, ref) in pack.ops.zip(sources.refs)) {
        if (op is Op.Enter) place = op.context
        if (op is Op.Ask && ref == choice.item.ref) return at(op.interaction, place)
    }
    return null
}
