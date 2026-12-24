package studio.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import studio.engine.session.PackSource
import studio.kernel.AppDispatchers
import studio.platform.AssetPackSource

internal class AppGraph(
    private val context: Context,
) {
    val dispatchers: AppDispatchers by lazy { AppDispatchers(Dispatchers.Main, Dispatchers.Default, Dispatchers.IO) }
    val packs: PackSource by lazy {
        val release = BuildConfig.BUILD_TYPE == "release"
        AssetPackSource(context, dispatchers, release)
    }
}
