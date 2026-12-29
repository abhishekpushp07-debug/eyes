package studio.script.model

import kotlinx.serialization.Serializable

@Serializable
public data class DateForms(
    val months: Map<String, Int>,
    val separators: List<String>,
    val dayMarkers: List<String>,
)
