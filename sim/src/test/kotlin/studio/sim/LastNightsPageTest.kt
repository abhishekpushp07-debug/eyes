package studio.sim

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals

/** A page goes on in the morning where the night left it. What a writer may ask of it, a robot finds there as the player does. */
@Suppress("MagicNumber")
internal class LastNightsPageTest {
    @get:Rule val folder = TemporaryFolder()

    /** A night with one post, [between] days on which nobody writes, and a morning in which Kit writes under it and then asks for [answer]. */
    private fun play(
        answer: String,
        likes: String,
        between: Int = 0,
    ): PlaytestResult {
        val root = folder.newFolder().toPath().resolve("page")
        val season = root.resolve("seasons/s1").createDirectories()
        val quiet = List(between) { "@ Kit\n08:00 Kit: Nothing new.\n" }
        val evenings = listOf("@ Board · Nell\n20:00 Nell: Home by nine.\n") + quiet + "$MORNING\n"
        val list = List(evenings.size) { "{ id = \"e${it + 1}\", number = ${it + 1}, file = \"e${it + 1}.story\" }" }
        root.resolve("title.toml").writeText(TITLE.replace("EPISODES", list.joinToString()))
        root.resolve("cast.toml").writeText(CAST)
        for ((day, lines) in evenings.withIndex()) {
            val name = "Day ${day + 1}"
            val script = "= EP ${day + 1} | $name | ${day + 3} Mar 2031 | $name\n$lines! End\n"
            season.resolve("e${day + 1}.story").writeText(script)
        }
        season.resolve("e1.bind.toml").writeText("$POST\nlikes = [{ at = \"3 Mar 2031, 20.00\", count = 3 }$likes]\n")
        season.resolve("e${evenings.size}.bind.toml").writeText(COMMENT + ASK.replace("ANSWER", answer))
        val made = EmittedTitle(root, folder.newFolder().toPath())
        return Playtest(made.inputs.title, made.episodes, emptyList()).run(20, 1)
    }

    @Test
    fun whatTheCompilerLetsAWriterAskOfItIsInHisHand() {
        val overNight = ", { at = \"4 Mar 2031, 07.00\", count = 12 }"
        for (answer in listOf("post(home)", "comment(whom)")) {
            for (likes in listOf("", overNight)) assertAnswered(play(answer, likes), 2, "$answer$likes")
        }
    }

    /** The page still has it, whatever the evenings between them brought. */
    @Test
    fun whatIsTwoNightsOldIsInHisHandToo() {
        for (answer in listOf("post(home)", "comment(whom)")) assertAnswered(play(answer, "", between = 1), 3, answer)
    }

    private fun assertAnswered(
        season: PlaytestResult,
        evenings: Int,
        what: String,
    ) {
        assertEquals(List(evenings) { mapOf(Stop.ENDED to 20) }, season.report.stops, what)
        assertEquals(AskedProof("s1.e$evenings:6", 20, listOf(1), 0, null), season.proofs.flatten().single(), what)
    }

    private companion object {
        const val POST = "[[post]]\nid = \"home\"\nat = 'message(page, \"Home by nine\")'"
        const val COMMENT = "[[comment]]\nid = \"whom\"\non = \"home\"\nat = 'message(page, \"With whom\")'\n"
        const val MORNING = """@ Board · Nell
08:00 Kit: With whom?
@ Kit
08:10 Kit: Look at her page.
? FIND · Which one is it?
- [ok] This => Right.
- [x] That => No."""
        const val ASK = """
[[choice]]
at = "FIND · Which one is it?"
resolve = "retry"
[[choice.option]]
at = "This"
targets = ['ANSWER']
[[choice.option]]
at = "That"
targets = ['message(kit, "Look at")']
"""
        const val TITLE = """
id = "page"
name = "Page"
version = 1
engineApi = 1
apps = [{ id = "chat", kind = "chat", label = "Chats" }, { id = "wall", kind = "social", label = "Wall" }, { id = "board", kind = "social", label = "Board" }]
[[seasons]]
id = "s1"
name = "One"
episodes = [EPISODES]
[vocab]
tools = { FIND = "search" }
appNames = ["Wall", "Board"]
"""
        const val CAST = """
contacts = [{ id = "me", name = "ME", kind = "ME" }, { id = "nell", name = "Nell" }, { id = "kit", name = "Kit" }]
threads = [
  { id = "wall", written = "Wall · Kit", title = "Kit", kind = "APP", host = "wall", members = ["me", "kit"] },
  { id = "page", written = "Board · Nell", title = "Nell", kind = "APP", host = "board", members = ["me", "nell", "kit"] },
  { id = "kit", written = "Kit", title = "Kit", kind = "CHAT", host = "chat", members = ["me", "kit"] },
]
"""
    }
}
