package studio.script.cli

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.cli.WatchDraft.*
import studio.script.compiler.WatchSeason

class WatchTest {
    @get:Rule val temp = TemporaryFolder()
    private var grant: Grant? = Grant(71)
    private var readGrant: () -> Grant? = { grant }
    private val watch = WatchDraft({ readGrant() }, 100)
    private val output = mutableListOf<String>()
    private val starts = mutableListOf<Long>()
    private val waits = mutableListOf<Long?>()
    private var now = 0L
    private var source = ""

    private fun built() = Built(linkedMapOf("a" to source.toByteArray(), "b" to byteArrayOf(7)), listOf("a"))

    private fun run(vararg saves: Pair<Long, String>, compile: () -> Result = ::built) {
        val queue = ArrayDeque(saves.toList())
        watch.run({ timeout ->
            waits += timeout
            val save = queue.firstOrNull()
            when {
                timeout != null && (save == null || now + timeout < save.first) -> {
                    now += timeout
                    Event.QUIET
                }
                save == null -> Event.CLOSED
                else -> {
                    now = queue.removeFirst().first
                    source = save.second
                    Event.SAVE
                }
            }
        }, {
            starts += now
            now += 7
            compile()
        }, output::add, { now * 1_000_000 })
    }

    @Test fun movedBindingUsesTheCapturedRevisionAndWriterPath() {
        run(1L to "ok")
        val first = watch.lastGood
        run(200L to "\r\n\t at = 9\r\n") {
            val captured = CapturedSource("table", "new/table", source)
            source = "later edit"
            Failed(listOf(checkNotNull(captured.diagnostic("table", 2, null, "Unknown option", "Fix the label."))))
        }
        assertEquals("new/table:2:3: Unknown option\n\t at = 9\n\t ^\nFix the label.", output.last())
        assertSame(first, watch.lastGood)
        assertNull(watch.prepare())
        run(400L to "fixed")
        assertEquals(2L, watch.lastGood!!.number)
    }

    @Test fun childTargetKeepsItsEditorColumnWithoutPaddingCombiningMarks() {
        val row = "\t'pin(e\u0301\uDB40\uDD00)', 'file(x)'"
        val captured = CapturedSource("a", "dir/a", "[[choice.option]]\r\ntargets = [\r\n$row\r\n]")
        fun at(column: Int?) = captured.diagnostic("a", 3, column, "Unknown target", "Check the facts.")
        assertEquals(2, at(null)?.column)
        val problem = checkNotNull(at(row.indexOf("file") + 1))
        assertEquals("dir/a:3:16: Unknown target\n$row\n\t           ^\nCheck the facts.", problem.render())
    }

    @Test fun caretCannotSplitASurrogatePair() {
        val captured = CapturedSource("b", "dir/b", "x\uD83D\uDE00y")
        fun at(column: Int) = captured.diagnostic("b", 1, column, "Bad target", "Check it.")
        assertEquals(2, at(2)?.column)
        assertNull(at(3))
        assertEquals(4, at(4)?.column)
    }

    @Test fun mismatchedLocationsNeverBorrowAnotherExcerpt() {
        val captured = CapturedSource("x", "dir/x", "abc\n")
        fun at(file: String, line: Int, column: Int?) =
            captured.diagnostic(file, line, column, "Bad value", "Change it.")
        assertNull(at("dir/x", 1, 1))
        assertNull(at("x", 0, 1))
        assertNull(at("x", 3, null))
        assertNull(at("x", 1, 0))
        assertNull(at("x", 1, 5))
        assertEquals(4, at("x", 1, 4)?.column)
        assertEquals(1, at("x", 2, null)?.column)
    }

    @Test fun lossAndReturnBeforeFirstPrepareRetireTheUnpublishedSelection() {
        run(1L to "ready")
        val first = watch.lastGood
        watch.grantChanged(null)
        watch.grantChanged(grant)
        assertNull(watch.prepare())
        run(200L to "ready")
        assertSame(first, watch.lastGood)
        assertEquals(1, starts.size)
        grant = Grant(72)
        watch.grantChanged(grant)
        assertNull(watch.prepare())
        run(400L to "ready")
        watch.grantChanged(grant)
        val next = checkNotNull(watch.prepare())
        assertEquals(2L, next.generation)
        assertEquals(72L, next.epoch)
    }

    @Test fun editWhileWithdrawnCannotSelectAReplacementBeforeAFreshSave() {
        val season = WatchSeason(temp)
        val members = season.members.apply { writeText("ally") }
        val stamp = members.lastModified()
        fun compile(): Built {
            val item = season.build()
            return Built(mapOf("2" to item.pack), item.rebuilt, item.current)
        }
        run(1L to "initial", compile = ::compile)
        val first = checkNotNull(watch.lastGood)
        val prior = checkNotNull(watch.prepare())
        grant = null
        watch.grantChanged(null)
        members.writeText("peer")
        assertTrue(members.setLastModified(stamp))
        watch.saved()
        val returned = Grant(72, prior)
        grant = returned
        // Recovery can read the return before the corresponding notification arrives.
        assertTrue(watch.voidUndispatched(returned))
        watch.grantChanged(returned)
        run(compile = ::compile)
        assertEquals(listOf("ally"), season.lowered)
        assertSame(first, watch.lastGood)
        assertNull(watch.prepare())
        assertEquals(listOf("Rebuilt 2 in 7 ms"), output)

        run(300L to "fresh", compile = ::compile)
        val second = checkNotNull(watch.lastGood)
        assertEquals(listOf(101L, 400L), starts)
        assertEquals(2L, second.number)
        assertEquals(listOf("ally", "peer"), season.lowered)
        assertTrue(watch.isCurrent(checkNotNull(watch.prepare())))
        val cleanFolder = TemporaryFolder(temp.root)
        cleanFolder.create()
        val clean = WatchSeason(cleanFolder)
        clean.members.writeBytes(members.readBytes())
        assertArrayEquals(clean.build().pack, second.pack("2"))
        assertEquals(clean.checked.single(), season.checked.last())
    }

    @Test fun changedPlanCannotPrepareOrReviveAnUndispatchedOccurrence() {
        val season = WatchSeason(temp, "unchanged pack")
        val members = season.members.apply { writeText("ally") }
        val stamp = members.lastModified()
        fun edit(name: String) {
            members.writeText(name)
            assertTrue(members.setLastModified(stamp))
        }
        fun compile(): Built {
            val item = season.build()
            return Built(mapOf("2" to item.pack), item.rebuilt, item.current)
        }
        run(1L to "first", compile = ::compile)
        val first = checkNotNull(watch.lastGood)
        edit("ALLY")
        assertNull(watch.prepare())
        edit("ally")
        assertNull(watch.prepare())
        assertSame(first, watch.lastGood)
        run(200L to "save", compile = ::compile)
        val attempt = checkNotNull(watch.prepare())
        assertTrue(watch.isCurrent(attempt))
        edit("ALLY")
        assertFalse(watch.isCurrent(attempt))
        edit("ally")
        assertFalse(watch.isCurrent(attempt))
        assertSame(attempt, watch.pending)
        grant = Grant(72, attempt)
        assertTrue(watch.voidUndispatched(checkNotNull(grant)))
        assertNull(watch.prepare())
        edit("ALLY")
        run(400L to "fresh", compile = ::compile)
        assertEquals(listOf("ally", "ALLY"), season.lowered)
        assertEquals(listOf(setOf("ally"), setOf("ally"), setOf("ALLY")), season.checked)
        assertEquals(3L, watch.lastGood?.number)
        assertArrayEquals(first.pack("2"), watch.lastGood!!.pack("2"))
        assertTrue(watch.isCurrent(checkNotNull(watch.prepare())))
    }

    @Test fun stalePlanAtCompletionKeepsTheLastGoodGenerationAndPrintsNothing() {
        run(1L to "first")
        val first = watch.lastGood
        val season = WatchSeason(temp)
        season.members.writeText("ally")
        run(200L to "changed") {
            val item = season.build()
            season.members.writeText("ALLY")
            Built(mapOf("2" to item.pack), item.rebuilt, item.current)
        }
        assertSame(first, watch.lastGood)
        assertNull(watch.prepare())
        assertEquals(listOf("Rebuilt a in 7 ms"), output)
    }

    @Test fun saveOrWithdrawalDuringAPlanReadCannotAuthorizeHandover() {
        var interrupt: () -> Unit = {}
        fun compile() = built().copy(matchesPlan = {
            interrupt()
            true
        })
        run(1L to "first", compile = ::compile)
        interrupt = { watch.saved() }
        assertNull(watch.prepare())
        interrupt = {}
        run(compile = ::compile)
        assertEquals(listOf(101L, 208L), starts)
        val attempt = checkNotNull(watch.prepare())
        interrupt = {
            grant = null
            watch.grantChanged(null)
        }
        assertFalse(watch.isCurrent(attempt))
        assertSame(attempt, watch.pending)
    }

    @Test fun interruptedPrepareCannotReplaceAnOccurrenceCreatedInsideThePlanRead() {
        var inner: Prepare? = null
        var interrupt = false
        run(1L to "ready") {
            built().copy(matchesPlan = {
                if (interrupt) {
                    interrupt = false
                    inner = watch.prepare()
                }
                true
            })
        }
        interrupt = true
        assertNull(watch.prepare())
        assertSame(checkNotNull(inner), watch.pending)
        assertTrue(watch.isCurrent(checkNotNull(inner)))
    }

    @Test fun idleBlocksOnceWithoutOutputOrCompile() {
        run()
        assertEquals(listOf<Long?>(null), waits)
        assertTrue(starts.isEmpty() && output.isEmpty())
        assertNull(watch.lastGood)
    }

    @Test fun threeSavesExtendOneQuietWindow() {
        run(10L to "a", 90L to "b", 170L to "c")
        assertEquals(listOf(null, 100L, 100L, 100L, null), waits)
        assertEquals(listOf(270L), starts)
        assertEquals(listOf("Rebuilt a in 7 ms"), output)
        val good = checkNotNull(watch.lastGood)
        assertEquals(1L, good.number)
        assertEquals(listOf("a", "b"), good.ids)
        assertEquals("c", good.pack("a").decodeToString())
    }

    private fun saveDuringDeferredReadAndAgainAtExpiry(
        finalMember: String, conflict: Boolean = false, staleRead: (() -> Grant?)? = null,
    ) {
        run(1L to "first")
        val good = checkNotNull(watch.lastGood)
        val pending = checkNotNull(watch.prepare())
        val season = WatchSeason(temp, "# note\r\n  'ally'")
        val members = season.members
        val stamp = members.lastModified()
        fun save(name: String) {
            members.writeText(name)
            assertTrue(members.setLastModified(stamp))
            watch.saved()
        }
        var retried = false
        save("gone")
        watch.run({ timeout ->
            if (timeout == null) {
                if (!conflict || retried) return@run Event.CLOSED
                // The matching epoch named a different prepare. The queued repair must be discarded.
                assertEquals(308L, now)
                assertSame(good, watch.lastGood)
                assertSame(pending, watch.pending)
                assertFalse(watch.voidUndispatched(checkNotNull(grant)))
                assertEquals(listOf("gone"), season.lowered)
                assertEquals(listOf("Rebuilt a in 7 ms"), output)
                grant = Grant(73, pending)
                watch.grantChanged(grant)
                retried = true
                return@run Event.SAVE
            }
            now += timeout
            // The earlier timeout is already queued when a second save reaches the owner.
            if (now == 308L) {
                if (staleRead == null) save(finalMember) else readGrant = {
                    val stale = staleRead()
                    readGrant = { grant }
                    grant = null
                    watch.grantChanged(null)
                    assertTrue(members.delete())
                    grant = Grant(72, pending)
                    watch.grantChanged(grant)
                    save(finalMember)
                    stale
                }
            }
            Event.QUIET
        }, {
            starts += now
            assertSame(good, watch.lastGood)
            assertSame(pending, watch.pending)
            if (conflict && now > 208L) assertTrue(retried)
            val item = season.build()
            if ("ally" in season.checked.last()) Built(mapOf("2" to item.pack), item.rebuilt, item.current) else {
                val text = CapturedSource("b", item.path, item.pack.decodeToString())
                val issue = checkNotNull(text.diagnostic("b", 2, 3, "Unknown ally", "Check membership."))
                Failed(object : AbstractList<Diagnostic>() {
                    override val size = 2
                    override fun get(index: Int): Diagnostic {
                        if (season.checked.size == 1) {
                            check(index == 0) { "Read a superseded diagnostic" }
                            save("peer")
                        }
                        return if (index == 0) issue else issue.copy(problem = "Missing fact")
                    }
                })
            }
        }, output::add, { now * 1_000_000 })
        assertEquals(listOf(101L, 208L, 408L), starts)
        assertEquals(stamp, members.lastModified())
        assertEquals(listOf(setOf("gone"), setOf(finalMember)), season.checked)
        assertSame(pending, watch.pending)
        assertFalse(watch.isCurrent(pending))
        assertNull(watch.prepare())
        if (finalMember == "ally") {
            assertEquals(listOf("gone", "ally"), season.lowered)
            assertEquals(listOf("Rebuilt a in 7 ms", "Rebuilt 2 in 0 ms"), output)
            assertEquals(2L, watch.lastGood?.number)
            assertArrayEquals(season.bindings.readBytes(), watch.lastGood!!.pack("2"))
        } else {
            assertEquals(listOf("gone"), season.lowered)
            assertSame(good, watch.lastGood)
            assertEquals(listOf("Rebuilt a in 7 ms",
                "moved/b:2:3: Unknown ally\n  'ally'\n  ^\nCheck membership.",
                "moved/b:2:3: Missing fact\n  'ally'\n  ^\nCheck membership."), output)
        }
        if (staleRead != null) {
            assertTrue(watch.voidUndispatched(checkNotNull(grant)))
            if (finalMember == "ally") assertTrue(watch.isCurrent(checkNotNull(watch.prepare())))
            else assertNull(watch.prepare())
        }
    }

    @Test fun repairDuringDebounceGetsItsOwnQuietWindowAfterADiagnosticSave() =
        saveDuringDeferredReadAndAgainAtExpiry("ally")

    @Test fun restoredInventoryDuringDebounceWaitsAgainEvenOnACacheHit() =
        saveDuringDeferredReadAndAgainAtExpiry("gone")

    @Test fun staleGrantReadCannotCancelARepairSavedUnderANewerGrant() =
        saveDuringDeferredReadAndAgainAtExpiry("ally") { grant }

    @Test fun staleAbsenceCannotCancelARestoredDiagnosticSavedUnderANewerGrant() =
        saveDuringDeferredReadAndAgainAtExpiry("gone") { null }

    @Test fun conflictingPrepareAtExpiryDiscardsTheQueuedRepairUntilANewGrantAndSave() =
        saveDuringDeferredReadAndAgainAtExpiry("ally", conflict = true) { Grant(72, Prepare(1, 71)) }

    @Test fun conflictingAnswerForTheNewEpochStillRetiresIt() {
        readGrant = {
            readGrant = { grant }
            watch.grantChanged(null)
            grant = Grant(72)
            watch.grantChanged(grant)
            watch.saved()
            Grant(72, Prepare(1, 71))
        }
        run(1L to "first", 300L to "retry")
        assertTrue(starts.isEmpty())
        assertNull(watch.lastGood)
        grant = Grant(73)
        run(500L to "fresh")
        assertEquals(listOf(600L), starts)
        assertTrue(watch.isCurrent(checkNotNull(watch.prepare())))
    }

    private fun withdrawAtExpiry(insideGrantRead: Boolean, saveOnReturn: Boolean = false) {
        var onRead: (() -> Unit)? = null
        val owner = WatchDraft({
            onRead?.invoke()
            grant
        }, 100)
        source = "prior"
        owner.saved()
        owner.run({ if (it == null) Event.CLOSED else Event.QUIET }, ::built, output::add, { 0L })
        val first = checkNotNull(owner.lastGood)
        val old = checkNotNull(owner.prepare())
        val season = WatchSeason(temp)
        val members = season.members.apply { writeText("ally") }
        val stamp = members.lastModified()
        fun restore() {
            onRead = null
            grant = null
            owner.grantChanged(null)
            assertTrue(members.delete())
            members.writeText("ally")
            assertTrue(members.setLastModified(stamp))
            assertEquals(stamp, members.lastModified())
            grant = Grant(72, old)
            owner.grantChanged(grant)
            if (saveOnReturn) owner.saved()
        }
        fun saveAndDrain() {
            owner.saved()
            owner.run({ timeout ->
                waits += timeout
                if (timeout == null) return@run Event.CLOSED
                now += timeout
                if (now == 200L) {
                    if (insideGrantRead) {
                        onRead = ::restore
                    } else restore()
                }
                Event.QUIET
            }, {
                starts += now
                val item = season.build()
                val packs = mapOf("2" to item.pack)
                if (starts.size == 1) Built(packs, object : AbstractList<String>() {
                    override val size = 2
                    override fun get(index: Int): String {
                        check(index == 0) { "Read past the superseded success" }
                        members.writeText("peer")
                        owner.saved()
                        return "2"
                    }
                }, item.current) else Built(packs, item.rebuilt, item.current)
            }, output::add, { now * 1_000_000 })
        }
        saveAndDrain()
        if (saveOnReturn) {
            assertEquals(listOf(100L, 100L, 100L, null), waits)
        } else {
            assertEquals(listOf(100L), starts)
            assertEquals(listOf(100L, 100L, null), waits)
            assertSame(first, owner.lastGood)
            assertEquals(listOf("Rebuilt a in 0 ms"), output)
            assertFalse(owner.isCurrent(old))
            assertSame(old, owner.pending)
            saveAndDrain()
        }
        assertFalse(owner.isCurrent(old))
        assertFalse(owner.voidUndispatched(Grant(72, Prepare(old.generation, old.epoch))))
        assertSame(old, owner.pending)
        assertEquals(listOf(100L, 300L), starts)
        assertEquals(listOf("ally"), season.lowered)
        assertEquals(listOf(setOf("ally"), setOf("ally")), season.checked)
        assertEquals(listOf("Rebuilt a in 0 ms", "Rebuilt nothing in 0 ms"), output)
        assertEquals(2L, owner.lastGood?.number)
        assertEquals("ally", owner.lastGood!!.pack("2").decodeToString())
        assertNull(owner.prepare())
        assertSame(old, owner.pending)
        assertTrue(owner.voidUndispatched(checkNotNull(grant)))
        assertTrue(owner.isCurrent(checkNotNull(owner.prepare())))
    }

    @Test fun withdrawalInAwaitRetiresTheSaveFromADeferredSuccess() = withdrawAtExpiry(false)

    @Test fun withdrawalInTheExpiryGrantReadRetiresTheDeferredSave() = withdrawAtExpiry(true)

    @Test fun freshSaveInsideTheExpiryGrantReadWaitsAFullWindow() =
        withdrawAtExpiry(insideGrantRead = true, saveOnReturn = true)

    @Test fun brokenSaveKeepsThePreviousPairUntilOneFixedGeneration() {
        run(1L to "a")
        val first = checkNotNull(watch.lastGood)
        run(300L to "?") {
            Failed(listOf(
                Diagnostic("x", 3, 3, "\t ?", "Unexpected symbol", "Remove the symbol."),
                Diagnostic("y", 1, 1, "", "Missing value", "Add a value."),
            ))
        }
        assertSame(first, watch.lastGood)
        assertNull(watch.prepare())
        run(600L to "b")
        assertEquals("a", first.pack("a").decodeToString())
        assertEquals("b", watch.lastGood!!.pack("a").decodeToString())
        assertEquals(2L, watch.lastGood!!.number)
        assertEquals(listOf(
            "Rebuilt a in 7 ms",
            "x:3:3: Unexpected symbol\n\t ?\n\t ^\nRemove the symbol.",
            "y:1:1: Missing value\n\n^\nAdd a value.",
            "Rebuilt a in 7 ms",
        ), output)
    }

    @Test fun sameBytesSavedBetweenProducerReadsRetireTheFirstSelection() {
        run(1L to "a") {
            val left = source.toByteArray()
            if (starts.size == 1) watch.saved()
            Built(mapOf("a" to left, "b" to source.toByteArray()), emptyList())
        }
        assertEquals(listOf(101L, 208L), starts)
        assertEquals(listOf("Rebuilt nothing in 7 ms"), output)
        assertEquals(1L, watch.lastGood!!.number)
    }

    @Test fun clockSaveOrWithdrawalStopsBeforeTheFirstProducerRead() {
        for (withdraw in listOf(false, true)) {
            var reads = 0
            val owner = WatchDraft({
                reads++
                grant
            })
            val events = ArrayDeque(listOf(Event.SAVE, Event.QUIET, Event.CLOSED))
            owner.run({ events.removeFirst() }, {
                error("Producer read after invalidation")
            }, { error("Unexpected delivery") }, {
                assertTrue(reads > 0)
                if (withdraw) {
                    owner.grantChanged(null)
                    owner.grantChanged(grant)
                } else owner.saved()
                0L
            })
            assertNull(owner.lastGood)
            assertNull(owner.prepare())
        }
    }

    @Test fun withdrawalDuringElapsedTimeReadSuppressesTheCompletedGeneration() {
        run(1L to "first")
        val prior = watch.lastGood
        var ticks = 0
        val events = ArrayDeque(listOf(Event.SAVE, Event.QUIET, Event.CLOSED))
        watch.run({ events.removeFirst() }, ::built, output::add, {
            if (++ticks == 2) grant = Grant(72)
            0L
        })
        assertEquals(2, ticks)
        assertSame(prior, watch.lastGood)
        assertNull(watch.prepare())
        assertEquals(listOf("Rebuilt a in 7 ms"), output)
    }

    private fun interruptEachRead(steps: List<String>, result: ((String) -> Unit) -> Result) {
        run(now + 1 to "first")
        val good = checkNotNull(watch.lastGood)
        val printed = output.toList()
        for (step in steps) {
            var returned = false
            var withdrawn = false
            run(now + 1 to "changed") {
                val attempt = result { read ->
                    // Failed checks non-emptiness inside the producer, before the watcher takes ownership.
                    if (returned) {
                        check(!withdrawn) { "Read after withdrawal at $step" }
                        if (read == step) {
                            withdrawn = true
                            watch.grantChanged(null)
                            grant = Grant(checkNotNull(grant).epoch + 1)
                            watch.grantChanged(grant)
                        }
                    }
                }
                returned = true
                attempt
            }
            assertTrue(step, withdrawn)
            assertSame(step, good, watch.lastGood)
            assertEquals(step, printed, output)
            assertNull(step, watch.prepare())
        }
    }

    @Test fun withdrawalInsideRebuiltIdsOrDiagnosticsStopsAtThatRead() {
        fun <T> lazyRows(rows: List<T>, read: (String) -> Unit) = object : AbstractList<T>() {
            override val size get() = rows.size.also { read("size") }
            override fun get(index: Int) = rows[index].also { read("item $index") }
        }
        val steps = listOf("size", "item 0", "item 1")
        interruptEachRead(steps) { read -> Built(built().packs, lazyRows(listOf("a", "b"), read)) }
        val first = Diagnostic("a", 1, 1, "?", "Invalid", "Remove it.")
        interruptEachRead(steps) { read -> Failed(lazyRows(listOf(first, first.copy(line = 2)), read)) }
    }

    @Test fun withdrawalInsidePackIterationStopsBeforeTheNextAccessor() {
        interruptEachRead(listOf("entries", "iterator", "hasNext", "next", "key", "value", "end")) { read ->
            val packs = built().packs
            val rows = packs.entries.map { entry ->
                object : Map.Entry<String, ByteArray> {
                    override val key get() = entry.key.also { read("key") }
                    override val value get() = entry.value.also { read("value") }
                }
            }
            val lazyEntries = object : AbstractSet<Map.Entry<String, ByteArray>>() {
                override val size get() = rows.size
                override fun iterator(): Iterator<Map.Entry<String, ByteArray>> {
                    read("iterator")
                    val source = rows.iterator()
                    return object : Iterator<Map.Entry<String, ByteArray>> {
                        override fun hasNext() = source.hasNext().also { read(if (it) "hasNext" else "end") }
                        override fun next() = source.next().also { read("next") }
                    }
                }
            }
            val lazyPacks = object : Map<String, ByteArray> by packs {
                override val entries get() = lazyEntries.also { read("entries") }
            }
            Built(lazyPacks, listOf("a", "b"))
        }
    }

    @Test fun restoringIdenticalInventoryAfterSeasonCheckCannotRevivePacksOrDiagnostics() {
        val season = WatchSeason(temp, "targets = [\r\n# note\r\n  'ally'\r\n]")
        val members = season.members.apply { writeText("ally") }
        var matches = { false }
        fun compile(withdraw: Boolean): Result {
            val enrolled = checkNotNull(grant)
            val item = season.build()
            matches = item.current
            fun <T> deferred(rows: List<T>) = object : AbstractList<T>() {
                override val size get() = rows.size
                override fun get(index: Int): T {
                    assertEquals("Read a retired result", enrolled, grant)
                    return rows[index]
                }
            }
            val result = if ("ally" in season.checked.last()) {
                Built(mapOf("2" to item.pack), deferred(item.rebuilt), item.current)
            } else {
                val text = CapturedSource("b", item.path, item.pack.decodeToString())
                val issue = checkNotNull(text.diagnostic("b", 3, 3, "Unknown ally", "Check membership."))
                Failed(deferred(listOf(issue)))
            }
            if (withdraw) {
                val bytes = members.readBytes()
                val stamp = members.lastModified()
                grant = null
                watch.grantChanged(null)
                assertTrue(members.delete())
                members.writeBytes(bytes)
                assertTrue(members.setLastModified(stamp))
                grant = Grant(enrolled.epoch + 1, watch.pending)
                watch.grantChanged(grant)
            }
            return result
        }

        run(1L to "initial") { compile(false) }
        val first = checkNotNull(watch.lastGood)
        val old = checkNotNull(watch.prepare())
        members.writeText("ally\npeer")
        run(200L to "valid") { compile(true) }
        assertTrue(matches())
        assertSame(first, watch.lastGood)
        assertSame(old, watch.pending)
        assertFalse(watch.isCurrent(old))
        assertTrue(watch.voidUndispatched(checkNotNull(grant)))
        assertNull(watch.prepare())
        assertEquals(listOf("Rebuilt 2 in 7 ms"), output)
        run(400L to "valid") { compile(false) }
        val fresh = checkNotNull(watch.lastGood)
        val next = checkNotNull(watch.prepare())
        assertEquals(2L, fresh.number)
        assertArrayEquals(first.pack("2"), fresh.pack("2"))
        assertNotSame(old, next)
        assertTrue(watch.isCurrent(next))
        assertEquals("Rebuilt nothing in 7 ms", output.last())

        members.writeText("gone\npeer")
        run(600L to "invalid") { compile(true) }
        assertTrue(matches())
        assertSame(fresh, watch.lastGood)
        assertFalse(watch.isCurrent(next))
        assertSame(next, watch.pending)
        assertEquals(2, output.size)
        run(800L to "invalid") { compile(false) }
        assertSame(fresh, watch.lastGood)
        assertEquals(3, output.size)
        assertEquals("moved/b:3:3: Unknown ally\n  'ally'\n  ^\nCheck membership.", output.last())
        assertEquals(5, season.checked.size)
        assertEquals(listOf("ally", "ally\npeer", "gone\npeer"), season.lowered)
    }

    @Test fun supersededDiagnosticsDoNotDescribeTheFixedSave() {
        run(1L to "?") {
            if (starts.size == 1) {
                watch.saved()
                source = "fixed"
                Failed(listOf(Diagnostic("x", 1, 1, "?", "Invalid", "Remove it.")))
            } else built()
        }
        assertEquals(listOf("Rebuilt a in 7 ms"), output)
        assertEquals("fixed", watch.lastGood!!.pack("a").decodeToString())
    }

    @Test fun withdrawalBetweenProducerReadsAndReplayBothFailClosed() {
        run(1L to "a") {
            grant = Grant(72)
            built()
        }
        assertNull(watch.lastGood)
        grant = Grant(71)
        run(300L to "a")
        grant = Grant(72)
        run(600L to "a")
        assertEquals(listOf(101L), starts)
        assertTrue(output.isEmpty())
        grant = Grant(73)
        run(900L to "a")
        assertEquals(1L, watch.lastGood!!.number)
    }

    @Test fun missingAuthorityAfterCompileDisablesPreparationDespiteRestoredEpoch() {
        run(1L to "a")
        grant = null
        assertNull(watch.prepare())
        grant = Grant(71)
        assertNull(watch.prepare())
        run(300L to "a")
        assertEquals(1L, watch.lastGood!!.number)
        assertNull(watch.prepare())
    }

    @Test fun voidRequiresExactUndispatchedOccurrenceAndCurrentIndependentDecision() {
        run(1L to "a")
        val first = checkNotNull(watch.prepare())
        assertTrue(watch.isCurrent(first))
        run(300L to "a")
        assertFalse(watch.isCurrent(first))
        assertNull(watch.prepare())
        val wrong = Prepare(first.generation, first.epoch)
        grant = Grant(72, wrong)
        assertFalse(watch.voidUndispatched(checkNotNull(grant)))
        val answer = Grant(73, first)
        assertFalse(watch.voidUndispatched(answer))
        assertSame(first, watch.pending)
        grant = answer
        assertTrue(watch.voidUndispatched(answer))
        assertFalse(watch.voidUndispatched(answer))
        assertNull(watch.prepare())
        run(600L to "a")
        val second = checkNotNull(watch.prepare())
        assertNotSame(first, second)
        assertTrue(watch.isCurrent(second))
        assertFalse(watch.voidUndispatched(answer))
        grant = null
        assertFalse(watch.isCurrent(second))
        assertSame(second, watch.pending)
    }

    @Test fun generationHoldsCopiesAcrossCompilerAndReaderBufferReuse() {
        val scratch = byteArrayOf(1, 2)
        run(1L to "a") { Built(mapOf("a" to scratch), listOf("a")) }
        scratch.fill(3)
        val generation = checkNotNull(watch.lastGood)
        generation.pack("a").fill(4)
        assertArrayEquals(byteArrayOf(1, 2), generation.pack("a"))
    }

    @Test fun editDuringFirstDiagnosticSuppressesTheRestAndRebuildsOnce() {
        val first = Diagnostic("a", 1, 1, "?", "invalid", "Remove the marker.")
        val second = first.copy(line = 2)
        var builds = 0
        var initial = true
        watch.run({ timeout ->
            when {
                initial -> Event.SAVE.also { initial = false }
                timeout != null -> Event.QUIET
                else -> Event.CLOSED
            }
        }, {
            if (++builds == 1) Failed(listOf(first, second)) else built()
        }, { line ->
            output += line
            if (output.size == 1) watch.saved()
        }, { 0L })

        assertEquals(listOf(first.render(), "Rebuilt a in 0 ms"), output)
        assertEquals(2, builds)
        assertEquals(1L, watch.lastGood?.number)
    }
}
