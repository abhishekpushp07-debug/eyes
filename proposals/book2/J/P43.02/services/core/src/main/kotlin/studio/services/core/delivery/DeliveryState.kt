package studio.services.core.delivery

/** Proposed synthetic reasons until the store and version contracts are available. */
enum class DeliveryFailure { Network, StorageFull, Unavailable, Denied, Integrity, Store }

sealed interface DeliveryState {
    data class NotInstalled(val bytes: Long) : DeliveryState {
        init { require(bytes >= 0) }
    }
    data object Pending : DeliveryState
    data class Downloading(val done: Long, val total: Long) : DeliveryState {
        init { require(done in 0..total) }
    }
    data object WaitingForWifi : DeliveryState
    data object NeedsConfirmation : DeliveryState
    data object Installed : DeliveryState
    data class Failed(val reason: DeliveryFailure) : DeliveryState
}
