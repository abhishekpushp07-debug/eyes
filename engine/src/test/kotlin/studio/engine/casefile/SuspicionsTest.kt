package studio.engine.casefile

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.query.CaseFile
import studio.engine.save.AtomicStore
import studio.engine.session.History
import studio.engine.session.Intent
import studio.kernel.ContactId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.story.SuspectTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class SuspicionsTest {
    /** The first question of the night in other words, so that he can name one on that evening and another one later. */
    private val packs =
        FourDays.packs.map { pack ->
            val first = pack.header.episode == FourDays.FIRST
            pack.with(pack.interactions.map { if (first && it.tool == SuspectTable.NIGHT) it.asking(MONDAY) else it })
        }
    private val road = FourDays(mapOf(MONDAY to TARN, LATER to SEDGE), packs)
    private val season = road.play()

    private fun history(from: List<EpisodePack> = packs) = History(road.title) { from[it.episode.dec()] }

    private fun Season.after(evening: Int): CaseFile = book(evenings[evening.dec()].frame(), history()).caseFile()

    @Test
    fun theLineStandsOnlyForTheOneHeNamedAndOnTheFirstDay() {
        val file = season.after(FourDays.LAST)
        val named = listOf("1 1 tarn Tarn", "2 2 sedge $NUMBER", "3 3 sedge $NUMBER")
        assertEquals(named, file.suspected.map { "${it.episode} ${it.day} ${it.contact.value} ${it.name}" })
        assertEquals(packs.map { it.header.date }.dropLast(FourDays.FIRST), file.suspected.map { it.date })
        assertEquals(FourDays.FIRST, file.saidSo(ContactId("tarn"))?.day)
        assertEquals(FourDays.SECOND, file.saidSo(ContactId("sedge"))?.day)
        for (never in listOf("wick", "olm", "ash")) assertNull(file.saidSo(ContactId(never)), never)
    }

    @Test
    fun whoeverNamesNobodyHasSaidNothing() {
        val nobody = FourDays(mapOf(MONDAY to NOBODY, LATER to SEDGE), packs).play()
        assertEquals(emptyList(), nobody.after(FourDays.FIRST).suspected.toList())
        assertNull(nobody.after(FourDays.LAST).saidSo(ContactId("tarn")))
        assertEquals(FourDays.SECOND, nobody.after(FourDays.LAST).saidSo(ContactId("sedge"))?.day)
    }

    /** He believes it, and that is all: no fact, no decision and no open question comes of it. */
    @Test
    fun nothingElseInTheFileKnowsOfIt() {
        val other = FourDays(mapOf(MONDAY to WICK, LATER to NOT_HIM), packs).play()
        for (evening in FourDays.FIRST..FourDays.LAST) {
            val (one, two) = listOf(season, other).map { it.after(evening) }
            assertEquals(one.copy(suspected = persistentListOf()), two.copy(suspected = persistentListOf()))
        }
    }

    @Test
    fun itIsInTheFileOnceHeHasTappedAndNotBefore() {
        val evening = season.evenings.first()
        val asked =
            evening.journal.inputs.indices
                .single { evening.isQuiet(it) }
        val before = season.book(evening.frame(asked), history()).caseFile()
        assertNull(before.saidSo(ContactId("tarn")))
        val after = season.book(evening.frame(asked.inc()), history()).caseFile()
        assertEquals(FourDays.FIRST, after.saidSo(ContactId("tarn"))?.day)
    }

    /** An evening that ends after midnight belongs to the new day, like everything else that happened then. */
    @Test
    fun theDayIsTheOneOnWhichTheEveningEnded() {
        val days = packs.map { if (it.header.episode == FourDays.SECOND) it.on(packs.first().header.date) else it }
        val late = FourDays(mapOf(MONDAY to TARN, LATER to SEDGE), days).play(through = FourDays.SECOND)
        val file = late.book(late.evenings.last().frame(), history(days)).caseFile()
        assertEquals(listOf(FourDays.FIRST, FourDays.SECOND), file.suspected.map { it.day })
        assertEquals(file.days.map { it.date }, file.suspected.map { it.date })
    }

    /** The evenings lie in the save by then, and their packs are read again. */
    @Test
    fun hisPhoneStillKnowsItAfterARestart() {
        val store = AtomicStore(MemoryFileSpace())
        assertNotNull(store.save(road.play(through = FourDays.THIRD).file).getOrNull())
        val source = SamplePacks { _, number -> road.title to packs[number.dec()] }
        SaveRig(store, road.title.manifest.id, source).use { rig ->
            val files =
                List(FourDays.SECOND) {
                    val session = rig.open()
                    session.intent(Intent.StartEpisode(FourDays.LAST))
                    rig.time.advance(NOW)
                    var file: CaseFile? = null
                    rig.time.scope.launch { file = session.caseFile(session.state.value) }
                    rig.time.advance(NOW)
                    rig.close(session)
                    assertNotNull(file)
                }
            for (file in files) {
                assertEquals(season.after(FourDays.THIRD).suspected, file.suspected)
                assertEquals(FourDays.SECOND, file.saidSo(ContactId("sedge"))?.day)
            }
        }
    }

    private fun InteractionDef.asking(words: String) =
        InteractionDef(present, tool, resolve, words, anchor, options, closesAt)

    private companion object {
        const val NOW = 0L
        const val MONDAY = "Whom on the first evening?"
        const val LATER = "Whom do you suspect"
        const val NUMBER = "+44 072"

        // The places of the names. On the first evening there are two, and nobody stands behind them.
        const val TARN = 0
        const val WICK = 1
        const val NOBODY = 2
        const val SEDGE = 2
        const val NOT_HIM = 3
    }
}
