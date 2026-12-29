package studio.engine.vm

import kotlinx.collections.immutable.toPersistentList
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
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Grounds
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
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

    /** An update puts one more file and one more conversation in front. What it took away leaves the table. */
    @Test
    fun theyAreKnownByTheirNamesAndNotByTheirPlaces() {
        val book = Target.File(register.file)
        val (world, journal) = case.play(listOf(RECEIPT, LINE, register))
        val row = Input.SavePin(LINE.thread, SECOND)
        val inputs =
            Journal(
                journal.inputs
                    .toMutableList()
                    .apply { add(FIRST, row) }
                    .toPersistentList(),
            )
        val current = CurrentEpisode(world.episode, "", "", journal = inputs)
        val result = assertNotNull(case.replay(inputs).result)
        val codes = ReplayCodes(titled("register"), case.pack, result).record(current)
        val old = listOf<Any>(RECEIPT, LINE.thread)
        for ((files, papers) in listOf(listOf("notes", "register") to old + book, listOf("notes") to old)) {
            val reader =
                ReplayCodes(titled(*files.toTypedArray(), others = SECOND), case.pack, result.copy(replay = codes))
            val finished = case.replay(reader.journal())
            assertEquals(papers, finished.papers(), "$files")
            assertEquals(listOf(row.thread), finished.inventory.playerPins.map { it.thread }, "$files")
        }
    }

    private fun titled(
        vararg files: String,
        others: Int = 0,
    ): TitlePack {
        val details = FileDetails("", "", case.pack.header.date)
        val entries = files.map { FileDef(AssetId(it), details, FileContent.Image(AssetId(it)), FileVisibility.Always) }
        val cast = case.title.cast
        val chat = cast.threads.first()
        val more = List(others) { ThreadDef(ThreadId("more-$it"), "More", chat.kind, "More", chat.host, chat.members) }
        val directory = FileDirectory(emptyList(), entries)
        return case.title.copy(cast = Cast(cast.contacts, more + cast.threads), files = directory)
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
        const val SECOND = 1
    }
}
