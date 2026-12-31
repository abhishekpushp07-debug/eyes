package studio.engine.casefile

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.engine.query.Cases
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.PinId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.DeviceName
import studio.script.model.story.DeviceNames
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import studio.script.model.story.WatchWay

/**
 * The four days again, in which the story waits for his finger before each envelope opens. [marks] says which answer of a
 * sealed question is right, by its place. With [proof] the first one is asked for with a paper, and [tool] is what the story
 * waits with on the last day. All that he can say to one question is equally long, so two players who answer it
 * differently are never at different minutes.
 */
internal fun drawer(
    marks: List<ChoiceResult> = listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG),
    proof: Boolean = false,
    tool: String = Cases.ENVELOPE,
): List<EpisodePack> =
    FourDays.packs.map { pack ->
        when (pack.header.episode) {
            FourDays.SECOND -> pack.asking(FourDays.DRAWER) { if (proof) it.withPapers(marks) else it.marked(marks) }
            FourDays.THIRD -> pack.asking(FourDays.ONCE) { it.marked(marks) }.equallyLong()
            FourDays.LAST -> pack.waiting(tool)
            else -> pack
        }
    }

/** On the third day a device lies in his account, and a hearing closes before any envelope opens. Both ask for [flag]. */
internal fun List<EpisodePack>.withRoom(flag: String? = null): List<EpisodePack> {
    val asks = flag?.let { checkNotNull(FlagExpr.parse(it).getOrNull()) }
    return map { if (it.header.episode == FourDays.THIRD) it.withRoom(asks) else it }
}

private fun EpisodePack.withRoom(asks: FlagExpr?): EpisodePack {
    val olm = ContactId("olm")

    fun line(words: String) = StoryLine(header.season, FourDays.THIRD, FourDays.op(FourDays.THIRD, words).op)
    val degrees = listOf(Sitting.Degree("yes", "Yes", asks), Sitting.Degree("no", "No"))
    val seats = listOf(Sitting.Seat(olm, "Chair", Sitting.Side.BENCH))
    val room =
        Sitting(
            "The room",
            Sitting.Kind.HEARING,
            line("Give me the whole"),
            line("Tomorrow, then"),
            seats,
            emptyList(),
            degrees,
        )
    val device = WatchRule("tablet", olm, ContactId("ash"), emptyList(), WatchWay.LINKED, given = asks)
    val tables =
        mapOf(
            WatchTable.TABLE.written(WatchTable(listOf(device))),
            DeviceNames.TABLE.written(DeviceNames(mapOf("tablet" to DeviceName("SM-T510")))),
            Sittings.TABLE.written(mapOf("room" to room)),
        )
    return with(interactions, direction + tables)
}

private fun <T : Any> StoryTable<T>.written(value: T) = name to Json.encodeToJsonElement(format, value).jsonObject

/** What he takes of a sealed question: the first thing that he can say or show, or the second. */
internal const val THIS = 0
internal const val THAT = 1

/** The papers that both players hold on the second day. */
internal val laid: List<PinId> = listOf(PinId("P04"), PinId("P05"))

private fun EpisodePack.asking(
    words: String,
    change: (InteractionDef) -> InteractionDef,
) = with(interactions.map { if (words in it.prompt) change(it) else it })

private fun InteractionDef.marked(marks: List<ChoiceResult>): InteractionDef =
    with(options.mapIndexed { index, option -> option.marked(marks.getOrElse(index) { marks.last() }) })

private fun OptionDef.marked(mark: ChoiceResult) =
    OptionDef(label, say, mark, pins, targets, flags, meters, outcome, glyph)

/** One option for each paper, and all that comes of it as it was. */
private fun InteractionDef.withPapers(marks: List<ChoiceResult>): InteractionDef {
    val taking =
        laid.mapIndexed { index, pin ->
            val old = options[index]
            OptionDef(old.label, null, marks[index], listOf(pin), emptyList(), old.flags, old.meters, old.outcome)
        }
    return InteractionDef(Presentation.PROOF, null, Resolution.COMMIT, prompt, anchor, taking, closesAt)
}

private fun EpisodePack.equallyLong(): EpisodePack {
    val asked = interactions.map { def -> def.with(def.options.map { it.saying(it.label.evened()) }) }
    return with(asked, direction.mapValues { Json.parseToJsonElement(it.value.toString().evened()).jsonObject })
}

private fun OptionDef.saying(words: String) =
    OptionDef(words, say, result, pins, targets, flags, meters, outcome, glyph)

private fun String.evened() = replace("somebody", "another")

/** The compiler lets the story wait with an envelope. Here it waits with [tool] in the same places. */
private fun EpisodePack.waiting(tool: String): EpisodePack {
    check(interactions.any { it.tool == Cases.ENVELOPE })
    return with(interactions.map { if (it.tool == Cases.ENVELOPE) it.asking(tool) else it })
}

private fun InteractionDef.asking(tool: String) =
    InteractionDef(present, tool, resolve, "Open it.", anchor, options, closesAt)
