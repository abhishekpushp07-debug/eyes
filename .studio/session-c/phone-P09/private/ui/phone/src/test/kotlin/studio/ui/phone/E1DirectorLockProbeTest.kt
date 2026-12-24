package studio.ui.phone

import studio.engine.director.DirectorMode
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.vm.Emit
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.lock.opening
import studio.ui.phone.lock.tapLock
import studio.ui.phone.notify.DirectorNotices
import studio.ui.phone.notify.NoticeTarget
import kotlin.test.Test

internal class E1DirectorLockProbeTest {
    @Test
    fun openingOnTheActualFirstRequestRoutesAndRevealsOnlyAfterUnlock() {
        val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
        val path = "build/titles/$id"
        val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$path/title.pack")).getOrNull())
        val first = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$path/s1/e01.pack")).getOrNull())
        val step = Vm.run(first, World.start(title, first))
        val initial = step.emits.filterIsInstance<Emit.ItemAdded>().first()
        val source = DirectorNotices(title)
        VirtualDirector({ scope, clock -> RevealLoop(scope, title, first, clock) }, { it.state }).use { time ->
            val loop = time.director
            loop.onStep(step)
            time.advanceUntilIdle()
            val state = loop.state.value
            check(state.mode == DirectorMode.WAITING_FOCUS && state.locked && state.revealed == 0)
            val view = RevealedWorld(step.world, state.revealed)
            val selection = source.select(state, source.prefix(view))
            check(selection.badges.threads.values.sum() == 0)
            val opening = checkNotNull(state.opening(view, selection))
            check(opening.screen.clock == "06:00" && opening.rows.size == 1)
            val row = opening.rows.single().newest
            check(row.context == NoticeTarget.Open(initial.context))
            time.advance(60_000L)
            check(loop.state.value.revealed == 0 && loop.state.value.notices == state.notices)
            var opened = false
            loop.tapLock(row.context, { opened = initial.context == it }, { error("unexpected dismissal") })
            time.advanceUntilIdle()
            check(opened && loop.state.value.focus == initial.context && !loop.state.value.locked)
            check(loop.state.value.revealed > 0)
        }
    }
}
