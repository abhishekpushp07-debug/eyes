package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.TitleLines
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.CaseTable
import studio.script.model.story.SealBook
import studio.script.model.story.StoryEvents

/** A silent instruction, and the line of the seal it comes from. No line of the script is ever mistaken for it. */
internal class SealPill(
    val op: Op.Sys,
    val ref: SourceRef,
    /** The closed envelope. The story waits here until he has opened it. */
    val asks: InteractionDef? = null,
)

/**
 * Where the seals of one episode stand: one pill behind the question, one before each line that opens it. They must be
 * there before any line has its number, so this reads the file early. Its faults are named later, by the reader of books.
 */
internal class SealPills private constructor(
    private val behind: Map<SourceRef, List<SealPill>>,
    private val before: Map<SourceRef, List<SealPill>>,
) {
    fun before(item: SourceRef): List<SealPill> = before[item].orEmpty()

    fun behind(item: SourceRef): List<SealPill> = behind[item].orEmpty()

    companion object {
        fun of(
            source: TitleSource,
            season: SeasonTree,
            episode: SeasonEpisode,
        ): SealPills {
            val toml = source.book[SealBook.TABLE.name]?.let { TomlSource.read(it).getOrNull() }
            val behind = mutableListOf<Pair<SourceRef, SealPill>>()
            val before = mutableListOf<Pair<SourceRef, SealPill>>()
            (toml?.data?.get("seal") as? JsonArray).orEmpty().forEachIndexed { index, row ->
                val id = ((row as? JsonObject)?.get("id") as? JsonPrimitive)?.content ?: return@forEachIndexed
                val ref = SourceRef(FILE, checkNotNull(toml).line("seal[$index]"))
                val question = season.find(row["at"], ref)
                question?.at(episode)?.let { behind.add(it to pill(StoryEvents.SEAL_CLOSED, id, ref)) }
                val envelope = (question?.item as? Item.Choice)?.let { envelope(it.prompt) }
                (row["opens"] as? JsonArray).orEmpty().mapNotNull { season.find(it, ref)?.at(episode) }.forEach {
                    before.add(it to pill(StoryEvents.SEAL_OPENED, id, ref, envelope))
                }
            }
            return SealPills(behind.byLine(), before.byLine())
        }

        /** Nothing in it is ours: it shows the question he answered, and there is only one thing to do with it. */
        private fun envelope(prompt: String): InteractionDef {
            val open = OptionDef(prompt, targets = listOf(Target.Pick(ONLY)))
            return InteractionDef(Presentation.TOOL, CaseTable.ENVELOPE, Resolution.COMMIT, prompt, null, listOf(open))
        }

        private fun List<Pair<SourceRef, SealPill>>.byLine() = groupBy({ it.first }) { it.second }

        private fun pill(
            kind: String,
            id: String,
            ref: SourceRef,
            asks: InteractionDef? = null,
        ) = SealPill(Op.Sys(SysEvent(kind, mapOf(ID to id))), ref, asks)

        /** What a file of the whole title points at, or null when it is not in this season. */
        private fun SeasonTree.find(
            words: JsonElement?,
            ref: SourceRef,
        ): Found? {
            val match = TitleLines.place.matchEntire((words as? JsonPrimitive)?.content.orEmpty()) ?: return null
            val (id, number, rest) = match.destructured
            val episode = episodes.find { it.number == number.toIntOrNull() }
            if (episode == null || id !in setOf("", season.id.value)) return null
            return Anchors(this, episode).at(rest, ref).getOrNull()?.let { Found(episode, it) }
        }

        private class Found(
            private val episode: SeasonEpisode,
            val item: Item,
        ) {
            fun at(other: SeasonEpisode): SourceRef? = item.ref.takeIf { episode.number == other.number }
        }

        private const val ONLY = 0
        private const val FILE = "book/case.toml"
        private const val ID = "id"

        /** The pill that opens [id] before the line at [pc]. */
        fun opening(
            pack: EpisodePack,
            pc: Int,
            id: String,
        ): Int? = (pc downTo pack.ops.indices.first).firstOrNull { opens(pack.ops[it], id) }

        /** Whether [op] is the moment at which the seal [id] opens. */
        fun opens(
            op: Op,
            id: String,
        ): Boolean = op is Op.Sys && op.event.kind == StoryEvents.SEAL_OPENED && op.event.fields[ID] == id
    }
}
