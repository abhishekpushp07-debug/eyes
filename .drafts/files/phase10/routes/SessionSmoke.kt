package studio.engine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import studio.engine.director.*
import studio.engine.save.AtomicStore
import studio.engine.session.*
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.kernel.*
import studio.script.model.ir.*
import studio.script.model.pack.TitlePack
import studio.testkit.FakeWallClock
import java.io.InputStream
private const val START=0
internal class SessionSmoke {
 @Test fun compare()=runTest {
    val (title, pack) = sample()
    val fixture = TitleId("mini")
    val source = object : PackSource {
        override suspend fun titles() = listOf(fixture)
        override suspend fun title(id:TitleId):Outcome<TitlePack> = Outcome.Ok(title)
        override suspend fun episode(key:EpisodeKey):Outcome<EpisodePack> = Outcome.Ok(pack)
        override fun openAsset(title:TitleId, asset:AssetId):Outcome<InputStream> = error("unused")
    }
    val worker = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
    val store = AtomicStore(MemoryFileSpace())
    val loader = Loader(this, source, { store }, FakeWallClock(), worker, dispatcher=worker, debug=true)
    for (inputs in 1..5){
        store.clear()
        val first = checkNotNull(loader.open(fixture).getOrNull())
        play(first,pack,inputs)
        val hash=checkNotNull(first.debugHash())
        val seq=first.state.value.director.revealed
        first.intent(Intent.Close)
        first.state.first{it.status==SessionStatus.CLOSED}
        val next=checkNotNull(loader.open(fixture).getOrNull())
        assertEquals(hash,next.debugHash())
        assertEquals(seq,next.state.value.director.revealed)
        println("$inputs inputs reached $seq")
        next.intent(Intent.Close)
        next.state.first{it.status==SessionStatus.CLOSED}
    }
 }
    private suspend fun play(
        session: TitleSession,
        pack: EpisodePack,
        inputs: Int,
    ) {
        session.intent(Intent.SetPace(Pace.INSTANT))
        check(session.flush())
        var submitted = START
        while (submitted < inputs) {
            val state = session.state.value
            check(state.status == SessionStatus.PLAYING)
            val action = next(state, pack)
            session.intent(action)
            check(session.flush())
            check(session.state.value.lastRejection == null)
            if (action is Intent.Play) submitted++
        }
        session.intent(Intent.Pause)
        check(session.flush())
        session.state.first { it.committedInputs == inputs }
    }

    private fun next(
        state: SessionState,
        pack: EpisodePack,
    ): Intent {
        val screen = state.director
        val notice = screen.notices.lastOrNull()
        if (screen.locked) return Intent.Unlock(notice)
        if (screen.mode == DirectorMode.WAITING_FOCUS) return Intent.Focus(checkNotNull(notice).context)
        check(screen.mode == DirectorMode.IDLE)
        state.view.offers.keys
            .firstOrNull()
            ?.let { return Intent.Play(Input.PinIt(it)) }
        if (screen.ready != null) return Intent.Play(Input.Send)
        val index = checkNotNull(state.interaction).index
        val choice = pack.interactions[index].options.indexOfFirst { it.result == ChoiceResult.RIGHT }
        return Intent.Play(Input.Choose(index, choice))
    }

}
