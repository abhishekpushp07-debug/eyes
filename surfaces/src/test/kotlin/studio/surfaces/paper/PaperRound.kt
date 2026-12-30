package studio.surfaces.paper

import androidx.compose.runtime.CompositionLocalProvider
import studio.apps.files.doc.comparisonPages
import studio.engine.paper.Papers
import studio.engine.query.InteractionView
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.ClaimId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PaperSheet
import studio.surfaces.SpokenTarget
import studio.surfaces.coach.coached
import studio.surfaces.compare.ComparePlugin
import studio.surfaces.search.SearchFeedback
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

/** Every form of paper once, asked in one episode, drawn by the plugin of the app and answered through the session. */
internal class PaperRound(
    questions: List<Papers.Question> = PaperSample.run { listOf(machines, pressed, lit, torn, folded, covered) },
    asked: List<PaperAsk> = asks,
) : AutoCloseable {
    private val samples = questions.flatMap { listOf(it.held) + it.others }
    private val papers =
        PaperSession(
            HandNotes.sheets + samples.associate { it.source.file to it.record() },
            asked,
            samples
                .associate { sheet ->
                    sheet.file to sheet.source.passages.map { it.second }
                }.filterValues { it.isNotEmpty() },
        )
    private val tool =
        ComparePlugin(
            papers.session,
            SpokenTarget(),
            SearchFeedback(papers.session).choices,
            comparisonPages(papers.session, papers.pack),
        ) { PaperSample.picture(it) }.coached(papers.session)

    val prompt: InteractionView? get() = papers.prompt
    val coached: List<String> get() = papers.session.state.value.viewState.coached

    val saved: Map<String, String> get() = papers.saved()

    /** In its order: `sent` is an answer that reached the host, which closes the tool, `missed` one that settled nothing. */
    val heard = mutableListOf<String>()

    /** The open question as a reader finds it. */
    fun read(play: PaperPlay.() -> Unit) {
        val request = SurfaceRequest(tool.kind, checkNotNull(prompt))
        spokenScreen({
            CompositionLocalProvider(
                LocalStudioLexicon provides Words.of("en"),
                LocalAnswerMiss provides { heard += "missed" },
            ) { tool.Surface(request, Answers()) }
        }) { PaperPlay(this, emptyList()).play() }
    }

    /** The story shows something new, and nothing of it has reached the screen yet. */
    fun publish() = papers.publish()

    override fun close() = papers.close()

    private inner class Answers : SurfaceHost<Target> {
        override fun submit(target: Target) {
            heard += "sent"
            papers.submit(target)
        }

        override fun choose(optionIndex: Int): Unit = error("Nobody reads a list here")

        override fun dismiss(): Unit = error("Nobody leaves")
    }

    private fun Papers.Sheet.record() = PaperSheet(size, emptyList(), machine, relief, layers, torn, folds, envelope)

    companion object {
        private const val BRIGHT = 100f
        private const val NOTES = 2

        private fun proof(
            later: String,
            vararg places: String,
        ) = Target.Against(
            ClaimId("same"),
            SetOf(places.map { Target.Hotspot(AssetId(later), it) }.toSet(), places.size),
        )

        private fun file(id: String) = Target.File(AssetId(id))

        private fun place(
            paper: String,
            id: String,
        ) = Target.Hotspot(AssetId(paper), id)

        private val asks =
            listOf(
                PaperAsk("hand", "note-a", proof("note-c", "tail", "cross-stroke", "dot"), "note-c"),
                PaperAsk("machine", "first", proof("second", "leading", "after-stop"), "second"),
                PaperAsk("light", "pad", place("pad", "number")),
                PaperAsk("layers", "slip", place("slip", "line")),
                PaperAsk("fit", "upper", file("near")),
                PaperAsk("fit", "letter", file("long")),
                PaperAsk(
                    "bars",
                    "receipt",
                    Target.Against(ClaimId("norton"), place("receipt", "bar-1")),
                    words = listOf("Norton", "Weatherby", "Lee"),
                ),
            )

        /** Three letters that agree, each touched on both notes. */
        val marks: PaperPlay.() -> Unit = {
            for (trait in listOf("Tail of the g", "Cross-stroke", "Dot of the i")) {
                repeat(NOTES) { check(actions().first { trait in it.label }.action()) }
            }
        }

        /** The way to each answer by what the screen says, in the order of the questions. */
        val roads: List<Pair<String, PaperPlay.() -> Unit>> =
            listOf(
                "hand" to {
                    marks()
                    pick("One hand")
                },
                "machine" to {
                    keep("Line gap")
                    keep("After a full stop")
                    pick("One machine")
                },
                "light" to {
                    press("Low lamp on the left")
                    press("Pressed into the paper: No 3864")
                    pick("Use this place")
                },
                "layers" to {
                    slide("Light behind the page", BRIGHT)
                    press("Rubbed out: Take it back on Tuesday")
                    pick("Use this place")
                },
                "fit" to {
                    press("Half from the coat")
                    pick("Lay it against the tear")
                    pick("Use this piece")
                },
                "fit" to {
                    actions().forEach { check(it.action()) }
                    press("Long envelope")
                    pick("Slide it in")
                    pick("Use this envelope")
                },
                "bars" to {
                    press("Covered, letters: 6")
                    pick("Norton")
                    pick("Use this bar")
                },
            )
    }
}
