package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.fileDeclarations
import studio.script.model.story.Excerpt
import studio.script.model.story.Excerpts
import studio.script.model.story.Spelling

/** What is said about the whole of a paper must not contradict what a player can count on the pages the phone shows. */
internal object FindRules : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val table = input.books.of(Excerpts.TABLE) ?: return emptyList()
        val files = input.source.fileDeclarations().getOrNull()
        val documents = input.tree.episodes.flatMap { it.bindings.overrides.documents }
        return table.faults("paper", table.value.paper, ProblemCode.BIND_FIND_COUNT) { paper ->
            val link = files?.byId?.get(paper.file)?.link
            val document = documents.find { link?.key == PAPER && it.kind == PAPER && it.id == link.value }
            val pages = document?.block?.strings("pages")
            val same =
                paper.counts.keys
                    .groupBy(Spelling::tokens)
                    .values
                    .find { it.size > ONE }
            val twice = table.value.of(paper.file) !== paper
            when {
                pages == null -> {
                    Fault(
                        "file",
                        "'${paper.file}' is not a document of files.toml${files.near(paper.file)}",
                    )
                }

                twice -> {
                    Fault("file", "'${paper.file}' has a block already")
                }

                paper.pages <= pages.size -> {
                    val shows = if (pages.size == ONE) "1 page" else "${pages.size} pages"
                    Fault("pages", "The phone shows $shows. $WHOLE")
                }

                same != null -> {
                    Fault("counts", "\"${same.joinToString("\" and \"")}\" are one word. Keep one number")
                }

                else -> {
                    paper.fewer(pages)
                }
            }
        }
    }

    private fun FileDeclarations?.near(file: AssetId): String =
        this
            ?.files
            .orEmpty()
            .filter { it.link.key == PAPER && it.id != file }
            .map { it.id.value }
            .near(file.value)

    private fun Excerpt.fewer(pages: List<String>): Fault? {
        val few =
            counts.keys.associateWith { places(pages, it) }.filter { (words, places) ->
                places >
                    counts.getValue(words)
            }
        val told =
            few.entries.joinToString(" and ") { (words, places) ->
                "\"$words\" ${if (places == ONE) "once" else "$places times"}"
            }
        return if (few.isEmpty()) null else Fault("counts", "The pages on the phone already hold $told. $FEWER")
    }

    /** Counts like the search on the phone: the last word may go on, and a word belongs to one place only. */
    private fun places(
        pages: List<String>,
        words: String,
    ): Int {
        val terms = Spelling.tokens(words)
        var free = FIRST
        return pages.flatMap(Spelling::tokens).windowed(terms.size).withIndex().count { (at, run) ->
            val stands = at >= free && run.last().startsWith(terms.last()) && run.head() == terms.head()
            if (stands) free = at + terms.size
            stands
        }
    }

    private fun List<String>.head() = subList(FIRST, lastIndex)

    private const val PAPER = "doc"
    private const val FIRST = 0
    private const val ONE = 1
    private const val WHOLE = "Write how long the whole paper is. If that is all of it, take the block out"
    private const val FEWER = "The whole paper cannot have fewer"
}
