package studio.script.compiler

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item.Choice
import studio.script.compiler.ast.Option
import studio.script.compiler.lower.Outcomes
import studio.script.compiler.lower.lowerReply
import studio.script.compiler.resolve.Context
import studio.script.compiler.sem.Beats
import studio.script.compiler.bind.DeliverBinding
import studio.script.model.*
import studio.script.model.ir.*
import studio.engine.vm.*
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.DeliverBinding.Step
import studio.script.compiler.bind.ReadingBinding
import studio.script.compiler.bind.deliveryRoutes
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.resolve.Script
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree

class DeliveryRoutesTest {
    private val peer = ContactId("peer")
    private val inbox = ThreadId("inbox")
    private fun question(line: Int, word: String) = Choice("Select", listOf("Blue", "Green").mapIndexed { i, label ->
        val reply = """Peer: "  $word · $label  " · Local"""
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, label, reply, emptyList(), SourceRef("test", line + i + 1))
    }, SourceRef("test", line))

    private val first = question(10, "first")
    private val second = question(20, "second")
    private fun table(n: Int, label: String) = """
        [[choice]]
        at = "Select"
        nth = $n
        [[choice.option]]
        at = "$label"
        targets = ["nothing()"]
        deliver = [{ beat = 1, thread = "inbox" }]
    """.trimIndent()

    private val rows = table(2, "Bl") + "\n" + table(1, "Gr")

    private fun read(
        raw: String = rows,
        last: Choice = second,
        absent: Choice? = null,
    ): Outcome<Map<SourceRef, List<Step>>> {
        val path = Files.createTempFile("routes", ".toml")
        val file = try {
            Files.writeString(path, raw)
            BindingFile.read(path)
        } finally {
            Files.deleteIfExists(path)
        }
        val anchors = Anchors(SeasonTree(emptyMap(), null), SeasonEpisode(Script(listOf(first, last))))
        return file.flatMap { source ->
            ReadingBinding.readEpisode(source, anchors, emptyList(), emptySet()) { emptyList() }
        }.flatMap { choices ->
            deliveryRoutes(choices, ContactId("me"), mapOf("Peer" to peer)::get) { choice ->
                mapOf(inbox to if (choice === absent) emptySet() else setOf(peer))
            }
        }
    }

    @Test fun onlyTheMatchedSourceRoutesAcrossReorderedTables() {
        fun steps(text: String) = listOf(Step.Incoming(1, inbox, peer, text), Step.Here(2, "Local"))
        val expected = mapOf(
            first.options[1].ref to steps("  first · Green  "),
            second.options[0].ref to steps("  second · Blue  "),
        )
        assertEquals(expected, read().getOrNull())
    }

    @Test fun laterMemberFailureOrInvalidTypeRejectsTheBatch() {
        val issue = read(absent = first).problemsOrEmpty().single()
        assertTrue(issue.message.startsWith("BIND_DELIVER_NOT_MEMBER"))
        assertTrue(read(rows.replace("beat = 1", "beat = '1'")) is Outcome.Err)
    }

    @Test fun collidingSourcesCannotLeakARouteToAnUnlistedOption() {
        val collision = second.copy(options = listOf(second.options.first(), first.options.last()))
        assertEquals(ProblemCode.BIND_DUPLICATE_KEY, read(last = collision).problemsOrEmpty().single().code)
    }

    private val origin = ThreadId("origin")
    private val me = ContactId("me")
    private val local = ContactId("local")
    private val cast = Cast(
        listOf(Contact(me, "Me", ContactKind.ME), Contact(peer, "Peer", ContactKind.OTHER),
            Contact(local, "Local", ContactKind.OTHER)),
        listOf(Thread(origin, setOf(me, local), ThreadKind.DIRECT), Thread(inbox, setOf(peer), ThreadKind.GROUP)),
    )
    private val beats = Beats(TitleManifest(), cast)
    private val context = Context.InThread(origin)
    private fun say(id: ContactId, text: String) = Op.Say(id, Body.Text(text))
    private fun routed(text: String) = Op.Say(peer, Body.Text(text), meta = SayMeta(deliverTo = inbox))

    @Test fun matchedTablesLowerOnlyTheSelectedReplyAndRestoreItsOrigin() {
        val routes = read().getOrNull()!!
        fun lower(i: Int) = Outcomes().lowerReply(beats, first.options[i], context, me, "Tap", routes)
        assertEquals(
            listOf(say(me, "Tap"), routed("  first · Green  "),
                Op.Narrate(listOf("Local"))),
            lower(1),
        )
        assertEquals(
            listOf(say(me, "Tap"), Op.Narrate(listOf("Peer: \"  first · Blue  \"")), Op.Narrate(listOf("Local"))),
            lower(0),
        )
    }

    private fun lowerThird(text: String, target: ThreadId = inbox): List<Op> {
        val option = first.options.first().copy(outcome = text)
        val steps = DeliverBinding.lower(
            text, listOf(DeliverBinding.Request(3, target, option.ref)), me,
            { cast.resolve(it)?.id }, cast.threads.associate { it.id to it.members },
        ).getOrNull()!!
        return Outcomes().lowerReply(beats, option, context, me, null, mapOf(option.ref to steps))
    }

    @Test fun redirectedSpeechCannotStealLocalContinuationsOrTurnItsTailIntoAnEvent() {
        val raw = """Local: "one" · "two" · Peer: "  x · y  " typing · "three" · Local: "four" · "five" """
        assertEquals(
            listOf(say(local, "one"), say(local, "two"), routed("  x · y  "),
                Op.Narrate(listOf("typing")), Op.Narrate(listOf("\"three\"")), say(local, "four"), say(local, "five")),
            lowerThird(raw),
        )
    }

    @Test fun lastBeatRestoresBeforeDelay() {
        assertEquals(
            listOf(Op.Narrate(listOf("A")), Op.Narrate(listOf("B")), routed("x"),
                Op.Hold(2), Op.Narrate(listOf("pause"))),
            lowerThird("""A · B · Peer: "x" pause"""),
        )
    }

    @Test fun sameThreadKeepsBareSpeechAndAvoidsRedundantEnters() {
        val raw = """A · B · Local: "x" · "y" """
        assertEquals(Outcomes().lower(beats.split(raw, context), me, null), lowerThird(raw, origin))
    }

    private val home = OpContext.InThread(origin)
    private val away = OpContext.InThread(inbox)
    private val start = World(home, mapOf(inbox to ThreadState(setOf(peer)), origin to ThreadState(setOf(local, me))), me)

    @Test fun verifierAcceptsDeliveryAndStillRejectsNestedContextChanges() {
        fun verify(reply: List<Op>, extra: List<Op> = emptyList()): List<String> {
            val option = OptionDef("A", outcome = reply)
            val ask = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "?", null, listOf(option))
            val ops = listOf(Op.Enter(home)) + extra + listOf(Op.Ask(0), Op.Lock("End", true))
            return IrVerifier.verify(EpisodePack(ops, listOf(ask)), cast).map { it.message }
        }
        val reply = lowerThird("""A · B · Peer: "x" """)
        assertEquals(emptyList(), verify(reply))
        assertEquals(listOf("delivery-scope"), verify(reply, listOf(routed("x"))))
        val media = routed("x").copy(body = Body.Media("image"))
        assertEquals(listOf("delivery-body"), verify(listOf(media)))
        assertEquals(listOf("outcome-op"), verify(listOf(Op.Enter(away), say(peer, "x"), Op.Enter(home))))
    }

    @Test fun liveAndReplayAppendOnceWithoutMovingTheForeground() {
        val route = lowerThird("""A · B · Peer: "  x  " """).last() as Op.Say
        val live = Execution(start)
        val replay = Execution(start, publish = false)
        for (vm in listOf(live, replay)) {
            vm.bubble(route, consume = true)
            assertEquals(home, vm.world.context)
            vm.bubble(say(local, "next"), consume = true)
            assertEquals(2, vm.world.cursor.frame)
            assertEquals(listOf(away to studio.engine.vm.Item(say(peer, "  x  "), 0), home to studio.engine.vm.Item(say(local, "next"), 1)), vm.world.rows)
        }
        assertEquals(live.world, replay.world)
        assertTrue(replay.emits.isEmpty())
        assertEquals(listOf(away, home), live.emits.map { it.context })
    }

    @Test fun invalidDestinationCannotFallThroughToTheVisibleConversation() {
        fun rejected(world: World, op: Op.Say, consume: Boolean = true) {
            val vm = Execution(world)
            vm.bubble(op, consume)
            assertTrue(vm.failed)
            assertEquals(world, vm.world)
            assertTrue(vm.emits.isEmpty())
        }
        val message = routed("x")
        rejected(start.copy(threads = emptyMap()), message)
        rejected(start.copy(cursor = Cursor()), message)
        rejected(start.copy(threads = mapOf(inbox to ThreadState(setOf(local)))), message)
        rejected(start.copy(player = peer), message)
        rejected(start, message, consume = false)
    }

    @Test fun restoredOutcomeBypassesBatchThenGroupsOnlyLocalSuccessors() {
        val route = lowerThird("""A · B · Peer: "  x  " """).last() as Op.Say
        val tail = listOf(say(local, "a"), Op.Hold(2), say(local, "b"))
        val pack = EpisodePack(tail, emptyList())
        val live = Execution(start)
        live.bubble(route, true)
        live.bubble(tail.first() as Op.Say, true)
        live.bubble(tail.last() as Op.Say, true)

        val history = Execution(start, false).also { it.pack = pack }
        assertEquals(0, history.historyLines(3, null))
        history.bubble(route, true)
        val restored = Execution(history.world.copy(cursor = Cursor()), false).also { it.pack = pack }
        assertEquals(3, restored.historyLines(3, null))
        assertEquals(Cursor(3), restored.world.cursor)
        assertEquals(home, restored.world.context)
        assertEquals(live.world.threads, restored.world.threads)
        assertEquals(live.world.nextSeq, restored.world.nextSeq)
        assertTrue(history.emits.isEmpty() && restored.emits.isEmpty())
    }

    @Test fun invalidMainStreamRouteStopsGroupingEvenAfterAnAcceptedSend() {
        val sent = say(me, "send")
        val next = say(local, "next")
        val route = routed("foreign")
        val vm = Execution(start.copy(cursor = Cursor()), false)
        vm.pack = EpisodePack(listOf(sent, next, route, next), emptyList())
        assertEquals(2, vm.historyLines(4, sent))
        assertEquals(Cursor(2), vm.world.cursor)
        assertEquals(listOf(sent, next), vm.world.threads.getValue(origin).items.map { it.op })
        val before = vm.world
        assertEquals(0, vm.historyLines(2, null))
        assertEquals(0, vm.historyLines(2, route.copy(from = me)))
        vm.bubble(route, true)
        assertTrue(vm.failed)
        assertEquals(before, vm.world)
    }
}
