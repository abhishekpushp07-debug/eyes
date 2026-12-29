package studio.engine.query

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Resolution
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchWay
import studio.testkit.Bench
import studio.testkit.Props
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Random journals against the plain rule of the table, asked item by item without any window. */
@Suppress("MagicNumber")
internal class WatchPropertyTest {
    private class Dice(
        private var rng: Rng,
    ) {
        fun below(bound: Int): Int = rng.nextInt(bound).also { rng = it.second }.first

        fun <T> of(vararg options: T): T = options[below(options.size)]

        fun chance(percent: Int): Boolean = below(100) < percent
    }

    private fun Dice.op(asks: MutableList<Boolean>): Op =
        when (below(9)) {
            0 -> inThread(of(ONA_CHAT, ONA_CHAT, TOVE_CHAT, CLUB))
            1, 2, 3 -> say(PLAYER)
            4 -> say(of(ONA, TOVE))
            5 -> pill(of("presence.online", "presence.seen"), "who" to of("Ona", "Tove"))
            8 -> pill("watch.seen", "rule" to of("r0", "r1"), "thread" to of(ONA_CHAT, CLUB).value)
            6 -> Op.Narrate(listOf("A door."))
            else -> Op.Ask(asks.size).also { asks.add(chance(30)) }
        }

    private fun Dice.rule(
        id: Int,
        size: Int,
    ): WatchRule {
        val from = if (chance(40)) BEFORE_EPISODE else below(size)
        return rule(
            "r$id",
            of(RASK, STRANGER),
            of(ONA, ONA, TOVE, PLAYER),
            of(listOf(ONA_CHAT), listOf(ONA_CHAT, TOVE_CHAT, CLUB)),
            of(WatchWay.LINKED, WatchWay.LINKED, WatchWay.LINKED, WatchWay.GRANTED, WatchWay.IN_HAND),
            from = from,
            until = if (chance(50)) null else maxOf(from, 0) + below(size),
            given = of(null, "F0", "-F0", "F1-F0", "-F1"),
        )
    }

    private fun Dice.story(): WatchStory {
        val size = 6 + below(18)
        val asks = mutableListOf<Boolean>()
        val ops = listOf(inThread(ONA_CHAT)) + List(size) { op(asks) }
        val questions =
            asks.mapIndexed { index, optional ->
                val lines = if (chance(50)) listOf(say(PLAYER), say(ONA)) else emptyList()
                question(
                    "F${index % 2}" to lines,
                    "KEEP$index" to lines,
                    resolve = if (optional) Resolution.OPTIONAL else Resolution.COMMIT,
                )
            }
        val rules = List(1 + below(3)) { rule(it, size) }
        val words = rules.associate { "watch.${it.id}" to JsonObject(mapOf("name" to JsonPrimitive("Lamp desk"))) }
        return WatchStory(rules, ops, questions, direction = words).also { run(it) }
    }

    private fun Dice.run(story: WatchStory) {
        while (true) {
            val late =
                story.world.pending.optional
                    .firstOrNull()
            val next =
                when (val block = story.block) {
                    is Block.NeedsChoice -> Input.Choose(block.interaction, below(2))
                    Block.NeedsSend -> if (late != null && chance(50)) Input.Choose(late, below(2)) else Input.Send
                    else -> return
                }
            story.play(next)
        }
    }

    /** What each item knew of the world: the op the machine had reached and the flags set before it. */
    private class Facts(
        story: WatchStory,
    ) {
        val reached = mutableListOf(BEFORE_EPISODE)
        val before = mutableListOf(emptySet<FlagId>())
        val after = mutableListOf(emptySet<FlagId>())
        val rows = mutableListOf<Pair<ThreadId?, Item>>()

        init {
            var pc = BEFORE_EPISODE
            for (step in story.steps) {
                for (emit in step.emits) {
                    if (emit is Emit.FlagSet) after[after.lastIndex] = after.last() + emit.flag
                    if (emit !is Emit.ItemAdded) continue
                    before.add(after.last())
                    after.add(after.last())
                    reached.add(emit.pc ?: pc)
                    rows.add((emit.context as? OpContext.InThread)?.id to emit.item)
                }
                pc = step.visited.lastOrNull() ?: pc
            }
        }

        fun open(
            rule: WatchRule,
            thread: ThreadId,
            at: Int,
        ): Boolean = rule.openAt(thread, reached[at], after[at])

        fun reads(
            rule: WatchRule,
            thread: ThreadId,
            seq: Int,
        ): Boolean = rule.openAt(thread, reached[seq], before[seq])

        fun signs(
            rules: List<WatchRule>,
            thread: ThreadId,
            peer: ContactId,
            at: Int,
        ): Boolean {
            val line = rows.take(at).filter { it.first == thread }.map { it.second }
            val last = line.lastOrNull { it is Item.Bubble } as? Item.Bubble ?: return false
            return last.from == PLAYER &&
                rules.any {
                    it.way == WatchWay.LINKED && it.through == peer && open(it, thread, at) &&
                        reads(it, thread, last.seq)
                }
        }
    }

    @Test
    fun aSignMeansAnOpenWindowAndAnOpenWindowMeansASignInEveryJournal() {
        var shown = 0
        var withheld = 0
        Props.forAll(seed = 53L, runs = 500) { rng ->
            val story = Dice(rng).story()
            val facts = Facts(story)
            for (at in 0..story.world.seq) {
                val now = story.at(at)
                for ((thread, peer) in listOf(ONA_CHAT to ONA, TOVE_CHAT to TOVE)) {
                    val expected = facts.signs(now.rules, thread, peer, at)
                    assertEquals(expected, now.sign(thread) != null, "item $at in ${thread.value}")
                    if (expected) shown++ else withheld++
                }
                assertEquals(null, now.sign(CLUB))
                val readers = now.rules.filter { facts.open(it, CLUB, at) }.map { it.reader }
                assertEquals(readers.toSet(), now.readersOf(CLUB))
            }
        }
        System.out.printf("journals=500 frames_with_sign=%d without=%d%n", shown, withheld)
        assertTrue(shown > 500 && withheld > 500)
    }

    /** Everything a screen can get, printed at every item of every journal. The page of devices has only the writer's words. */
    @Test
    fun nothingThatReachesAScreenNamesAWatcherARuleOrAFlag() {
        val secret =
            Regex(
                listOf(RASK, STRANGER).joinToString("|", "(?i)") { it.value } +
                    "|\\bF[01]\\b|KEEP|\\br[0-9]\\b|given|LINKED|GRANTED|IN_HAND",
            )
        var printed = 0
        Props.forAll(seed = 57L, runs = 300) { rng ->
            val story = Dice(rng).story()
            for (at in 0..story.world.seq) {
                val now = story.at(at)
                val seen = (0..at).mapNotNull(now::seen)
                val signs =
                    listOf(
                        ONA_CHAT,
                        TOVE_CHAT,
                        CLUB,
                    ).map { listOf(now.sign(it), now.openedElsewhere(it), now.receipt(it, at)) }
                val screen = "$signs ${now.devices()} $seen ${seen.map { it.thread to it.total }}"
                assertNull(secret.find(screen)?.value, screen)
                printed += now.devices().size + seen.size
            }
        }
        assertTrue(printed > 500, "$printed rows were there to give something away")
    }

    @Test
    fun aLongStoryCostsNoMoreThanAShortOne() {
        cost(200)
        val times = listOf(200, 20_000).associateWith { size -> cost(size) }
        System.out.printf(
            Locale.ROOT,
            "watch_us per frame 200=%.1f 20000=%.1f%n",
            times.values.first(),
            times.values.last(),
        )
        assertTrue(times.values.last() < 100.0, "one frame took ${times.values.last()} microseconds")
    }

    private fun cost(size: Int): Double {
        val ops = List(size) { say(if (it % 100 == 99) PLAYER else ONA) }
        val rules =
            listOf(rule(given = "-CUT"), rule("mine", through = PLAYER), rule("late", from = size / 2, past = true))
        val story = WatchStory(rules, listOf(inThread(ONA_CHAT)) + ops)
        while (story.block == Block.NeedsSend) story.play(Input.Send)
        val frame =
            story.frame().copy(
                readThrough = persistentMapOf(ONA_CHAT to size - 50),
            )
        val ms =
            Bench.medianMs {
                repeat(1_000) {
                    val now = story.of(frame)
                    now.readersOf(ONA_CHAT)
                    now.sign(ONA_CHAT)
                    now.openedElsewhere(ONA_CHAT)
                    now.receipt(ONA_CHAT, size - 1)
                }
            }
        return ms
    }
}
