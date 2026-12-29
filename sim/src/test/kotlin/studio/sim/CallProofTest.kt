package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.director.Pace
import studio.engine.query.Ledgers
import studio.engine.query.callWords
import studio.engine.query.heldThings
import studio.engine.query.shownThings
import studio.engine.session.CallState
import studio.engine.session.call
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.PinId
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.Presentation
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Somebody at the other end wants to see what he has. Nobody leaves the call for it. */
internal class CallProofTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun aThingIsShownOnTheLineAndAWrongOneIsAnsweredThere() {
        val answered = mutableListOf<String>()
        val offered = mutableSetOf<Map<PinId, String>>()
        repeat(RUNS) { seed ->
            runLiveSession(LocalSimulation.calls, seed.toLong(), Pace.INSTANT) { state, input ->
                val asked =
                    state.interaction?.takeIf {
                        it.present == Presentation.PROOF &&
                            state.call is CallState.Connected
                    }
                if (asked != null) {
                    offered += state.heldThings()
                    assertTrue(
                        state.shownThings().all { it in state.heldThings() },
                        "Only what he has can have been shown",
                    )
                    if (input is Input.Dismiss) return@runLiveSession assertTrue(asked.dismissible)
                    assertIs<Input.Present>(input)
                    if (WRONG in state.shownThings()) {
                        answered += ((state.callWords().last() as Item.Bubble).body as Body.Text).text
                        assertTrue(input.pin !in state.shownThings(), "Nothing is shown twice")
                    }
                }
            }
        }
        assertEquals(setOf(mapOf(RIGHT to "My own key", WRONG to "Wim has a key")), offered)
        assertEquals(setOf("That is what a thief would say."), answered.toSet())
    }

    /** She shows her key on the line, after a wrong thing. Wim knows then that she lives there, and nobody who only writes. */
    @Test
    fun whatIsShownOnTheLineOnlyTheOtherEndKnows() {
        val title = calls()
        val people =
            title.title.cast.contacts
                .filter { it.kind == ContactKind.PERSON }
                .map { it.id }
        val seen = mutableListOf<Pair<Boolean, Set<ContactId>>>()
        title.evening(title.episodes.single(), Carry(), seed = SEED, policy = WrongFirst()) { _, frame ->
            assertEquals(emptyList(), Ledgers.versions(frame, FactId("home")), "She has shown it and written nothing")
            seen +=
                (WRONG in frame.shownThings()) to
                people.filterTo(mutableSetOf()) { Ledgers.known(frame, it).isNotEmpty() }
        }
        assertEquals(setOf(false to emptySet(), true to emptySet()), seen.takeWhile { it.second.isEmpty() }.toSet())
        assertEquals(setOf(setOf(WIM)), seen.dropWhile { it.second.isEmpty() }.map { it.second }.toSet())
    }

    /** The title of the calls with one line about who learns what, compiled as a writer does it. */
    private fun calls(): CompiledInputs {
        val root = folder.newFolder("p64").toPath()
        Fixtures
            .repoRoot()
            .resolve("titles/_fixtures/p64")
            .toFile()
            .copyRecursively(root.toFile())
        Files.createDirectories(root.resolve("book"))
        Files.writeString(root.resolve("book/ledger.toml"), LEDGER)
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val emitted = Emitter.emit(source, folder.newFolder("out").toPath())
        val built = assertNotNull(emitted.getOrNull(), "${emitted.problemsOrEmpty()}")
        return checkNotNull(CompiledInputs.read(built).getOrNull())
    }

    private companion object {
        const val LEDGER =
            "[[fact]]\nid = 'home'\nis = 'She lives there'\n" +
                "[[told]]\nfact = 'home'\nat = 'e1 Tell Wim what you have'\noption = 'My own key'\n"
        val WIM = ContactId("wim")
        const val RUNS = 12
        const val SEED = 64L
        val RIGHT = PinId("P02")
        val WRONG = PinId("P01")
    }
}
