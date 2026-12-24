package studio.render.fx

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import studio.render.fx.governor.Allowance
import studio.ui.kit.Studio
import studio.ui.kit.effects.LocalDeviceTier

public val LocalFxAllowance: ProvidableCompositionLocal<Int> = compositionLocalOf { Allowance.MAX }

@Composable
public fun Modifier.fx(
    id: String,
    params: FxParams,
): Modifier {
    val tier = LocalDeviceTier.current
    val allowance = LocalFxAllowance.current
    val reduced = Studio.reduceMotion
    val assets = LocalContext.current.applicationContext.assets
    return then(
        remember(id, params, tier, allowance, reduced) {
            val conditions = Conditions(Build.VERSION.SDK_INT, tier, allowance, reduced)
            registry(assets).modifier(id, params, conditions)
        },
    )
}
