package studio.sim

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

/** Twenty robots play a season of two evenings, in which somebody asks for a paper or a picture. */
@Suppress("MagicNumber")
internal abstract class TwoEvenings {
    @get:Rule val folder = TemporaryFolder()

    protected var seasons = 20

    /** So many [seasons] of two evenings. The second one is short, unless it asks. */
    protected fun play(
        gate: String,
        first: String,
        second: String = "10:00 Nell: Good night.",
        binding: String = ASK,
        papers: String = PAPERS,
    ): PlaytestResult {
        val made = title(gate, first, second, binding, papers).let { EmittedTitle(it, folder.newFolder().toPath()) }
        return Playtest(made.inputs.title, made.episodes, emptyList()).run(seasons, 1)
    }

    protected fun title(
        gate: String,
        first: String,
        second: String,
        binding: String,
        papers: String,
    ): Path {
        val root = folder.newFolder().toPath().resolve("lamp")
        val season = root.resolve("seasons/s1").createDirectories()
        root.resolve("title.toml").writeText(TITLE)
        root.resolve("cast.toml").writeText(CAST)
        root.resolve("files.toml").writeText(FILES.replace("GATE", gate))
        val (here, later) = if ("FIND" in second) "" to binding else binding to ""
        season.resolve("e1.story").writeText("= EP 1 | One | 3 Mar 2031 | One\n$first\n! End\n")
        season.resolve("e2.story").writeText("= EP 2 | Two | 4 Mar 2031 | Two\n@ Nell\n$second\n! End\n")
        season.resolve("e1.bind.toml").writeText(papers + here)
        season.resolve("e2.bind.toml").writeText(later)
        return root
    }

    protected val PlaytestResult.stops get() = report.stops
    protected val PlaytestResult.found get() = proofs.flatten().filter { it.without > 0 }
    protected val ended = mapOf(Stop.ENDED to 20)
    protected val still = mapOf(Stop.SOFT_LOCK to 20)

    companion object {
        const val SENT = "[[art]]\nat = 'message(nell, \"Look at\")'\nassets = [\"gate\"]\nalt = \"A gate.\"\n"
        const val MOVED = "@ Nell\n10:00 Nell: She moved in on the fourteenth of July."
        const val HELLO = "@ Nell\n10:00 Nell: Look at the list."
        const val LIST = "10:03 Nell: I send you the list."
        const val WAY = "? Which way?\n- [ok] Left => Fine. {LEFT}\n- [ok] Right => Fine."
        const val FIND = "? FIND · Who has a key?\n- [ok] Lorne => Right.\n- [x] Nobody => No."
        const val AT_LINE = "{ episode = 1, anchor = 'message(nell, \"I send you\")' }"
        const val ASK = """
[[choice]]
at = "FIND · Who has a key?"
resolve = "retry"
[[choice.option]]
at = "Lorne"
targets = ['line(keys, 2)']
[[choice.option]]
at = "Nobody"
targets = ['line(keys, 1)']
"""
        val MADE = ASK.replace("line(keys, 2)", "detail(gate, made)")

        fun photo(more: String = "") =
            "[[photo]]\nasset = \"gate\"\n${more}made = \"30 Jan 2031, 08.02\"\ndevice = \"Rear camera\"\n"

        const val LOCK = """
[[lock]]
id = "shed"
pad = { kind = "digits", length = 4, marks = [0, 1, 4, 7] }
minutes = 1
before = { folder = "shed" }
at = "UNLOCK"
clues = ['message(nell, "She moved")']
[[choice]]
at = "UNLOCK"
deadline = 60
[[choice.option]]
at = "The day"
targets = ['text("1407")']
[[choice.option]]
at = "Leave it"
onTimeout = true
"""
        const val FILM = """
[[film]]
id = "yard"
size = { frames = 105, fps = 15 }
poster = "yard-poster"
strip = { sheet = "yard-strip", columns = 4, rows = 6, count = 24 }
opening = true
[[film.seen]]
from = 2.0
to = 5.5
text = "The gate stands open."
still = "gate"
"""
        const val PAPERS = """
[[doc]]
id = "keys"
template = "typed"
pages = ["One key: Kit.\nSecond key: Lorne."]
"""
        const val TITLE = """
id = "lamp"
name = "Lamp"
version = 1
engineApi = 1
apps = [{ id = "chat", kind = "chat", label = "Chats" }, { id = "files", kind = "files", label = "Files" }, { id = "evidence", kind = "evidence", label = "Evidence" }]
[[seasons]]
id = "s1"
name = "One"
episodes = [{ id = "e1", number = 1, file = "e1.story" }, { id = "e2", number = 2, file = "e2.story" }]
[vocab]
tools = { FIND = "search", UNLOCK = "unlock" }
"""
        const val CAST = """
contacts = [{ id = "me", name = "ME", kind = "ME" }, { id = "nell", name = "Nell" }]
threads = [{ id = "nell", written = "Nell", title = "Nell", kind = "CHAT", host = "chat", members = ["me", "nell"] }]
"""
        const val FILES = """
[[folder]]
id = "shed"
name = "Shed"
[[file]]
id = "keys"
folder = "shed"
name = "Who has a key"
kind = "document"
date = "3 Mar 2031"
doc = "keys"
visibleFrom = GATE
"""
    }
}
