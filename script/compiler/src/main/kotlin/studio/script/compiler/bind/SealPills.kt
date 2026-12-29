package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.SourceRef
import studio.script.compiler.lower.TitleLines
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.SealBook
import studio.script.model.story.StoryEvents

/** A silent instruction, and the line of the seal it comes from. No line of the script is ever mistaken for it. */
internal class SealPill(
    val op: Op.Sys,
    val ref: SourceRef,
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
            val anchors = Anchors(season, episode)
            val behind = mutableListOf<Pair<SourceRef, SealPill>>()
            val before = mutableListOf<Pair<SourceRef, SealPill>>()
            (toml?.data?.get("seal") as? JsonArray).orEmpty().forEachIndexed { index, row ->
                val id = ((row as? JsonObject)?.get("id") as? JsonPrimitive)?.content ?: return@forEachIndexed
                val ref = SourceRef(FILE, checkNotNull(toml).line("seal[$index]"))
                anchors.find(row["at"], ref)?.let { behind.add(it to pill(StoryEvents.SEAL_CLOSED, id, ref)) }
                (row["opens"] as? JsonArray).orEmpty().mapNotNull { anchors.find(it, ref) }.forEach {
                    before.add(it to pill(StoryEvents.SEAL_OPENED, id, ref))
                }
            }
            return SealPills(behind.byLine(), before.byLine())
        }

        private fun List<Pair<SourceRef, SealPill>>.byLine() = groupBy({ it.first }) { it.second }

        private fun pill(
            kind: String,
            id: String,
            ref: SourceRef,
        ) = SealPill(Op.Sys(SysEvent(kind, mapOf(ID to id))), ref)

        /** The line of this episode that a file of the whole title points at, or null when it points elsewhere. */
        private fun Anchors.find(
            words: Any?,
            ref: SourceRef,
        ): SourceRef? {
            val match = TitleLines.place.matchEntire((words as? JsonPrimitive)?.content.orEmpty()) ?: return null
            val (season, number, rest) = match.destructured
            if (number.toIntOrNull() != episode.number || season !in setOf("", tree.season.id.value)) return null
            return at(rest, ref).getOrNull()?.ref
        }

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
