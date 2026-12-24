package studio.engine.files

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.engine.query.filePage
import studio.engine.sample
import studio.engine.search.FileSearch
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class RevealedFilesTest {
    private val mini = sample()
    private val header = mini.second.header
    private val origin = FileOrigin(header.season, header.episode)
    private val pin = PinId("test")
    private val fromStart = AssetId("public")
    private val hidden = AssetId("hidden")
    private val gated = AssetId("gated")
    private val grant = FileVisibility.Granted(pin, origin.season)
    private val anchor = FileVisibility.AtAnchor(origin, NARRATION)
    private val title = mini.first.copy(files = directory())
    private val baseline = RevealedFiles.start(title)

    private fun entry(
        id: AssetId,
        gate: FileVisibility,
        folder: String,
    ) = FileDef(
        id,
        FileDetails(folder, id.value, header.date),
        FileContent.Document(id.value, origin, ZERO),
        gate,
    )

    private fun directory() =
        FileDirectory(
            listOf(FileFolder("a", "A"), FileFolder("b", "B"), FileFolder("unused", "C")),
            listOf(
                entry(fromStart, FileVisibility.Always, "a"),
                entry(hidden, anchor, "b"),
                entry(gated, grant, "b"),
            ),
        )

    private fun program(mode: GrantMode = GrantMode.MANUAL): EpisodePack {
        val condition = assertNotNull(FlagExpr.parse("SHOW").getOrNull())
        val options = listOf(OptionDef("A", flags = listOf(FlagId("SHOW"))), OptionDef("B"))
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, options)
        val ops =
            listOf(
                Op.Ask(ZERO),
                Op.JumpUnless(condition, END),
                Op.Narrate(listOf("x")),
                Op.Grant(pin, mode),
                Op.Ask(ONE),
                Op.Lock("", true),
            )
        return EpisodePack(header, ops, listOf(ask, ask), pins = listOf(PinDef(pin, "", "")))
    }

    private fun branch(
        pack: EpisodePack,
        index: Int,
    ): Step {
        val ask = Vm.run(pack, World.start(title, pack))
        return assertNotNull(Vm.apply(pack, ask.world, Input.Choose(ZERO, index)).getOrNull())
    }

    @Test
    fun argumentRowsMatchVisibleRegisterCellsAndNeverShiftPastMalformedData() {
        val file = entry(fromStart, FileVisibility.Always, "a").copy(source = FileContent.Log("desk", origin))

        fun passages(record: String): List<Pair<Target, String>> {
            val log = Json.parseToJsonElement(record).jsonObject
            val pack = EpisodePack(header, emptyList(), direction = mapOf("log.desk" to log))
            return pack.filePage(file).passages
        }

        val data =
            """{"columns":["Gate"],"rows":[
                |{"time":"12:00","text":"Entry","cells":["West"]},
                |{"time":"12:01","text":"Entry","cells":["East"]}]}
            """.trimMargin()
        assertEquals(LogRowTarget(fromStart, ONE) to "12:00 · Entry · West", passages(data).first())
        assertTrue(passages(data.replace("West", "")).isEmpty())
    }

    @Test
    fun restoredFilesAppearAtTheirOriginalRevealCutsIncludingGrantsFromEarlierSteps() {
        val pack = program()
        val start = World.start(title, pack)
        val first = Vm.run(pack, start)
        val branch = branch(pack, ZERO)
        val grant = assertNotNull(Vm.apply(pack, branch.world, Input.PinIt(pin)).getOrNull())
        val restored = FileTimeline(title).record(first).record(branch).record(grant)
        assertEquals(baseline.visible, restored.at(ZERO).visible)
        val before = restored.at(grant.world.seq.dec())
        assertEquals(listOf(fromStart, hidden), before.visible.files.map { it.id })
        assertEquals(
            listOf(fromStart, hidden, gated),
            restored
                .at(grant.world.seq)
                .visible.files
                .map { it.id },
        )
        assertSame(before, restored.at(grant.world.seq.dec()))
        val skipped = FileTimeline(title).record(first).record(branch(pack, ONE))
        assertEquals(baseline.visible, skipped.at(grant.world.seq).visible)
    }

    @Test
    fun nameAndLineSearchNeverReadHiddenFilesAndDoNotRetainASkippedBranch() {
        val step = branch(program(), ZERO)
        val revealed = baseline.reveal(step, setOf(NARRATION), step.world.seq)
        val reads = mutableListOf<AssetId>()

        fun index(directory: FileDirectory) =
            FileSearch(directory) { file ->
                reads.add(file.id)
                if (file.id == hidden) listOf("Dispatch record", "Dispatch office") else emptyList()
            }
        val unopened = index(baseline.visible)
        assertEquals(listOf(fromStart), reads)
        assertTrue(unopened.find("dispatch").isEmpty())
        assertTrue(unopened.find(hidden.value).isEmpty())
        val visible = index(revealed.visible)
        assertEquals(listOf(hidden), visible.find("DISPat"))
        assertEquals(listOf(hidden), visible.find("hidden"))
        assertFalse(gated in reads)
        val other = branch(program(), ONE)
        val skipped = baseline.reveal(other, setOf(NARRATION), other.world.seq)
        assertTrue(index(skipped.visible).find("dispatch").isEmpty())
        assertTrue(unopened.find("dispatch").isEmpty())
    }

    @Test
    fun executingAnAnchorAloneNeverAddsAFileOrFolder() {
        val step = branch(program(), ZERO)
        assertTrue(NARRATION in step.visited)
        assertSame(baseline, baseline.reveal(step, emptySet(), step.world.seq))
        assertEquals(listOf(fromStart), baseline.visible.files.map { it.id })
        assertEquals(listOf("a"), baseline.visible.folders.map { it.id })
        val displayed = baseline.reveal(step, setOf(NARRATION), step.world.seq)
        assertEquals(listOf(fromStart, hidden), displayed.visible.files.map { it.id })
        assertEquals(listOf("a", "b"), displayed.visible.folders.map { it.id })
        assertSame(displayed, displayed.reveal(step, setOf(NARRATION), step.world.seq))
    }

    @Test
    fun aSkippedBranchCannotUnlockEvenWhenItsOperationNumberIsReported() {
        val pack = program()
        val skipped = branch(pack, ONE)
        assertFalse(NARRATION in skipped.visited)
        assertSame(baseline, baseline.reveal(skipped, setOf(NARRATION), skipped.world.seq))
        val other = branch(pack, ZERO)
        val revealed = baseline.reveal(other, setOf(NARRATION), other.world.seq)
        assertTrue(revealed.visible.files.any { it.id == hidden })
        assertFalse(baseline.visible.files.any { it.id == hidden })
        assertEquals(baseline.visible, RevealedFiles.start(title).visible)
    }

    @Test
    fun onlyARevealedGrantCanUnlockAManualSource() {
        val pack = program()
        val offer = branch(pack, ZERO)
        assertTrue(offer.emits.any { it is Emit.PinOffered })
        assertSame(baseline, baseline.reveal(offer, emptySet(), offer.world.seq))
        val receive = assertNotNull(Vm.apply(pack, offer.world, Input.PinIt(pin)).getOrNull())
        val seq = receive.world.seq
        assertTrue(receive.emits.any { it is Emit.PinGranted })
        assertSame(baseline, baseline.reveal(receive, emptySet(), seq.dec()))
        val accepted = baseline.reveal(receive, emptySet(), seq)
        assertEquals(listOf(fromStart, gated), accepted.visible.files.map { it.id })
        assertSame(accepted, accepted.reveal(receive, emptySet(), seq))
        val later = assertNotNull(Vm.apply(pack, receive.world, Input.Choose(ONE, ZERO)).getOrNull())
        assertSame(baseline, baseline.reveal(later, emptySet(), later.world.seq))
    }

    @Test
    fun automaticGrantsAndAnchorsAdvanceIndependentlyAndReplayExactly() {
        val pack = program(GrantMode.AUTO)
        val step = branch(pack, ZERO)
        val first = baseline.reveal(step, setOf(NARRATION), step.world.seq.dec())
        assertEquals(listOf(fromStart, hidden), first.visible.files.map { it.id })
        val all = first.reveal(step, emptySet(), step.world.seq)
        assertEquals(listOf(fromStart, hidden, gated), all.visible.files.map { it.id })
        val journal = Journal().append(Input.Choose(ZERO, ZERO))
        val replay = assertIs<ReplayResult.Finished>(Replayer.replay(pack, World.start(title, pack), journal))
        val restored = RevealedFiles.start(title).reveal(replay.step, setOf(NARRATION), replay.step.world.seq)
        assertEquals(all.visible, restored.visible)
    }

    @Test
    fun rejectMismatchedTitlesSeasonsAndInvalidRevealBounds() {
        val pack = program(GrantMode.AUTO)
        val wrongTitle =
            EpisodePack(header.copy(title = TitleId("other")), pack.ops, pack.interactions, pins = pack.pins)
        val wrongSeason =
            EpisodePack(header.copy(season = SeasonId("other")), pack.ops, pack.interactions, pins = pack.pins)
        for (candidate in listOf(wrongTitle, wrongSeason)) {
            val step = branch(candidate, ZERO)
            assertSame(baseline, baseline.reveal(step, setOf(NARRATION), step.world.seq))
        }
        val step = branch(pack, ZERO)
        assertSame(baseline, baseline.reveal(step, setOf(NARRATION), step.world.seq.inc()))
        assertSame(baseline, baseline.reveal(step, setOf(NARRATION), ZERO.dec()))
        val absent = RevealedFiles.start(title.copy(files = null))
        assertTrue(absent.visible.files.isEmpty())
        assertTrue(absent.visible.folders.isEmpty())
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val NARRATION = 2
        const val END = 5
    }
}
