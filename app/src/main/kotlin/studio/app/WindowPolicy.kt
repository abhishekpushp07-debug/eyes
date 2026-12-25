package studio.app

import android.content.pm.ActivityInfo
import android.content.res.Configuration

private const val EXPANDED_WIDTH = 600

/** A free-form window belongs to the user, even if it briefly gets narrower than a phone. */
internal fun StudioActivity.updateWindow(configuration: Configuration) {
    val flexible = isInMultiWindowMode || configuration.smallestScreenWidthDp >= EXPANDED_WIDTH
    val target =
        if (flexible) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    if (requestedOrientation != target) requestedOrientation = target
}
