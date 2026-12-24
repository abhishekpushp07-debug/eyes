package studio.surfaces.compare

import androidx.compose.runtime.Immutable

@Immutable
internal data class DetailRow(
    val field: String,
    val left: String?,
    val right: String?,
)
