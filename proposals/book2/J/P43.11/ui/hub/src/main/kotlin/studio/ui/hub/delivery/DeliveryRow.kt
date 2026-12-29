package studio.ui.hub.delivery

import java.math.BigDecimal
import studio.services.core.access.*
import studio.services.core.delivery.UnitId
import studio.ui.hub.live.Surface
import studio.ui.hub.live.Visit

/** The title writer replaces this object on each visit, client, operation or selection change. */
class Offer(val visit: Visit, val unit: UnitId, val remainingBytes: Long)

enum class DeliveryText { Missing, InProgress, Wifi, Confirm, Space, Unreleased, Update }
enum class DeliveryAction { Fetch, Cancel, MobileOnce, Confirm, ManageStorage, OpenStore }

interface DeliveryLexicon {
    fun message(text: DeliveryText, megabytes: BigDecimal?): String
    fun button(action: DeliveryAction): String
}

/** One retained presenter per title page. The writer validates the exact offer before acting. */
class DeliveryRow(
    private val current: () -> Offer?,
    private val words: DeliveryLexicon,
    private val send: (Offer, DeliveryAction) -> Unit,
) {
    class Display internal constructor(
        val message: String,
        val progress: Float?,
        val button: String?,
        internal val action: DeliveryAction?,
    )

    private var reading: Any? = null
    private var owner: Offer? = null
    private var visible: Display? = null

    fun observe(): Display? {
        val token = Any()
        reading = token
        val offer = current()
        if (reading !== token) return null
        if (offer === owner) return visible
        owner = offer
        visible = null
        if (offer == null || offer.remainingBytes < 0) return null
        val visit = offer.visit
        if (visit.surface != Surface.TitlePage || visit.title != offer.unit.title ||
            visit.completedEpisode != offer.unit.chapter - 1) return null

        fun render(text: DeliveryText, action: DeliveryAction?, bytes: Long? = null, progress: Float? = null): Display? {
            val message = words.message(text, bytes?.let { BigDecimal.valueOf(it, 6) })
            val button = action?.let(words::button)
            if (message.isBlank() || button?.isBlank() == true || current() !== offer || owner !== offer) return null
            return Display(message, progress, button, action).also { visible = it }
        }

        return when (val answer = visit.access) {
            is NeedsDownload -> if (answer.bytes == offer.remainingBytes) {
                render(DeliveryText.Missing, DeliveryAction.Fetch, answer.bytes)
            } else null
            is Downloading -> if (answer.fraction in 0f..1f) {
                render(DeliveryText.InProgress, DeliveryAction.Cancel, progress = answer.fraction)
            } else null
            WaitingForWifi -> render(DeliveryText.Wifi, DeliveryAction.MobileOnce, offer.remainingBytes)
            NeedsConfirmation -> render(DeliveryText.Confirm, DeliveryAction.Confirm, offer.remainingBytes)
            is StorageFull -> if (answer.bytesToFree > 0) {
                render(DeliveryText.Space, DeliveryAction.ManageStorage, answer.bytesToFree)
            } else null
            NotReleased -> render(DeliveryText.Unreleased, null)
            NeedsAppUpdate -> render(DeliveryText.Update, DeliveryAction.OpenStore)
            null, EpisodeAccess.Ready, is EpisodeAccess.Unavailable, is EpisodeAccess.Waiting -> null
        }
    }

    fun press(row: Display): Boolean {
        val offer = owner ?: return false
        val action = row.action ?: return false
        if (row !== visible) return false
        visible = null
        if (current() !== offer || owner !== offer) return false
        send(offer, action)
        return true
    }
}
