package studio.ui.settings

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf

/** A line that another part of the app adds to the settings. It is drawn like the lines above it. */
@Immutable
public data class SettingsRow(
    val name: String,
    val explanation: String,
    val value: String,
    val onTap: () -> Unit,
)

/** Add to what is there: `LocalSettingsRows provides LocalSettingsRows.current.adding(row)`. */
public val LocalSettingsRows: ProvidableCompositionLocal<PersistentList<SettingsRow>> =
    compositionLocalOf { persistentListOf() }
