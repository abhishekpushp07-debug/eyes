package studio.engine.query

import kotlinx.coroutines.launch
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.sample
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import kotlin.test.assertEquals

/** Two evenings of one season through the session and its save, so the second one has a past. [look] sees the second. */
internal fun twoEvenings(
    first: EpisodePack,
    second: EpisodePack,
    look: SaveRig.(TitleSession) -> Unit,
) = evenings(first, second, look = look)

/** The same with as many as there are. [look] sees the last. */
internal fun evenings(
    vararg packs: EpisodePack,
    look: SaveRig.(TitleSession) -> Unit,
) {
    val title = sample().first.copy(cast = watchCast)
    val source =
        SamplePacks { id, number ->
            val pack = packs[number.coerceAtMost(packs.size).dec()]
            val header = sample(id, SECOND).second.header.copy(episode = number)
            title to EpisodePack(header, pack.ops, pack.interactions, direction = pack.direction).withHashes()
        }
    SaveRig(AtomicStore(MemoryFileSpace()), source = source).use { rig ->
        val session = rig.open()
        session.intent(Intent.SetPace(Pace.INSTANT))
        rig.follow(session)
        for (number in SECOND..packs.size) {
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            session.intent(Intent.StartEpisode(number))
            rig.follow(session)
        }
        rig.look(session)
        rig.close(session)
    }
}

/** Goes where the story calls and sends what is ready, until it asks or ends. */
private fun SaveRig.follow(session: TitleSession) {
    time.advanceUntilIdle()
    while (true) {
        val screen = session.state.value.director
        val next = screen.notices.lastOrNull()
        when {
            screen.mode == DirectorMode.WAITING_FOCUS && next != null -> {
                session.intent(if (screen.locked) Intent.Unlock(next) else Intent.Focus(next.context))
            }

            screen.ready != null -> {
                session.intent(Intent.Play(Input.Send))
            }

            else -> {
                return
            }
        }
        time.advanceUntilIdle()
    }
}

/** What a screen gets that waits for it. */
internal fun <T : Any> SaveRig.wait(read: suspend () -> T): T {
    var found: T? = null
    time.scope.launch { found = read() }
    time.advance(NOW)
    return checkNotNull(found)
}

private const val SECOND = 2
private const val NOW = 0L
