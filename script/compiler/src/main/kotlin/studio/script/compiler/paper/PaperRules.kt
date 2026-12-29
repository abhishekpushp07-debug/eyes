package studio.script.compiler.paper

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.FileEntry
import studio.script.compiler.bind.Overrides
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.invalid
import studio.script.compiler.check.SeasonCheck
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.place
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Written
import studio.script.model.ContactKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.story.PaperSheet
import studio.script.model.story.PaperTable
import studio.script.model.story.StoryTable

/** Table "papers" as the writer types it. Here a mistake is told; at run time `PAPERS` leaves the broken sheet out. */
internal val writtenPapers: StoryTable<Map<String, PaperSheet>> =
    StoryTable(PaperTable.NAME, MapSerializer(String.serializer(), PaperSheet.serializer()), picture = true)

/** One sheet of an episode, the words on its page and the line where it is written. */
internal class PaperRecord(
    val file: AssetId,
    val sheet: PaperSheet,
    val page: String,
    val ref: SourceRef,
)

/** What the type of the table cannot see: the page under a sheet, the other sheets and the questions about them. */
internal object PaperRules : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val files =
            input.source
                .fileDeclarations()
                .getOrNull()
                ?.files
                .orEmpty()
        val roads = input.roads()
        return input.tree.episodes.zip(input.episodes).flatMap { (episode, lowered) ->
            val overrides = episode.bindings.overrides
            val pages = overrides.file?.pages(files).orEmpty()
            val papers = lowered.tables.of(writtenPapers)
            val records = papers?.records(pages).orEmpty()
            papers?.faults(pages).orEmpty().ifEmpty {
                PaperChecks.problems(records) +
                    overrides.questions(records, lowered, roads)
            }
        }
    }

    /** As in the engine, every page of the episode is a sheet as soon as one of them carries something. */
    private fun Written<Map<String, PaperSheet>>.records(pages: Map<AssetId, String>): List<PaperRecord> =
        pages.map { (file, page) -> PaperRecord(file, value[file.value] ?: PaperSheet(), page, at(path(file.value))) }

    private fun Written<Map<String, PaperSheet>>.faults(pages: Map<AssetId, String>): List<Problem> =
        value.mapNotNull { (file, sheet) ->
            val part = sheet.fault()?.name?.lowercase()
            if (AssetId(file) !in pages) {
                val told = "No page and no picture \"$file\" in this episode to lay a paper on"
                invalid(at(path(file)), told, ProblemCode.BIND_PAPER_UNKNOWN)
            } else if (part != null) {
                val told = "Paper $file: its $part cannot be. docs/bindings/papers.md has the limits"
                invalid(at(path(file) + ".$part"), told, ProblemCode.BIND_PAPER_INVALID)
            } else {
                null
            }
        }

    private fun Overrides.questions(
        records: List<PaperRecord>,
        episode: LoweredEpisode,
        roads: PaperRoads?,
    ): List<Problem> {
        val desk = PaperQuestions(records.associateBy(PaperRecord::file))
        return choices.flatMap { (line, choice) ->
            val answers = choice.item.options.flatMap { targets[it.ref].orEmpty() }
            val told = desk.told(choice.block, choice.item.options.map { it.label })
            (told + answers.mapNotNull { desk.fault(choice.block, it) }).ifEmpty {
                val place = episode.place(line) ?: return@ifEmpty emptyList()
                val needs = desk.needs(choice.block, episode.pack.options(place.op))
                roads?.problems(choice.block.ref, place, needs).orEmpty()
            }
        }
    }

    private fun EpisodePack.options(pc: Int): List<OptionDef> =
        (ops[pc] as? Op.Ask)?.let { interactions[it.interaction].options }.orEmpty()

    private fun SeasonInput.roads(): PaperRoads? =
        source.cast.contacts
            .singleOrNull { it.kind == ContactKind.ME }
            ?.let { PaperRoads(this, it.id) }

    private fun path(file: String) = "${PaperTable.NAME}.$file"
}

/** Everything a paper can be laid on, with its words. A picture has none. */
private fun BindingFile.pages(files: List<FileEntry>): Map<AssetId, String> {
    val pages = blocks("doc").associate { it["id"] to it.strings("pages").joinToString("\n") }
    return buildMap {
        for (file in files) {
            val page = if (file.link.key == "image") "" else pages[file.link.value].takeIf { file.link.key == "doc" }
            if (page != null) put(file.id, page)
        }
    }
}

/** The sheets while the questions are still being read. What is wrong with one is told by [PaperRules]. */
internal fun BindingFile.sheet(file: AssetId): PaperSheet? {
    val papers = story?.source?.data?.get(PaperTable.NAME) as? JsonObject
    return (papers?.get(file.value) as? JsonObject)?.let(PaperTable::sheet)
}
