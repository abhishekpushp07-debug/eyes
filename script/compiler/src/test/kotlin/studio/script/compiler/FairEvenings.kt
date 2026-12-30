package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.SocialFairPlay
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Target

/** Evenings with one post of Ines at 22:05 and somebody who asks about it, and what the writer is told of them. */
internal object FairEvenings {
    val BUS = PostTarget("night-bus")
    const val ADVICE =
        "Let it stay longer as it is, ask earlier, or pin it for the player with a + line " +
            "on every road that leads here"
    const val POSTED = "@ Noticeboard · Ines\n22:05 Ines: On the night bus.\n+ P09 | A ticket | Paid in coins."
    const val STORY = "[[story]]\nid = \"night-bus\"\nat = 'message(page, \"On the night bus\")'\nminutes = 600\n"
    const val FORK = "@ Bruno\n? Wait for her?\n- [ok] Stay => You wait. {STAY}\n- [ok] Go => You leave. {GO}"
    const val PIN = "+ P01 | The bus | Number 12 in the window."

    /** The story hands the pin over by itself. */
    const val GIVEN = "[[pin]]\nid = \"P01\"\nsource = 'message(page, 22:05, \"On the night bus\")'\n"

    /** The player has to take it. */
    const val FOUND = "${GIVEN}grant = \"manual\"\n"

    fun lines(problems: List<Problem>) =
        problems.map { "${it.ref?.file?.substringAfterLast('/')}:${it.ref?.line} ${it.message}" }

    /** What stops a build, from the files of a title to the words of the problem. */
    fun refusals(vararg evenings: Evening) = FeedTitle(*evenings).faults

    /** The same for any [answer], put into the question without a binding. */
    fun refusals(
        answer: Target,
        vararg evenings: Evening,
    ): List<String> =
        FeedTitle(*evenings).read { source ->
            val season = checkSeason(source, source.manifest.seasons.single())
            val problems =
                SocialFairPlay.check(
                    SeasonInput(source, season.tree, season.episodes.map { it.asking(answer) }),
                )
            lines(problems.filter { it.severity == Severity.ERROR })
        }

    private fun LoweredEpisode.asking(answer: Target): LoweredEpisode {
        val asked =
            pack.interactions.map {
                if (it.prompt != "Show him.") return@map it
                val option = OptionDef("This", targets = listOf(answer))
                InteractionDef(it.present, it.tool, it.resolve, it.prompt, it.anchor, listOf(option), it.closesAt)
            }
        return copy(
            pack =
                pack.run {
                    EpisodePack(header, ops, asked, pages, pins, places, assets, direction, infoPages, tables)
                },
        )
    }

    fun morning(
        clock: String,
        answer: String = "[pin P01] The story",
    ) = Evening(
        "@ Bruno\n$clock Bruno: Which bus was it?\n? Show him.\n- $answer => He nods.\n- [pin P09 x] The ticket => No.",
    )

    /** The answer as the writer types it. */
    fun typed(
        clock: String,
        answer: String,
    ) = Evening(
        "@ Bruno\n$clock Bruno: Which bus was it?\n? Show him.\n- [ok] This => He nods.\n- [x] That => No.",
        "[[choice]]\nat = \"Show him\"\npresent = \"tool\"\ntool = \"search\"\n" +
            "[[choice.option]]\nat = \"This\"\ntargets = ['$answer']\n" +
            "[[choice.option]]\nat = \"That\"\ntargets = ['pin(P09)']\n",
    )

    fun onlyIf(
        flag: String,
        lines: String,
    ) = "% IF $flag | Only then\n$lines\n% END"
}
