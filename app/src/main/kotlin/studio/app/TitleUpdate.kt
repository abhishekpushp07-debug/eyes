package studio.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

internal fun Context.showUpdate(): Boolean {
    val store = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
    val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
    return tryOpen(store) || tryOpen(details)
}

internal fun Context.handleBootFailure(
    message: String?,
    retry: () -> Unit,
): String? =
    when (message) {
        BootResult.Failure.NeedsNewerApp.message -> {
            if (showUpdate()) null else "Check for updates in your app store."
        }

        BootResult.Failure.Storage.message -> {
            if (tryOpen(
                    Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
                )
            ) {
                null
            } else {
                "Check storage in your phone’s settings."
            }
        }

        else -> {
            retry()
            null
        }
    }

private fun Context.tryOpen(intent: Intent): Boolean =
    try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
