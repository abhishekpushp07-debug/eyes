package studio.services.core.delivery

import kotlinx.coroutines.flow.StateFlow

/** Local P43.01 substitute for synthetic fixtures only. Each versioned unit is one file. */
data class UnitId(val title: String, val file: String, val version: String, val chapter: Int = 1) {
    init { require(chapter > 0 && title.isNotBlank() && file.isNotBlank() && version.isNotBlank()) }
}

interface PackDelivery {
    fun state(unit: UnitId): StateFlow<DeliveryState>
    suspend fun fetch(unit: UnitId, allowMetered: Boolean)
    fun cancel(unit: UnitId)
    suspend fun remove(unit: UnitId)
}
