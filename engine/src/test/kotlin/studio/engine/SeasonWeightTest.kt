package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.ending.Seasons
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.world.AttemptState
import studio.engine.world.Carry
import studio.engine.world.EpisodeResult
import studio.engine.world.InteractionRecord
import studio.engine.world.Inventory
import studio.engine.world.PinState
import studio.engine.world.PinUse
import studio.engine.world.Replay
import studio.engine.world.SeasonFacts
import studio.engine.world.SeasonState
import studio.engine.world.Stats
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.Hash
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A long season by a player who answers everything and keeps every paper, written with the codec of the game. */
internal class SeasonWeightTest {
    private val nothing = Carry()

    /**
     * What a finished evening is made of, each part with the bytes that it may take in the whole save. When a part grows,
     * the test says which one it was.
     */
    private val parts =
        listOf(
            Part("flags", MOST_FLAGS) { it.copy(carry = it.carry.copy(flags = nothing.flags)) },
            Part("pins", MOST_PINS) { it.copy(carry = it.carry.copy(inventory = nothing.inventory)) },
            Part("answers", MOST_ANSWERS) { it.copy(attempts = persistentListOf()) },
            Part("journal", MOST_JOURNAL) { it.copy(replay = Replay()) },
            Part("facts", MOST_FACTS) { it.copy(carry = it.carry.copy(facts = null)) },
        )

    private class Part(
        val name: String,
        val most: Int,
        val without: (EpisodeResult) -> EpisodeResult,
    )

    private fun <T> share(
        all: List<T>,
        evening: Int,
    ): List<T> = all.take(all.size * evening / EVENINGS)

    private fun evening(number: Int): EpisodeResult {
        val numbers =
            generateSequence(
                Rng(number.toLong()).nextInt(BOUND),
            ) { it.second.nextInt(BOUND) }.map { it.first }
        val random = numbers.iterator()
        val pins = share(List(PINS) { PinId("P${it.inc()}") }, number)
        val flags = share(List(FLAGS) { FlagId("${roads[it % roads.size]}_$it") }, number)
        val answers =
            List(ANSWERED) {
                val laid = List(LAID) { pins[random.next() % pins.size] }.toPersistentList()
                InteractionRecord(
                    it,
                    Presentation.PROOF,
                    AttemptState.RESOLVED,
                    TWICE,
                    random.next() % LAID,
                    laid,
                    FIRST,
                )
            }
        val codes = List(ANSWERED * CODES) { random.next() % CHATS }
        return EpisodeResult(
            Carry(flags.toPersistentSet(), held(pins), facts = facts(number)),
            Stats(ANSWERED, pinsHeld = pins.size),
            answers.toPersistentList(),
            playSeconds = SECONDS,
            journalHash = Hash.fnv1a64(codes.toString()),
            replay = Replay(number.toLong(), codes.toPersistentList()),
        )
    }

    /** Each paper has been held up twice. */
    private fun held(pins: List<PinId>): Inventory {
        val states =
            pins.withIndex().associate { (index, pin) ->
                val shown =
                    List(TWICE) {
                        PinUse(
                            index % ANSWERED,
                            ChoiceResult.entries[it],
                            index * EVENINGS / PINS + it,
                        )
                    }
                val from = "message(chat-${index % CHATS},A line that somebody wrote, number $index)"
                pin to PinState((index * ROW) % BOUND, from, shown.toPersistentList())
            }
        return Inventory(states.toPersistentMap())
    }

    private fun facts(number: Int): SeasonFacts {
        val people = List(CHATS) { ContactId("person-$it") }
        return SeasonFacts(
            List(GROUPS) { ThreadId("group-$it") to people.drop(it).toPersistentList() }.toMap().toPersistentMap(),
            people.associateWith { "22:41" }.toPersistentMap(),
            threads = share(List(EVENINGS) { ThreadId("chat-$it") }, number).toPersistentSet(),
        )
    }

    private fun size(evenings: List<EpisodeResult>): Int =
        SaveCodec.encode(SaveFile(TitleId("weight"), FIRST, season = SeasonState(evenings.toPersistentList()))).size

    @Test
    fun aLongSeasonIsLight() {
        val season = List(EVENINGS) { evening(it.inc()) }
        val whole = size(season)
        val weights = parts.associateWith { whole - size(season.map(it.without)) }
        val evenings = List(EVENINGS) { size(season.take(it.inc())) - size(season.take(it)) }
        val table = weights.entries.joinToString { (part, weight) -> "${part.name} $weight of ${part.most}" }
        System.out.appendLine("$EVENINGS evenings: $whole bytes, the heaviest ${evenings.max()}, $table")
        val grown = weights.filter { (part, weight) -> weight > part.most }.map { it.key.name }
        assertEquals(emptyList(), grown, table)
        assertTrue(whole < SAVE && evenings.max() < EVENING, "$evenings, $table")
    }

    /** Who was where, and which chats he has: a little for each conversation and each person (decision 129). */
    @Test
    fun theFactsOfASeasonAreALittleForEachConversationAndPerson() {
        val long = evening(EVENINGS)
        assertTrue(weight(long) <= FACT * (GROUPS + EVENINGS + CHATS), "${weight(long)} bytes after a long season")
        for (id in listOf("p72", "p73")) {
            val seasons = Seasons(id)
            val known = seasons.title.cast.run { threads.size + contacts.size }
            val weights =
                List(SEEDS) { seed ->
                    seasons
                        .play(seed.toLong())
                        .season.results
                        .map(::weight)
                }.flatten()
            System.out.appendLine("$id: the facts weigh ${weights.max()} of ${FACT * known} bytes")
            assertTrue(weights.max() in FIRST..FACT * known, "$id: $weights bytes for $known conversations and people")
        }
    }

    private fun weight(evening: EpisodeResult): Int =
        size(listOf(evening)) - size(listOf(evening.copy(carry = evening.carry.copy(facts = null))))

    private companion object {
        const val FIRST = 1
        const val FACT = 16
        const val SEEDS = 8
        const val EVENINGS = 16
        const val FLAGS = 300
        const val PINS = 200
        const val ANSWERED = 32
        const val LAID = 3
        const val TWICE = 2
        const val CODES = 5
        const val CHATS = 12
        const val GROUPS = 4
        const val ROW = 37
        const val BOUND = 1_000
        const val SECONDS = 3_600L
        const val MOST_FLAGS = 8_600
        const val MOST_PINS = 34_000
        const val MOST_ANSWERS = 13_000
        const val MOST_JOURNAL = 3_100
        const val MOST_FACTS = 4_400
        const val SAVE = 48 * 1024
        const val EVENING = 6 * 1024
        val roads = listOf("SAID", "KEPT", "SAW_THE_LAMP", "TRUSTS", "WENT_HOME", "HELD_THE_KEY")
    }
}
