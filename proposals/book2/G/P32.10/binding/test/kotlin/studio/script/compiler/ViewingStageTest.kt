package studio.script.compiler

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.lower.Branches
import studio.script.model.ir.OpContext
import studio.kernel.ThreadId
import studio.kernel.FlagExpr
import studio.kernel.SourceRef
import studio.kernel.PinId
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.compiler.bind.*
import studio.script.compiler.bind.WhileViewingBinding as V
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.ViewKey
import studio.script.model.ir.ViewKind

internal class ViewingStageTest {
    private val path = Path.of("paper.toml")
    private val order = DeliveryOrder.build(0, listOf(listOf(1, 2), listOf(3), listOf(3), emptyList()))!!
    private val site = V.Site(false, false, false, false)
    private val pin = ViewKey(ViewKind.PIN, "a")
    private val at = mapOf("at" to JsonPrimitive("anchor"))
    private val stage = at + ("whileViewing" to JsonPrimitive("pin(a)"))

    private fun read(vararg rows: Map<String, JsonElement>, grants: Set<Int> = setOf(1, 2), flags: V.Site = site) =
        run {
            val root = JsonObject(mapOf("stage" to JsonArray(rows.map { JsonObject(it) })))
            TomlSource.input = TomlSource(root, rows.indices.associate { "stage[$it]" to 11 + 7 * it })
            readViewingStages(path, order, mapOf(3 to flags), mapOf(pin to grants)) {
                if (it == "anchor" || it == "alias") 3 else null
            }
        }

    @Test fun ordinaryStagesAndDefaultsStaySeparate() {
        val bound = read(at, stage).getOrNull()!!
        assertEquals(listOf("pc=3 whileViewing=pin(a) fallback=20s"), bound.coverage())
        assertEquals(2, bound.cues.getValue(3).settle)
        assertTrue(BindingFile.read(path).problemsOrEmpty().isNotEmpty())
        assertTrue(BindingFile.readWithLists(path).problemsOrEmpty().isNotEmpty())
    }

    @Test fun explicitWholeSecondsAndNoCoercion() {
        val row = stage + ("settle" to JsonPrimitive("5", false)) + ("fallback" to JsonPrimitive("8", false))
        val cue = read(row).getOrNull()!!.cues.getValue(3)
        assertEquals(5, cue.settle)
        assertEquals(8, cue.fallback)
        for (bad in listOf(JsonPrimitive("2"), JsonPrimitive("2.0", false), JsonArray(emptyList()))) {
            assertEquals("BIND_VIEWING_SETTLE_RANGE",
                read(stage + ("settle" to bad)).problemsOrEmpty().single().message)
        }
    }

    @Test fun positionedFallbackAndReachability() {
        val bad = stage + ("fallback" to JsonPrimitive("120", false))
        val problem = read(at, bad).problemsOrEmpty().single()
        assertEquals(SourceRef("paper.toml", 18), problem.ref)
        assertEquals("BIND_VIEWING_FALLBACK_RANGE", problem.message)
        for (grants in listOf(setOf(1), setOf(3))) {
            val p = read(at, stage, grants = grants).problemsOrEmpty().single()
            assertEquals(18, p.ref?.line)
            assertEquals("BIND_VIEWING_UNREACHABLE", p.message)
        }
    }

    @Test fun aliasReportsSecondBlock() {
        val p = read(stage, stage + ("at" to JsonPrimitive("alias"))).problemsOrEmpty().single()
        assertEquals("BIND_VIEWING_DUPLICATE", p.message)
        assertEquals(18, p.ref?.line)
    }

    @Test fun timingNeedsTargetAndKnownAnchor() {
        assertEquals("BIND_VIEWING_TARGET",
            read(at + ("settle" to JsonPrimitive("2", false))).problemsOrEmpty().single().message)
        assertEquals("BIND_VIEWING_SITE",
            read(stage + ("at" to JsonPrimitive("other"))).problemsOrEmpty().single().message)
        assertTrue(read(stage + ("typo" to JsonPrimitive("other"))).problemsOrEmpty().isNotEmpty())
    }

    @Test fun unsafeSiteHasNoPartialCoverage() {
        assertEquals("BIND_VIEWING_TIMED",
            read(stage, flags = site.copy(realTime = true)).problemsOrEmpty().single().message)
        assertEquals("BIND_VIEWING_OUTCOME",
            read(stage, flags = site.copy(outcome = true)).problemsOrEmpty().single().message)
    }

    private fun program(
        second: Op = Op.Grant(PinId("a")),
        committed: Set<Int> = setOf(2, 4),
        deliveries: Set<Int> = setOf(0, 5),
        jump: Int = 5,
        bypass: Int = 4,
        opening: Op = Op.Sys(SysEvent("card")),
        others: Map<ViewKey, Set<Int>> = emptyMap(),
    ) = run {
        val root = JsonObject(mapOf("stage" to JsonArray(listOf(JsonObject(stage)))))
        TomlSource.input = TomlSource(root, mapOf("stage[0]" to 17))
        val event = Op.Sys(SysEvent("card"))
        val guard = Op.JumpUnless(FlagExpr.parse("OK").getOrNull()!!, bypass)
        val ops = listOf(opening, guard, Op.Grant(PinId("a")), Op.Jump(jump), second, event)
        readProgramViewingStages(path, ops, mapOf(5 to site), deliveries, committed, others) { 5 }
    }

    @Test fun grantIdentitiesComeFromBothLoweredBranches() {
        assertEquals(pin, program().getOrNull()!!.cues.getValue(5).target)
        val error = program(Op.Grant(PinId("b"))).problemsOrEmpty().single()
        assertEquals("BIND_VIEWING_UNREACHABLE", error.message)
        assertEquals(17, error.ref?.line)
    }

    @Test fun anUncommittedFirstBranchCannotBorrowTheSecondBranchGrant() {
        val error = program(committed = setOf(4)).problemsOrEmpty().single()
        assertEquals("BIND_VIEWING_UNREACHABLE", error.message)
        assertEquals(17, error.ref?.line)
        assertEquals(pin, program(committed = setOf(4, 2)).getOrNull()!!.cues.getValue(5).target)
    }

    @Test fun rejectUnverifiedGrants() {
        val results = listOf(program(Op.Hold(1)), program(Op.Grant(PinId("!"))), program(others = mapOf(pin to setOf(0))))
        for (result in results) assertEquals("BIND_VIEWING_PROGRAM", result.problemsOrEmpty().single().message)
    }

    @Test fun aGrantIsNotAnEarlierDeliveredItem() {
        assertEquals("BIND_VIEWING_FIRST", program(deliveries = setOf(5)).problemsOrEmpty().single().message)
        assertEquals("BIND_VIEWING_SITE", program(deliveries = setOf(0)).problemsOrEmpty().single().message)
    }

    @Test fun branchThatJumpsPastBothGrantsCannotBorrowAProof() {
        val problem = program(bypass = 5).problemsOrEmpty().single()
        assertEquals("BIND_VIEWING_UNREACHABLE", problem.message)
        assertEquals(17, problem.ref?.line)
    }

    @Test fun rejectNonForwardAndOffProgramEdges() {
        for (bad in listOf(program(jump = 3), program(bypass = 6), program(jump = -1))) {
            assertEquals("BIND_VIEWING_PROGRAM", bad.problemsOrEmpty().single().message)
        }
    }

    @Test fun onlyAContinuingBranchMustGrantTheTarget() {
        val ending = Op.Lock("stop", endsEpisode = true)
        assertEquals(pin, program(ending, committed = setOf(2)).getOrNull()!!.cues.getValue(5).target)
        val continuing = program(ending.copy(endsEpisode = false), committed = setOf(2))
        assertEquals("BIND_VIEWING_UNREACHABLE", continuing.problemsOrEmpty().single().message)
    }

    @Test fun stageBeyondAnUnconditionalEndIsNotADeliverySite() {
        val result = program(Op.Lock("stop", endsEpisode = true), committed = setOf(2), jump = 4)
        val problem = result.problemsOrEmpty().single()
        assertEquals("BIND_VIEWING_SITE", problem.message)
        assertEquals(17, problem.ref?.line)
    }

    @Test fun deliveredChatNarrationCanPrecedeAStagedArrivalButContextCannot() {
        val narration = Op.Narrate(listOf("a", "b"), forwardedCount = 2)
        assertEquals(pin, program(opening = narration).getOrNull()?.cues?.get(5)?.target)
        val first = program(opening = narration, deliveries = setOf(5))
        assertEquals("BIND_VIEWING_FIRST", first.problemsOrEmpty().single().message)
        val hold = program(opening = Op.Hold(1))
        assertEquals("BIND_VIEWING_PROGRAM", hold.problemsOrEmpty().single().message)
    }

    @Test fun narrationJoinRequiresBothPriorDeliveryAndPinOnEveryIncomingRoute() {
        val root = JsonObject(mapOf("stage" to JsonArray(listOf(JsonObject(stage)))))
        TomlSource.input = TomlSource(root, mapOf("stage[0]" to 17))
        val grant = Op.Grant(PinId("a"))
        val narration = Op.Narrate(listOf("a", "b"), forwardedCount = 2)
        val ops = listOf(
            Op.JumpUnless(FlagExpr.parse("OK").getOrNull()!!, 4),
            narration, grant, Op.Jump(6),
            grant, Op.Sys(SysEvent("card")),
            narration,
        )
        fun join(delivered: Set<Int> = setOf(1, 5, 6), grants: Set<Int> = setOf(2, 4)) =
            readProgramViewingStages(path, ops, mapOf(6 to site), delivered, grants, emptyMap()) { 6 }

        val first = join(delivered = setOf(5, 6)).problemsOrEmpty().single()
        assertEquals("BIND_VIEWING_FIRST", first.message)
        assertEquals(SourceRef("paper.toml", 17), first.ref)
        val missing = join(grants = setOf(2)).problemsOrEmpty().single()
        assertEquals("BIND_VIEWING_UNREACHABLE", missing.message)
        assertEquals(first.ref, missing.ref)
        assertEquals(listOf("pc=6 whileViewing=pin(a) fallback=20s"), join().getOrNull()!!.coverage())
    }

    @Test fun loweredAnchorSkipsContextAndKeepsOptionalDeliveriesOutOfTheFirstItemProof() {
        val root = JsonObject(mapOf("stage" to JsonArray(listOf(JsonObject(stage)))))
        TomlSource.input = TomlSource(root, mapOf("stage[0]" to 17))
        val at = SourceRef("input", 5, 2)
        val refs = (1..4).map { SourceRef("input", it) } + listOf(at, at)
        val notice = Op.Sys(SysEvent("card"))
        val branch = Branches()
        branch.open(1)
        branch.close(3)
        val ops = branch.resolve(listOf(
            notice, Op.JumpUnless(FlagExpr.parse("OK").getOrNull()!!, 1), notice,
            Op.Grant(PinId("a")), Op.Enter(OpContext.InThread(ThreadId("t"))), notice,
        ))
        fun read(mapping: List<SourceRef>, delivered: Set<Int> = setOf(0, 2, 5), program: List<Op> = ops) =
            readSourceViewingStages(path, program, mapping, mapOf(5 to site), delivered, setOf(3), emptyMap()) { at }

        assertEquals(pin, read(refs).getOrNull()?.cues?.get(5)?.target)
        val first = read(refs, setOf(2, 5)).problemsOrEmpty().single()
        assertEquals("BIND_VIEWING_FIRST", first.message)
        assertEquals(SourceRef("paper.toml", 17), first.ref)
        assertEquals("BIND_VIEWING_SITE", read(refs, setOf(0, 2)).problemsOrEmpty().single().message)
        assertEquals("BIND_VIEWING_PROGRAM", read(refs.dropLast(1)).problemsOrEmpty().single().message)
        val ambiguous = read(refs, program = ops.toMutableList().apply { this[4] = notice })
        assertEquals("BIND_VIEWING_SITE", ambiguous.problemsOrEmpty().single().message)
    }
}
