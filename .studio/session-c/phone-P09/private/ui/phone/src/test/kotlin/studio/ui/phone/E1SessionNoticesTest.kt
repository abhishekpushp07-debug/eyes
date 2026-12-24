package studio.ui.phone

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Emit
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.testkit.Fixtures
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test

internal class E1SessionNoticesTest {
    @Test
    fun theFirstRealSessionStartsDarkAndWaitsForItsFirstTap() {
        val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
        val path = "build/titles/$id"
        val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$path/title.pack")).getOrNull())
        val episode = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$path/s1/e01.pack")).getOrNull())
        val step = Vm.run(episode, World.start(title, episode))
        val initial = step.emits.filterIsInstance<Emit.ItemAdded>().first()
        VirtualDirector({ scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, title, episode, clock, dispatcher = dispatcher)
        }, { it.state }).use { time ->
            val session = time.director
            val notices = SessionNotices(session, title, time.clock, time.scope)
            val gap = title.manifest.pacing.bubbleGapMs
            time.advance(gap - 1L)
            check(notices.state.value.center.lockStack.isEmpty())
            time.advance(1L)
            val frame = notices.state.value
            val opening = checkNotNull(frame.opening)
            check(opening.screen.clock == "06:00" && opening.rows.size == 1)
            check(frame.center.banner == null && frame.center.badges.threads.values.sum() == 0)
            val row = opening.rows.single().newest
            check(row.context == NoticeTarget.Open(initial.context))
            time.advance(60_000L)
            val state = session.state.value
            check(state.director.mode == DirectorMode.WAITING_FOCUS && state.director.locked)
            check(state.view.revealed == 0 && notices.state.value.shade.single().single() == row)
            var opened = false
            notices.tap(frame.playback, row.context) { opened = initial.context == it }
            time.advanceUntilIdle()
            val after = session.state.value
            check(opened && after.director.focus == initial.context && !after.director.locked)
            check(after.view.revealed > 0 && after.readThrough.isEmpty())
            session.intent(Intent.Close)
            time.advanceUntilIdle()
            check(notices.state.value.center.lockStack.isEmpty())
        }
    }
}
