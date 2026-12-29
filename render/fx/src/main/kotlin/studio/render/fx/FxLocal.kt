package studio.render.fx

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalContext
import studio.render.fx.governor.Allowance
import studio.ui.kit.Studio
import studio.ui.kit.effects.LocalDeviceTier

public val LocalFxAllowance: ProvidableCompositionLocal<Int> = compositionLocalOf { Allowance.MAX }

public fun Modifier.fx(
    id: String,
    params: FxParams,
): Modifier =
    composed {
        val state = conditions()
        val assets = LocalContext.current.applicationContext.assets
        remember(id, params, state, assets) { registry(assets).modifier(id, params, state) }
    }

/** Whether [Effects.RELIEF] draws here. Where it does not, show the still of the lamp's nearest stop. */
@Composable
public fun reliefRuns(): Boolean {
    val state = conditions()
    val assets = LocalContext.current.applicationContext.assets
    return remember(state, assets) { registry(assets).lights(state) }
}

@Composable
private fun conditions() =
    Conditions(Build.VERSION.SDK_INT, LocalDeviceTier.current, LocalFxAllowance.current, Studio.reduceMotion)
