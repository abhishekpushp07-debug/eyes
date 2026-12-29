package studio.engine.vm

import kotlinx.serialization.json.Json
import studio.engine.query.CaseFixture
import studio.engine.query.CaseFixture.Companion.BILL
import studio.engine.query.CaseFixture.Companion.FIRST
import studio.engine.query.CaseFixture.Companion.KEY
import studio.engine.query.CaseFixture.Companion.LINE
import studio.engine.query.CaseFixture.Companion.RECEIPT
import studio.engine.query.CaseFixture.Companion.leg
import studio.engine.query.CaseFixture.Companion.option
import studio.engine.query.CaseFixture.Companion.said
import studio.engine.save.CurrentEpisode
import studio.engine.save.SavedJournal
import studio.engine.session.ReplayCodes
import studio.engine.world.Replay
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Grounds
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/** What he laid is shown again in later episodes, so it must outlive the journal, a restart and a new wording. */
internal class LaidPapersTest {
    private val register = LogRowTarget(AssetId("register"), CaseFixture.LONG.toInt())
    private val grounds = Grounds(listOf(leg(LINE), leg(KEY, RECEIPT), leg(register, KEY)))
    private val came = ClaimId("came")
    private val case =
        CaseFixture(listOf(OptionDef("He came back", targets = listOf(said("left", grounds), said("came", grounds)))))
    private val reworded =
        CaseFixture(
            case.pack.interactions
                .single()
                .options,
            sold = "They sold it at ten",
        )

    private fun start(fixture: CaseFixture): World =
        Vm.run(fixture.pack, World.start(fixture.title, fixture.pack)).world

    private fun CaseFixture.play(vararg tables: List<Target>): Pair<World, Journal> {
        var world = start(this)
        var journal = Journal()
        for (table in tables) {
            val input = Input.Submit(FIRST, Target.Against(came, SetOf(table.toSet())))
            val step = assertNotNull(Vm.apply(pack, world, input).getOrNull())
            journal = journal.append(input, world, step)
            world = step.world
        }
        return world to journal
    }

    private fun CaseFixture.replay(journal: Journal): World =
        journal.inputs.fold(start(this)) { world, input ->
            assertNotNull(Vm.applyRecorded(pack, world, input).getOrNull(), "$input").world
        }

    private fun World.papers(): List<Any> =
        (
            pending
                .attempt(
                    FIRST,
                ).answer as SetOf
        ).items.filter { it !is Target.Pick }.map { it.messageRow()?.first ?: it }

    @Test
    fun theirKindsAndTheirOrderSurviveTheEpisode() {
        val (world, journal) = case.play(listOf(BILL, LINE), listOf(KEY, LINE, RECEIPT))
        assertEquals(Status.ENDED, world.status)
        assertEquals(listOf(KEY, LINE.thread, RECEIPT), world.papers())
        assertEquals(world, case.replay(journal))
        val result = assertNotNull(world.result)
        val current = CurrentEpisode(world.episode, "", "", journal = journal)
        val codes = ReplayCodes(case.title, case.pack, result).record(current)
        val finished = case.replay(ReplayCodes(case.title, case.pack, result.copy(replay = codes)).journal())
        assertEquals(world.pending.attempt(FIRST), finished.pending.attempt(FIRST))
    }

    /** An update brings a file and a conversation, and both stand in front of those that he laid. */
    @Test
    fun oneMoreInFrontShowsNoPaperThatHeNeverLaid() {
        val bill = Target.File(AssetId("bill"))
        val held = listOf(option("He came back", Grounds(listOf(leg(bill), leg(LINE), leg(KEY)))))
        val evening = CaseFixture(held, files = shelf(bill))
        val (world, codes) = evening.finish(bill, LINE, KEY)
        val later = CaseFixture(held, files = shelf(Target.File(AssetId("new")), bill)).title
        val chat = later.cast.threads.first()
        val wall = ThreadDef(ThreadId("wall"), "Wall", chat.kind, "Wall", chat.host, chat.members)
        val crowded = later.copy(cast = Cast(later.cast.contacts, listOf(wall) + later.cast.threads))
        val result = assertNotNull(world.result).copy(replay = codes)
        val read = ReplayCodes(crowded, evening.pack, result).journal().inputs.last()
        assertEquals(world.pending.attempt(FIRST).answer, (read as Input.Submit).target)
        assertEquals(listOf(bill, LINE.thread, KEY), world.papers())
    }

    private fun shelf(vararg files: Target.File): FileDirectory {
        val date = StoryDate(YEAR, FIRST.inc(), FIRST.inc())
        val rows =
            files.map { (id) ->
                val page = FileContent.Document(id.value, FileOrigin(SeasonId("s1"), FIRST.inc()), FIRST)
                FileDef(id, FileDetails("a", id.value, date), page, FileVisibility.Always)
            }
        return FileDirectory(listOf(FileFolder("a", "A")), rows)
    }

    private fun CaseFixture.finish(vararg papers: Target): Pair<World, Replay> {
        val input = Input.Submit(FIRST, SetOf(papers.toSet()))
        val world = start(this)
        val step = assertNotNull(Vm.apply(pack, world, input).getOrNull())
        val current = CurrentEpisode(world.episode, "", "", journal = Journal().append(input, world, step))
        return step.world to ReplayCodes(title, pack, assertNotNull(step.world.result)).record(current)
    }

    @Test
    fun aNewWordingChangesNeitherARefusalNorTheAnswer() {
        val (world, journal) = case.play(listOf(LINE), listOf(BILL, LINE, KEY), listOf(LINE, KEY))
        val later = reworded.replay(journal)
        assertEquals(world.pending.attempt(FIRST), later.pending.attempt(FIRST))
        assertEquals(Status.ENDED, later.status)
    }

    @Test
    fun aRefusedTableStaysRefusedWhateverItsPapersWouldDoNow() {
        val legs = listOf(leg(KEY), leg(LINE), leg(RECEIPT))
        val lacks = option("No hour", said("came", Grounds(legs, FIRST.inc())), ChoiceResult.WRONG)
        // Without its words the message fills no ground, and this table would look like the one that lacks the hour.
        val evening = CaseFixture(listOf(option("He came back", said("came", Grounds(legs))), lacks))
        val (world, journal) = evening.play(listOf(KEY, LINE))
        val generous = CaseFixture(listOf(option("He came back", said("came", Grounds(emptyList())))))
        for (fixture in listOf(evening, generous)) {
            assertEquals(world.pending.attempt(FIRST), fixture.replay(journal).pending.attempt(FIRST))
        }
    }

    @Test
    fun aSaveHoldsNoLineOfTheStory() {
        val (_, journal) = case.play(listOf(LINE), listOf(BILL, LINE, KEY), listOf(LINE, KEY))
        val saved = CanonicalJson.encode(SavedJournal, journal).decodeToString()
        assertFalse(LINE.fragment.substringBefore(' ') in saved, saved)
        assertEquals(journal, Json.decodeFromString(SavedJournal, saved))
    }

    private companion object {
        const val YEAR = 2020
    }
}
