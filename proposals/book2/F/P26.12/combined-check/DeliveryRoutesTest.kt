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
import studio.engine.director.*
import studio.engine.world.*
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

    private fun episode(reply: List<Op>, tail: List<Op> = emptyList()): EpisodePack {
        val option = OptionDef("A", outcome = reply)
        val ask = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "?", null, listOf(option))
        return EpisodePack(listOf(Op.Ask(0)) + tail, listOf(ask))
    }

    @Test fun liveAndReplayAppendOnceWithoutMovingTheForeground() {
        val route = lowerThird("""A · B · Peer: "  x  " """).last() as Op.Say
        val live = Execution(start)
        val replay = Execution(start, publish = false)
        for (vm in listOf(live, replay)) {
            vm.pack = episode(listOf(route, say(local, "next")))
            vm.bubble(route, consume = true)
            assertEquals(OutcomeFrame(0, 0, 1), vm.world.cursor.frame)
            assertEquals(home, vm.world.context)
            vm.bubble(say(local, "next"), consume = true)
            assertEquals(Cursor(1), vm.world.cursor)
            assertEquals(listOf(away to studio.engine.vm.Item.Bubble(say(peer, "  x  "), 1), home to studio.engine.vm.Item.Bubble(say(local, "next"), 2)), vm.world.rows)
        }
        assertEquals(live.world, replay.world)
        assertTrue(replay.emits.isEmpty())
        assertEquals(listOf(away, home), live.emits.map { it.context })
    }

    @Test fun invalidDestinationCannotFallThroughToTheVisibleConversation() {
        fun rejected(world: World, op: Op.Say, consume: Boolean = true) {
            val vm = Execution(world).also { it.pack = episode(listOf(op)) }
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
        val pack = episode(listOf(route), tail)
        val live = Execution(start).also { it.pack = pack }
        live.bubble(route, true)
        live.bubble(tail.first() as Op.Say, true)
        live.world = live.world.copy(cursor = live.world.cursor.advance(pack)) // Hold
        live.bubble(tail.last() as Op.Say, true)

        for (pc in listOf(0, 1)) {
            val cursor = Cursor(pc).outcome(pack, 0, 0)
            val history = Execution(start.copy(cursor = cursor), false).also { it.pack = pack }
            assertEquals(0, history.historyLines(3, null))
            history.bubble(cursor.current(pack) as Op.Say, true)
            assertEquals(Cursor(1), history.world.cursor)
            val restored = Execution(history.world.copy(), false).also { it.pack = pack }
            assertEquals(3, restored.historyLines(3, null))
            assertEquals(Cursor(4), restored.world.cursor)
            assertEquals(home, restored.world.context)
            assertEquals(live.world.threads, restored.world.threads)
            assertEquals(live.world.nextSeq, restored.world.nextSeq)
            assertTrue(history.emits.isEmpty() && restored.emits.isEmpty())
        }
    }

    @Test fun replacedOrMissingOutcomeCannotPublishTheOldDelivery() {
        val route = routed("old")
        val before = start.copy(cursor = Cursor().outcome(episode(listOf(route)), 0, 0))
        for (replacement in listOf(episode(emptyList()), episode(listOf(routed("new"))), episode(listOf(route)))) {
            val state = if (before.cursor.current(replacement) == route) {
                before.copy(threads = before.threads - inbox)
            } else before
            val vm = Execution(state).also { it.pack = replacement }
            vm.bubble(route, true)
            assertTrue(vm.failed)
            assertEquals(state, vm.world)
            assertTrue(vm.emits.isEmpty())
        }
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

    @Test fun offscreenDeliveryUsesGroupNoticeAndDoesNotStealFocus() {
        val route = routed("incoming")
        val vm = Execution(start).also { it.pack = episode(listOf(route, say(local, "after"))) }
        vm.bubble(route, true)
        vm.bubble(say(local, "after"), true)
        for (mode in AttentionMode.entries) {
            val title = TitlePack(cast, mode)
            val player = Playback(title, State(home, revealed = 0))
            val first = vm.emits.first()
            player.receive(first)
            player.receive(first)
            assertEquals(listOf(Notice(away, peer, NoticeKind.GROUP, 1)), player.current.notices)
            assertEquals(home, player.current.focus)
            assertEquals(mode == AttentionMode.FOLLOW, player.current.mode == DirectorMode.WAITING_FOCUS)
            val restored = Playback(title, State(home, revealed = 1))
            vm.emits.forEach { restored.receive(it) }
            assertTrue(restored.current.notices.isEmpty())
            assertEquals(home, restored.watching?.context)
            val completed = Playback(title, State(home, revealed = 0))
            completed.receive(first, complete = true)
            assertTrue(completed.current.notices.isEmpty())
            val visible = Playback(title, State(away, revealed = 0))
            visible.receive(first)
            assertTrue(visible.current.notices.isEmpty())
        }
    }
}
