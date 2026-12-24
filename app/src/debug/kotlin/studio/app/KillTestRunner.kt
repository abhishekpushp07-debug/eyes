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
import studio.app.debug.RobotPolicy
import studio.app.debug.WorldProbe
import studio.engine.director.DirectorMode
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.SaveHealth
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.EpisodeKey
import studio.engine.world.World
import studio.kernel.AppDispatchers
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.kernel.WallClock
import studio.platform.AndroidFileSpace
import studio.platform.AssetPackSource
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
        if (round < START || !token.matches(RUN_ID)) {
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
                withTimeout(TIMEOUT_MS) { runRound(round) }
            } catch (failure: Exception) {
                Log.e(TAG, "$token FAIL $round ${failure.javaClass.simpleName}")
            }
        }
    }

    private suspend fun runRound(round: Int) {
        val disk = TestContext(activity.applicationContext)
        val store = AtomicStore(AndroidFileSpace(disk, fixture))
        val dispatchers = AppDispatchers(worker, worker, worker)
        val source = AssetPackSource(activity.applicationContext, dispatchers, release = false)
        val loader = Loader(scope, source, { store }, DeviceClock, worker, dispatcher = worker, debug = true)
        val fresh = intent.getBooleanExtra("fresh", false)
        if (fresh) store.clear() else check(store.exists())
        val title = checkNotNull(source.title(fixture).getOrNull())
        val pack = checkNotNull(source.episode(EpisodeKey(fixture, SeasonId("s1"), FIRST)).getOrNull())
        val robot = WorldProbe(pack, Vm.run(pack, World.start(title, pack)))
        val session = checkNotNull(loader.open(fixture).getOrNull())
        robot.playUntilKilled(session, fresh) { event, count, hash, seq ->
            Log.i(TAG, "$token $event $round $count $hash $seq ${DeviceClock.monotonicMs()}")
        }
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
        const val TIMEOUT_MS = 20_000L
        val RUN_ID = Regex("[0-9-]+")
    }
}

/** Replay the deterministic prefix independently. The actor and observer share one serial dispatcher. */
internal suspend fun WorldProbe.playUntilKilled(
    session: TitleSession,
    fresh: Boolean,
    log: (String, Int, String, Int) -> Unit,
) {
    var frame = session.state.value
    var submitted = frame.committedInputs
    repeat(submitted) { advanceRobot() }
    var event = if (fresh) "BEFORE" else "AFTER"
    while (frame.status == SessionStatus.PLAYING) {
        check(frame.lastRejection == null && frame.saveHealth == SaveHealth.OK)
        val count = frame.committedInputs
        val hash = checkNotNull(session.debugHash())
        val seq = frame.director.revealed
        log(event, count, hash, seq)
        event = "BEFORE"
        if (count == submitted) {
            check(WorldHash.of(step.world) == hash)
            val action = frame.action(step.world.seq)
            if (action != null) {
                session.intent(action)
            } else if (frame.director.mode == DirectorMode.IDLE && seq == step.world.seq) {
                val play = advanceRobot()
                submitted++
                // A kill can fall between installing the new file and publishing its acknowledgement.
                log("NEXT", submitted, WorldHash.of(step.world), seq)
                session.intent(play)
            }
        }
        frame = session.state.first { it !== frame }
    }
    check(frame.status == SessionStatus.EPISODE_ENDED)
    log("ENDED", frame.committedInputs, checkNotNull(session.debugHash()), frame.director.revealed)
}

private fun WorldProbe.advanceRobot(): Intent.Play {
    val input = checkNotNull(next(RobotPolicy.RIGHT, SEED))
    check(accept(input))
    return Intent.Play(input)
}

private fun SessionState.action(seq: Int): Intent? {
    val notice = director.notices.lastOrNull()
    return when {
        director.gate != null -> Intent.ClearGate
        director.locked && (notice != null || director.mode == DirectorMode.IDLE) -> Intent.Unlock(notice)
        director.mode == DirectorMode.WAITING_FOCUS -> Intent.Focus(checkNotNull(notice).context)
        director.mode == DirectorMode.IDLE && director.revealed < seq -> error("Incomplete reveal")
        else -> null
    }
}

private const val SEED = 0L
