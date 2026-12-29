package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.session.Next
import studio.engine.session.SeasonBoundary
import studio.engine.session.SeasonFlow.Active
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Pack
import studio.engine.vm.Journal
import studio.engine.world.*
import studio.kernel.*

/** Synthetic mini with two episode-one reveals and one common episode-two ending. */
internal object ColdRoads {
    val one = EpisodeKey(TitleId("t"), SeasonId("s"), 1)
    val room = ThreadId("room")
    val member = ContactId("c")
    val roster = SeasonRoster(setOf(member), mapOf(room to listOf(member)), setOf(room))
    val rows = listOf(SeasonRow(1, room, SeasonChange.Removed(member)), SeasonRow(2, room))

    fun finish(index: Int, persist: (Checkpoint) -> Unit = {}): Checkpoint {
        require(index in 0..1)
        var saved = Checkpoint(19, 0, Active(one, Journal()), emptyList())
        val boundary = SeasonBoundary(saved, 3, roster, { Pack.Ready }, {
            World(it.key, it.carry, it.facts)
        }) { prior, updated ->
            check(prior === saved)
            if (updated.between && updated.results.size == 2) persist(updated)
            saved = updated
        }
        val first = EpisodeResult(
            Carry(), Stats(), journalHash = 101L + index, replay = Replay(41, persistentListOf(index)),
        )
        val next = boundary.finish(saved, one, first, rows, setOf(index + 1)).getOrNull() as Next.Episode
        val two = one.copy(episode = 2)
        check(next.key == two)
        check(boundary.start(saved, two)?.facts == next.facts)
        val second = EpisodeResult(Carry(), Stats(), journalHash = 200, replay = Replay(42, persistentListOf(0)))
        check(boundary.finish(saved, two, second, emptyList(), emptySet()).getOrNull() is Next.Episode)
        check(saved.between && saved.revision == 3L)
        return saved
    }
}
