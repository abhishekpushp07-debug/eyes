package studio.sim

import org.junit.Test
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** `p53` as the app plays it: somebody reads along, and only the way of one message decides where he stands at night. */
internal class WatchWorldsTest {
    private val inputs =
        checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p53")).getOrNull())
    private val threads =
        inputs.title.cast.threads
            .map { it.id }

    @Test
    fun whoReadsTheKeyStandsOnTheJetty() {
        val worlds = mutableMapOf<Set<String>, Boolean>()
        for (first in ends(inputs.episodes.first(), Carry())) {
            val carry = checkNotNull(first.result).carry
            val seen = carry.flags.map { it.value }.toSet()
            val nights = ends(inputs.episodes.last(), carry).map { LAMP in it.flags }.toSet()
            worlds[seen] = nights.single()
        }
        val chosen = worlds.keys.map { it intersect ways }.toSet()
        assertEquals(setOf(setOf("TYPED"), setOf("TEXTED"), setOf("SAID")), chosen)
        for ((flags, burns) in worlds) {
            val typed = "TYPED" in flags && "CUT" !in flags
            assertEquals(typed || ("TEXTED" in flags && "GRANTED" in flags), burns, "$flags")
        }
    }

    /** Every world in which one episode can end, whatever the player answers. */
    private fun ends(
        pack: EpisodePack,
        carry: Carry,
    ): List<World> {
        val open = ArrayDeque(listOf(Vm.run(pack, World.start(inputs.title, pack, carry))))
        val ends = mutableMapOf<Any, World>()
        while (open.isNotEmpty()) {
            val step = open.removeLast()
            if (step.world.result != null) {
                ends[WorldHash.of(step.world)] = step.world
                continue
            }
            val moves = VmMoves.valid(pack, step, Rng(SEED), inputs.title.manifest.vocab)
            assertTrue(moves.isNotEmpty(), "Stuck: ${step.block}")
            // A tap beside every answer leads nowhere and could go on for ever.
            for (move in moves
                .filter {
                    it.key != null
                }.ifEmpty { moves }) {
                open.addLast(checkNotNull(Vm.apply(pack, step.world, move.input).getOrNull()))
            }
        }
        return ends.values.toList()
    }

    @Test
    fun everySignIsTrueAndCameBeforeTheQuestion() {
        val nights = List(SEASONS) { Season(it.toLong()).play() }
        assertEquals(setOf(true, false), nights.toSet())
    }

    /** Every place where a line can come: the chats, the apps and off the phone. */
    private val places =
        threads.map(OpContext::InThread) + OpContext.InScene +
            inputs.title.manifest.apps
                .map { OpContext.InApp(it.id) }

    /**
     * What a line of the two evenings says of a window: open, shut, or nothing about this moment. Every line about one has
     * to stand here, so whoever writes a new one decides what it says.
     */
    private val said =
        mapOf(
            "I read you with the big letters now. Much better than the phone." to (TABLET to true),
            "At his. With the lamp and the laptop and my good pan." to null,
            "Your account is open in 2 places \u00b7 this phone \u00b7 SM-T510, Norrby, last active 18.14" to
                (TABLET to true),
            "It is gone from the list before you have read the name again." to (TABLET to false),
            "The list closes. Two places." to (TABLET to true),
            "Halt \u00b7 read your texts and put what matters on the trip card" to (CARD to false),
            "Is your laptop still at his place?" to null,
            "Look where your account is open" to (LAPTOP to false), // The answer itself shuts it.
            "And a kitchen I know." to null, // She reads the list while she shuts it.
            "It's out. I threw it out." to (LAPTOP to false),
            "It has stopped in the middle. Nothing comes any more." to (LAPTOP to false),
            "Trip card \"Summer\" \u00b7 Found in your texts: spare key, third pot, jetty" to
                (CARD to true),
            "Read it twice. Big letters." to (TABLET to true),
            "The tablet wants a password now." to (TABLET to false),
            "And the laptop is on the table." to null,
            "My boots are standing out there. Greased. The laptop is stuck in the left one." to null,
            "The laptop is awake. Our chat is still open on it." to (LAPTOP to true),
            "The laptop is awake. Our chat stops on it in the middle of my break." to (LAPTOP to false),
            "He was there the whole time. When I told you about the shoe he was there." to (LAPTOP to true),
            "He was there until I threw him out. When I told you about the shoe he was there." to (LAPTOP to false),
            "It was open. I didn't open it." to null,
        )
    private val aboutAWindow =
        Regex(
            "laptop|kitchen|tablet|letters|password|places|gone from the list|[Oo]pen|your texts|white|stop|threw|whole time|every word",
        )

    /** Every road through both evenings, each line held against the window at the moment it comes. */
    @Test
    fun noLineSaysAWindowIsOpenAfterItWasShutNorTheOtherWayRound() {
        val lines = mutableSetOf<String>()
        val (first, second) = inputs.episodes
        val evenings = roads(first, Carry(), lines)
        assertEquals(ends(first, Carry()).map { checkNotNull(it.result).carry.flags }.toSet(), evenings.keys)
        for ((flags, carry) in evenings) {
            assertEquals(ends(second, carry).map { it.flags }.toSet(), roads(second, carry, lines).keys, "$flags")
        }
        assertEquals(emptySet(), lines - said.keys, "Do these lines say that a window is open?")
        assertEquals(emptySet(), said.keys - lines, "Said on no road")
    }

    private fun roads(
        pack: EpisodePack,
        carry: Carry,
        lines: MutableSet<String>,
    ): Map<Set<FlagId>, Carry> {
        val road = EveryRoad()
        return buildMap {
            do {
                var last = START
                val end =
                    inputs.evening(pack, carry, SEED, policy = road) { _, frame ->
                        for (line in frame.lines(last).filter(aboutAWindow::containsMatchIn)) {
                            lines += line
                            said[line]?.let { (window, open) ->
                                assertEquals(open, frame.open(window), "${carry.flags}: $line")
                            }
                        }
                        frame.pageHoldsWithItsLine()
                        last = frame.view.revealed
                    }
                put(end.flags, end)
            } while (road.turn())
        }
    }

    /** The words that came after item [last]. */
    private fun SessionState.lines(last: Int): List<String> =
        places.flatMap(view::items).filter { it.seq > last }.map {
            when (it) {
                is Item.Bubble -> (it.body as? Body.Text)?.text.orEmpty()
                is Item.Narration -> it.beats.joinToString(DOT)
                is Item.Pill -> it.event.fields.run { get("text") ?: values.joinToString(DOT) }
                else -> ""
            }
        }

    private fun SessionState.open(window: String): Boolean =
        when (window) {
            LAPTOP -> Watch.readersOf(this, CHAT).isNotEmpty()
            CARD -> Watch.readersOf(this, SMS).isNotEmpty()
            else -> Watch.devices(this).any { it.name == window && it.open }
        }

    /** On the page behind the line nothing is dimmed as long as the window is open, and something once it is shut. */
    private fun SessionState.pageHoldsWithItsLine() {
        val rows = view.items(OpContext.InThread(CHAT)).filter { it.seq > START }
        val pill = rows.filterIsInstance<Item.Pill>().find { Watch.seen(this, it.seq) != null } ?: return
        val seen = checkNotNull(Watch.seen(this, pill.seq))
        val before = rows.takeWhile { it.seq < pill.seq }
        assertEquals(open(LAPTOP), before.all { it.seq in seen }, "${pill.event.fields["text"]}")
    }

    /** One player's two evenings. He decides by the seed and sees only what the session shows. */
    private inner class Season(
        private val seed: Long,
    ) {
        private val noticed = mutableSetOf<ThreadId>()
        private var readers = emptyMap<Target, Set<ContactId>>()

        /** Whether the lamp burns. It burns when somebody could read the way that the player took, and never else. */
        fun play(): Boolean {
            val before = inputs.evening(inputs.episodes.first(), Carry(), seed) { _, frame -> look(frame) }
            val taken = readers.filterKeys { way -> flag(way) in before.flags }.values.single()
            val night = inputs.evening(inputs.episodes.last(), before, seed) { _, frame -> look(frame) }
            val burns = LAMP in night.flags
            assertEquals(taken.isNotEmpty(), burns, "Season $seed, ${before.flags}")
            return burns
        }

        private fun flag(way: Target): FlagId =
            inputs.episodes
                .first()
                .interactions
                .single { it.tool == "channel" }
                .options
                .single { way in it.targets }
                .flags
                .single()

        private fun look(frame: SessionState) {
            for (thread in threads) {
                if (Watch.sign(frame, thread) == null) continue
                noticed.add(thread)
                assertTrue(Watch.readersOf(frame, thread).isNotEmpty(), "Season $seed: a sign and nobody there")
            }
            val asked = Watch.channel(frame) ?: return
            readers =
                asked.ways.associateWith { way ->
                    (way as? Target.Thread)?.let { Watch.readersOf(frame, it.id) }.orEmpty()
                }
            if (readers.getValue(Target.Thread(CHAT)).isNotEmpty()) assertTrue(CHAT in noticed, "Season $seed: no sign")
        }
    }

    private companion object {
        const val START = 0
        const val DOT = " \u00b7 "
        const val LAPTOP = "laptop"
        const val TABLET = "SM-T510"
        const val CARD = "card"
        const val SEED = 53L
        const val SEASONS = 2_000
        val CHAT = ThreadId("chat")
        val SMS = ThreadId("sms")
        val LAMP = FlagId("LAMP")
        val ways = setOf("TYPED", "TEXTED", "SAID")
    }
}
