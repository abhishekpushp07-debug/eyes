package studio.sim

import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

/** The side of the screen a row stands on. A note stands in the middle: an event, a narration, a pin. */
public enum class DeskSide { THEM, YOU, NOTE }

/** [line] is where it stands in the script. What an answer brought has the line of that. */
public class DeskRow internal constructor(
    public val side: DeskSide,
    public val text: String,
    public val name: String? = null,
    public val time: String? = null,
    public val line: Int? = null,
)

/** What the phone shows at this moment: the place, all that stands there so far, and the question that is open. */
public class DeskTalk internal constructor(
    public val place: String,
    public val rows: List<DeskRow>,
    public val question: String?,
)

/** Puts the phone's own items into words. An event has the words of its line in the [script]. */
internal class DeskWords(
    private val title: TitlePack,
    private val episode: LoweredEpisode,
    private val script: List<String>,
) {
    private val lexicon = Lexicons.layered(title.lexicon).value

    fun talk(steps: List<Step>): DeskTalk = talk(steps, place(steps))

    fun talks(steps: List<Step>): List<DeskTalk> {
        val places = steps.flatMap { it.emits }.filterIsInstance<Emit.ItemAdded>().map { it.context }
        return (listOf(place(steps)) + places).distinct().map { talk(steps, it) }.filter { it.rows.isNotEmpty() }
    }

    private fun place(steps: List<Step>): OpContext =
        steps.flatMap { it.emits }.mapNotNull(::context).lastOrNull() ?: OpContext.InScene

    private fun talk(
        steps: List<Step>,
        place: OpContext,
    ): DeskTalk {
        val added = steps.flatMap { it.emits }.filterIsInstance<Emit.ItemAdded>()
        val world = steps.last().world
        val items =
            when (place) {
                is OpContext.InThread -> world.threads[place.id]?.items.orEmpty()
                else -> added.filter { it.context == place }.map { it.item }
            }
        val lines = added.associate { it.item.seq to it.pc }
        val group = (place as? OpContext.InThread)?.let { thread(it.id)?.kind } == ThreadKind.GROUP
        val rows = items.map { item -> row(item, world.player, group, lines[item.seq]) }
        val question = world.pending.interaction?.let { episode.pack.interactions[it].prompt }
        return DeskTalk(name(place), rows, question)
    }

    private fun context(emit: Emit): OpContext? =
        when (emit) {
            is Emit.ContextEntered -> emit.context
            is Emit.ItemAdded -> emit.context
            else -> null
        }

    private fun row(
        item: Item,
        player: ContactId,
        group: Boolean,
        pc: Int?,
    ): DeskRow {
        val from = (item as? Item.Bubble)?.from ?: (item as? Item.Deleted)?.from
        val words = words(item, pc)
        val line = pc?.let { episode.sources.refs[it].line }
        if (from == null) return DeskRow(DeskSide.NOTE, words, line = line)
        val time = item.at?.clock?.format()
        if (from == player) return DeskRow(DeskSide.YOU, words, time = time, line = line)
        val name =
            title.cast.contacts
                .find { it.id == from }
                ?.name
        return DeskRow(DeskSide.THEM, words, name.takeIf { group }, time, line)
    }

    private fun words(
        item: Item,
        pc: Int?,
    ): String =
        when (item) {
            is Item.Bubble -> body(item.body)
            is Item.Pill -> event(item, pc)
            is Item.Narration -> item.beats.joinToString(BETWEEN)
            is Item.SceneHeader -> place(item)
            is Item.PinDrop -> pin(item)
            is Item.PlayerAction -> item.label
            is Item.CardEarned -> item.text
            is Item.Deleted -> lexicon.text(LexKeys.CHAT_DELETED)
        }

    /** An event inside an answer has no line of its own. Then it is told by who does it and what it is. */
    private fun event(
        item: Item.Pill,
        pc: Int?,
    ) = pc?.let(::written) ?: (item.event.fields.values + item.event.kind.replace('.', ' ')).joinToString(BETWEEN)

    private fun place(item: Item.SceneHeader) = episode.pack.places[item.place] ?: item.place.value

    private fun pin(item: Item.PinDrop) =
        episode.pack.pins
            .find { it.id == item.pin }
            ?.title ?: item.pin.value

    private fun body(body: Body): String =
        when (body) {
            is Body.Text -> body.text
            is Body.Media -> listOf(body.kind, body.caption).filter(String::isNotEmpty).joinToString(BETWEEN)
            is Body.Forward -> body.what
            is Body.Doc -> body.name
        }

    private fun written(pc: Int): String? =
        script
            .getOrNull(
                episode.sources.refs[pc]
                    .line
                    .dec(),
            )?.removePrefix(EVENT)

    private fun thread(id: ThreadId) = title.cast.threads.find { it.id == id }

    private fun name(place: OpContext): String =
        when (place) {
            is OpContext.InThread -> {
                thread(place.id)?.title ?: place.id.value
            }

            is OpContext.InApp -> {
                title.manifest.apps
                    .find { it.id == place.id }
                    ?.label ?: place.id.value
            }

            OpContext.InScene -> {
                title.manifest.name
            }
        }

    private companion object {
        const val EVENT = "* "
        const val BETWEEN = " · "
    }
}
