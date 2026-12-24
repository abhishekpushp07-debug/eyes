package studio.app

import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.kernel.AppDispatchers
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.kernel.WallClock
import studio.platform.AndroidFileSpace
import studio.platform.AssetPackSource
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import java.io.File

/** Debug APK only. The shell exercises a private mini slot outside the player's save and backup directories. */
internal class KillTestRunner(
    private val activity: StudioActivity,
) {
    private val worker = Dispatchers.IO.limitedParallelism(FIRST)
    private val scope = CoroutineScope(activity.lifecycleScope.coroutineContext + worker)
    private val fixture = TitleId("mini")
    private val intent = activity.intent
    private val token = intent.getStringExtra("run").orEmpty()

    fun start() {
        val round = intent.getIntExtra("round", INVALID)
        val inputs = intent.getIntExtra("inputs", INVALID)
        if (round !in START..ROUNDS || inputs !in FIRST..MAX_INPUTS || !token.matches(RUN_ID)) {
            activity.finish()
            return
        }
        scope.launch {
            try {
                // Only the device test shell can place the matching ticket in app-private storage.
                val marker = File(activity.noBackupFilesDir, "kill-run")
                if (!marker.isFile || marker.readText().trim() != token) {
                    activity.runOnUiThread { activity.finish() }
                    return@launch
                }
                withTimeout(TIMEOUT_MS) { runRound(round, inputs) }
            } catch (failure: Exception) {
                Log.e(TAG, "$token FAIL $round ${failure.javaClass.simpleName}")
            }
        }
    }

    private suspend fun runRound(
        round: Int,
        inputs: Int,
    ) {
        val disk = TestContext(activity.applicationContext)
        val store = AtomicStore(AndroidFileSpace(disk, fixture))
        val dispatchers = AppDispatchers(worker, worker, worker)
        val source = AssetPackSource(activity.applicationContext, dispatchers, release = false)
        val loader = Loader(scope, source, { store }, DeviceClock, worker, dispatcher = worker, debug = true)
        if (round > START) {
            check(store.exists())
            val restored = checkNotNull(loader.open(fixture).getOrNull())
            log("AFTER", round, restored)
            restored.intent(Intent.Close)
            restored.state.first { it.status == SessionStatus.CLOSED }
        }
        if (round == ROUNDS) {
            activity.runOnUiThread { activity.finish() }
            return
        }
        store.clear()
        val episode = EpisodeKey(fixture, SeasonId("s1"), FIRST)
        val pack = checkNotNull(source.episode(episode).getOrNull())
        val session = checkNotNull(loader.open(fixture).getOrNull())
        play(session, pack, inputs)
        log("BEFORE", round.inc(), session)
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

    private fun log(
        event: String,
        round: Int,
        session: TitleSession,
    ) {
        val hash = checkNotNull(session.debugHash())
        val seq = session.state.value.director.revealed
        Log.i(TAG, "$token $event $round $hash $seq")
    }

    private class TestContext(
        base: Context,
    ) : ContextWrapper(base) {
        override fun getFilesDir(): File = File(noBackupFilesDir, "kill-test")
    }

    private object DeviceClock : WallClock {
        override fun epochMs(): Long = System.currentTimeMillis()

        override fun monotonicMs(): Long = SystemClock.elapsedRealtime()
    }

    private companion object {
        const val TAG = "StudioKill"
        const val INVALID = -1
        const val START = 0
        const val FIRST = 1
        const val MAX_INPUTS = 5
        const val ROUNDS = 20
        const val TIMEOUT_MS = 20_000L
        val RUN_ID = Regex("[0-9-]+")
    }
}
