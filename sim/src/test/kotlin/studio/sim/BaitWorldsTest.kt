package studio.sim

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.engine.director.Pace
import studio.engine.query.Ledgers
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.ThreadId
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.story.sharedWords
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The player saw that somebody reads along. She writes down where the key is, true or not, there or somewhere else. */
@Suppress("MagicNumber") // Evenings enough to come to every world.
internal class BaitWorldsTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun oneActorInOneWorldAndNoneInThree() {
        val title = written()
        val facts = listOf("pot", "pocket").map(::FactId)
        val worlds = mutableMapOf<Set<String>, List<Pair<ContactId?, String>>>()
        for (seed in seeds) {
            val player = Player(title, facts)
            val flags = title.evening(title.episodes.single(), Carry(), seed, Pace.NORMAL, look = player).flags
            val (own, came) = player.night()
            assertEquals(setOf(TOVE), player.noticed, "Season $seed: the sign, before she is asked")
            val reads = Ledgers.known(checkNotNull(player.last), RASK).map { it.on }
            assertEquals(listOf(own.on).filter { it == TOVE }, reads, "Season $seed: true or not, he reads it")
            val back = came.filter { sharedWords(own.words, it.second).isNotEmpty() }
            assertEquals(came.filter { it.first == RASK }, back, "Season $seed: only he has her words")
            worlds[flags.map { it.value }.toSet()] = came
        }
        val said = setOf("LIE", "PLAIN")
        assertEquals(said.flatMap { listOf(setOf(it, "THERE"), setOf(it, "ELSEWHERE")) }.toSet(), worlds.keys)
        val quiet = (worlds - setOf(BAIT)).values.toSet().single()
        assertEquals(listOf(RASK to "Nothing under the blue pot, Ona. Only me."), worlds.getValue(BAIT) - quiet)
    }

    /** The third evening of the phase's own title: whoever paid is read, and the lie goes to one of the two. */
    @Test
    fun whoeverWasReadBringsHimToTheKiln() {
        val title = checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p61")).getOrNull())
        val worlds = mutableMapOf<Pair<ThreadId, Boolean>, Boolean>()
        for (seed in seeds) {
            val player = Player(title, listOf(FactId("kiln")))
            val end =
                title.episodes.fold(
                    Carry(),
                ) { carry, pack -> title.evening(pack, carry, seed, Pace.NORMAL, look = player) }
            val (own, came) = player.night()
            val options =
                title.episodes
                    .last()
                    .interactions[player.question]
                    .options
            val chosen = options.single { option -> option.flags.any { it in end.flags } }.label
            val name =
                title.title.cast.threads
                    .single { it.id == own.on }
                    .title
            assertEquals(chosen, name, "Season $seed: it goes to the one she chose")
            val read = ThreadId(if (end.flags.any { it.value == "BEA_PAID" }) "bea" else "ivo")
            assertEquals(setOf(read), player.noticed, "Season $seed")
            val comes = came.any { it.first == ContactId("odell") }
            assertEquals(own.on == read, comes, "Season $seed")
            worlds[own.on to (own.on == read)] = comes
        }
        assertEquals(listOf(false, false, true, true), worlds.values.sorted())
    }

    /** What she has seen with her own eyes, and what stands on her phone in the morning. */
    private class Player(
        title: CompiledInputs,
        private val facts: List<FactId>,
    ) : (TitleSession, SessionState) -> Unit {
        private val cast = title.title.cast
        private val threads = cast.threads.map { it.id }
        private val me = cast.contacts.single { it.kind == ContactKind.ME }.id
        private val signs = mutableSetOf<ThreadId>()

        /** The signs that had stood on his phone when the last question before the message was open. */
        var noticed: Set<ThreadId> = emptySet()
            private set
        var question = -1
            private set
        var last: SessionState? = null
            private set

        override fun invoke(
            session: TitleSession,
            frame: SessionState,
        ) {
            last = frame
            if (mine(frame).isNotEmpty()) return
            threads.filterTo(signs) { Watch.sign(frame, it) != null }
            question = frame.interaction?.index ?: return
            noticed = signs.toSet()
        }

        private fun mine(frame: SessionState) = facts.flatMap { Ledgers.versions(frame, it) }

        /** The one message about the key, and what others wrote to her after it. */
        fun night(): Pair<Ledgers.Version, List<Pair<ContactId?, String>>> {
            val frame = checkNotNull(last)
            val own = mine(frame).single()
            val rows = threads.flatMap { frame.view.items(OpContext.InThread(it)).toList() }
            val came =
                rows
                    .filterIsInstance<Item.Bubble>()
                    .filter {
                        it.seq > own.seq && it.from != me
                    }.sortedBy { it.seq }
            return own to came.map { it.from to (it.body as Body.Text).text }
        }
    }

    /** Written and compiled as a writer does it, so every check of a watched title has said yes to it. */
    private fun written(): CompiledInputs {
        val root = folder.newFolder("bait").toPath()
        for ((name, text) in files) {
            val file = root.resolve(name)
            Files.createDirectories(file.parent)
            Files.writeString(file, text.trimIndent() + "\n")
        }
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val out: Path = folder.newFolder("out").toPath()
        val emitted = Emitter.emit(source, out)
        val built = assertNotNull(emitted.getOrNull(), "${emitted.problemsOrEmpty()}")
        return checkNotNull(CompiledInputs.read(built).getOrNull())
    }

    private companion object {
        val seeds = List(60) { it.toLong() }
        val TOVE = ThreadId("tove")
        val RASK = ContactId("rask")
        val BAIT = setOf("LIE", "THERE")
        val files =
            mapOf(
                "title.toml" to
                    """
                    id = "bait"
                    name = "The Blue Pot"
                    version = 1
                    engineApi = 1
                    locale = "en"
                    blurb = "Somebody knows where the key is before you have told him."
                    [[seasons]]
                    id = "s1"
                    name = "One"
                    episodes = [{id="e1", number=1, file="e1.story", name="The Blue Pot"}]
                    [vocab]
                    me = "ME"
                    [[apps]]
                    id = "chat"
                    kind = "chat"
                    label = "Chat"
                    """,
                "cast.toml" to
                    listOf("Ona", "Tove", "Rask", "Runa").joinToString("\n") { name ->
                        val id = name.lowercase()
                        val kind = if (name == "Ona") "ME" else "PERSON"
                        val contact = "[[contacts]]\nid = \"$id\"\nname = \"$name\"\nkind = \"$kind\"\n"
                        val chat = "[[threads]]\nid = \"$id\"\nwritten = \"$name\"\ntitle = \"$name\"\n"
                        val people = "kind = \"CHAT\"\nhost = \"chat\"\nmembers = [\"ona\", \"$id\"]\n"
                        if (kind == "ME") contact else contact + chat + people
                    },
                "seasons/s1/e1.story" to
                    """
                    = EP 1 | The Blue Pot | 4 Mar 2031 | Somebody knows where the key is before you have told him.
                    @ Tove
                    18:02 Tove: Are you in?
                    18:02 ME: Not for long.
                    18:04 Tove: Then eat something first.
                    @ Runa
                    18:06 Runa: Was that soup yours?
                    18:06 ME: It was.
                    18:07 Runa: It was good.
                    ? What do you write down?
                    - [ok] Where it is not => {LIE}
                    - [ok] Where it is => {PLAIN}
                    ? Who gets it?
                    - [ok] Tove => {THERE}
                    - [ok] Runa => {ELSEWHERE}
                    % IF LIE+THERE | One
                    @ Tove
                    18:20 ME: The key lies under the blue pot tonight.
                    % END
                    % IF LIE+ELSEWHERE | Two
                    @ Runa
                    18:20 ME: The key lies under the blue pot tonight.
                    % END
                    % IF PLAIN+THERE | Three
                    @ Tove
                    18:20 ME: The key stays in my pocket tonight.
                    % END
                    % IF PLAIN+ELSEWHERE | Four
                    @ Runa
                    18:20 ME: The key stays in my pocket tonight.
                    % END
                    % IF LIE+THERE | He went and looked
                    @ Rask
                    23:12 Rask: Nothing under the blue pot, Ona. Only me.
                    % END
                    @ Tove
                    23:30 Tove: Are you still up?
                    ! Done
                    """,
                "book/watch.toml" to
                    """
                    [[watch]]
                    id = "tablet"
                    reader = "rask"
                    through = "tove"
                    way = "linked"
                    over = ["tove"]
                    """,
                "book/ledger.toml" to
                    """
                    [[fact]]
                    id = "pot"
                    is = "The key is where she says it is"
                    false = true
                    told = ['e1 message(tove, "The key lies")', 'e1 message(runa, "The key lies")']
                    acts = ['e1 message(rask, "Nothing under")']
                    [[fact]]
                    id = "pocket"
                    is = "She has the key on her"
                    told = ['e1 message(tove, "The key stays")', 'e1 message(runa, "The key stays")']
                    """,
            )
    }
}
