package studio.app

import android.hardware.SensorManager
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLog
import studio.app.cues.resolveCue
import studio.engine.session.SessionStatus
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

internal class SliceSignals(
    private val player: SlicePlayer,
) {
    private val cues = sortedMapOf<String, Int>()
    private val curve = mutableListOf<Double>()
    private var high = SILENCE

    fun observe() {
        val host = player.host
        // Subscribe on the route change itself. The cue stream does not replay the first resumed frame.
        host.scope.launch(Dispatchers.Unconfined) {
            val session =
                host.state
                    .filterIsInstance<RootState.InTitle>()
                    .first()
                    .session
            val listener =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    session.cues.collect { cue -> cues[cue.id] = cues.getOrDefault(cue.id, INITIAL_COUNT).inc() }
                }
            session.state.takeWhile { it.status != SessionStatus.CLOSED }.collect { state ->
                val strength = state.director.tension?.level
                if (strength != null && strength != curve.lastOrNull()) curve.add(strength)
                high = maxOf(high, host.tension.level.floatValue)
            }
            listener.cancel()
        }
    }

    fun verify(
        route: SliceRoute,
        plan: SliceTwin,
    ) {
        check(cues.isNotEmpty() && cues.keys.all { resolveCue(it, true) != null && resolveCue(it, false) != null })
        val expected =
            plan.pack.direction
                .filterKeys { it.startsWith("stage.") }
                .entries
                .sortedBy {
                    it.key
                        .substringAfter(
                            '.',
                        ).toInt()
                }.mapNotNull { it.value["tension"]?.jsonPrimitive?.doubleOrNull }
        check(expected.isNotEmpty() && expected == curve) { "Tension did not follow the bound curve" }
        check(high > SILENCE && player.host.tension.level.floatValue == SILENCE && player.host.tensionGain == SILENCE)
        check(ShadowDialog.getLatestDialog()?.isShowing != true)
        val sensors = checkNotNull(player.activity.getSystemService(SensorManager::class.java))
        check(shadowOf(sensors).listeners.isEmpty())
        check(!player.root.hasSurface())
        plan.pack.checkLogs()
        val actions = plan.inputs.groupingBy { it.javaClass.simpleName }.eachCount()
        System.out.appendLine("$route cues=$cues inputs=$actions stages=${curve.size}")
    }
}

private fun EpisodePack.checkLogs() {
    val protected =
        buildList {
            addAll(interactions.map { it.prompt })
            addAll(interactions.flatMap { it.options }.map { it.label })
            addAll(ops.filterIsInstance<Op.Narrate>().flatMap { it.beats })
            ops.filterIsInstance<Op.Say>().forEach {
                when (val body = it.body) {
                    is Body.Text -> {
                        add(body.text)
                    }

                    is Body.Doc -> {
                        add(body.name)
                    }

                    is Body.Forward -> {
                        add(body.what)
                    }

                    is Body.Media -> {
                        add(body.caption)
                        body.transcript?.let(::add)
                    }
                }
            }
        }.filter { it.length >= MINIMUM_LINE }
    check(protected.isNotEmpty())
    check(
        ShadowLog.getLogs().none { log ->
            log.msg == "Unresolved cue" || protected.any { it in log.msg }
        },
    ) { "Unresolved cue or private text in platform log" }
}

private const val MINIMUM_LINE = 8

private const val SILENCE = 0f
private const val INITIAL_COUNT = 0

private fun View.hasSurface(): Boolean =
    this is SurfaceView || this is TextureView ||
        (this is ViewGroup && (INITIAL_COUNT until childCount).any { getChildAt(it).hasSurface() })
