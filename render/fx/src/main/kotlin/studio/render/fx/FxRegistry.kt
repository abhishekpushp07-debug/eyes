package studio.render.fx

import android.content.res.AssetManager
import android.graphics.LinearGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.util.Log
import androidx.compose.ui.Modifier
import studio.render.fx.depth.Parallax
import studio.render.fx.fault.Glitch
import studio.render.fx.fault.Shake
import studio.render.fx.governor.Allowance
import studio.render.fx.grade.GradeParams
import studio.render.fx.grade.TensionGrade
import studio.render.fx.relief.RELIEF_SOURCE
import studio.render.fx.relief.Relief
import studio.ui.kit.effects.DeviceTier
import java.io.IOException

/** Compilation and all uniform updates are confined to the UI thread. No activity is retained. */
internal class ShaderCache<T : Any>(
    private val compile: (String) -> T,
    private val failure: (String) -> Unit,
) {
    private val loaded = mutableMapOf<String, T?>()

    fun get(source: String): T? {
        if (source !in loaded) {
            val shader =
                try {
                    compile(source)
                } catch (_: IllegalArgumentException) {
                    null
                } catch (_: IOException) {
                    null
                }
            loaded[source] = shader
            if (shader == null) failure(source)
        }
        return loaded[source]
    }
}

internal class FxRegistry(
    private val shaders: ShaderCache<Shader>,
) {
    private val effects =
        listOf(TensionGrade(shaders), Parallax(shaders), Glitch(shaders), Shake, Relief(shaders)).associateBy(Fx::id)
    val ids: Set<String> get() = effects.keys

    fun form(
        id: String,
        state: Conditions,
    ): Form {
        val effect = effects[id] ?: return Form.NONE
        val allowed = Allowance(state.allowance)
        if (state.reduceMotion && id !in STEADY) return Form.NONE
        if (id == Effects.DEPTH && (!allowed.depth || state.tier == DeviceTier.LOW)) return Form.NONE
        return if (effect.supported(state, allowed)) Form.FULL else Form.FALLBACK
    }

    /** Whether the lamp moves freely. A shader that does not compile is no shader. */
    fun lights(state: Conditions): Boolean =
        form(Effects.RELIEF, state) == Form.FULL && shaders.get(RELIEF_SOURCE) != null

    private fun Fx.supported(
        state: Conditions,
        allowed: Allowance,
    ): Boolean {
        val budget = allowed.shader || (cost != Cost.HEAVY && id != Effects.GRADE)
        return budget && state.api >= minApi && state.tier >= minTier
    }

    fun modifier(
        id: String,
        params: FxParams,
        state: Conditions,
    ): Modifier {
        val effect = effects[id] ?: return Modifier
        val input =
            if (params is GradeParams && (!Allowance(state.allowance).grain || state.reduceMotion)) {
                params.copy(animated = false)
            } else {
                params
            }
        return when (form(id, state)) {
            Form.NONE -> Modifier
            Form.FALLBACK -> effect.fallback(input)
            Form.FULL -> effect.full(input)
        }
    }
}

/** They move nothing by themselves: one stands still, the other follows the finger. */
private val STEADY = setOf(Effects.GRADE, Effects.RELIEF)

/** The process keeps the shader, but not the picture it was last given. */
internal fun RuntimeShader.forget(vararg inputs: String) {
    val empty = LinearGradient(START, START, END, END, CLEAR, CLEAR, Shader.TileMode.CLAMP)
    for (input in inputs) setInputShader(input, empty)
}

private const val START = 0f
private const val END = 1f
private const val CLEAR = 0

private var processRegistry: FxRegistry? = null

internal fun registry(assets: AssetManager): FxRegistry =
    processRegistry ?: FxRegistry(
        ShaderCache<Shader>(
            compile = { name ->
                val source = assets.open(name).bufferedReader().use { it.readText() }
                RuntimeShader(source)
            },
            failure = { Log.w("StudioFx", "Shader unavailable") },
        ),
    ).also { processRegistry = it }
