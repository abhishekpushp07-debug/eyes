package studio.engine.casefile

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.runBlocking
import studio.engine.director.Gate
import studio.engine.director.RevealedWorld
import studio.engine.session.History
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import kotlin.test.Test
import kotlin.test.assertEquals

/** What lies before the first evening, and the time between two evenings. */
internal class BookEdgesTest {
    private val days = FourDays()

    /** Old messages stand in the chat already. Nobody wrote them on this evening, and he has met nobody by them. */
    @Test
    fun whatStoodThereBeforeTheFirstEveningIsNotHis() {
        val old =
            SeedEntry(OLD, ThreadId("olm"), StoryInstant(MIDNIGHT), ContactId("olm"), "Are you in early tomorrow?")
        val threads =
            days.title.cast.threads
                .map { if (it.id == old.thread) it.standing() else it }
        val cast = Cast(days.title.cast.contacts, threads)
        val title = days.title.copy(cast = cast, seeds = SeedHistory(listOf(old)))
        val pack = FourDays.packs.first()
        val world = World.start(title, pack)
        assertEquals(
            FourDays.FIRST,
            world.threads
                .getValue(old.thread)
                .items.size,
        )
        val chapter = Chapter(title, RevealedWorld(world, NONE, pack))
        assertEquals(emptyList(), chapter.rows)
        assertEquals(emptyList(), chapter.company())
    }

    /** Until the next evening opens, his phone waits at the beginning of the last one. The book still has all of it. */
    @Test
    fun whileHeWaitsForTheNextEveningNothingOfTheLastIsMissing() {
        val season = days.play()
        val history = History(days.title) { FourDays.packs[it.episode.dec()] }
        for (evening in season.evenings) {
            val start = evening.frame(NONE, NONE)
            val waiting = start.copy(director = start.director.copy(gate = Gate(Long.MAX_VALUE, "tomorrow")))
            val saved =
                season.file.season.results
                    .take(evening.pack.header.episode)
            val book = runBlocking { history.book(waiting, SeasonState(saved.toPersistentList())) }
            val whole = season.book(evening.frame(), history)
            assertEquals(whole.chapters.map { it.page() }, book.chapters.map { it.page() })
        }
    }

    private fun ThreadDef.standing() = ThreadDef(id, written, kind, title, host, members, preexisting = true)

    private companion object {
        const val NONE = 0
        const val MIDNIGHT = 0L
        const val OLD = -1L
    }
}
