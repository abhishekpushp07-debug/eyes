package studio.ui.hub

import java.math.BigDecimal
import org.junit.Test
import studio.services.core.access.*
import studio.services.core.delivery.UnitId
import studio.ui.hub.delivery.*
import studio.ui.hub.live.*

class DeliveryA11yTest {
    private val id = UnitId("demo", "picture", "1", 2)
    private var current: Offer? = null
    private val sent = mutableListOf<DeliveryAction>()
    private val words = object : DeliveryLexicon {
        override fun message(text: DeliveryText, megabytes: BigDecimal?) = text.name +
            (megabytes?.let { " ${it.stripTrailingZeros().toPlainString()} megabytes" } ?: "")
        override fun button(action: DeliveryAction) = action.name
    }
    private val row = DeliveryRow({ current }, words) { offer, action ->
        check(offer === current)
        sent += action
    }
    private fun reader() = DeliverySemantics(row, { "$it percent" }) { text, action ->
        "Download failed. $text. $action"
    }

    private fun select(answer: EpisodeAccess) {
        val visit = Visit(id.title, Surface.TitlePage, 1, answer, null, NotificationPermission.Disabled)
        current = Offer(visit, id, 2_500_000)
    }

    @Test fun sevenStatesExposeExactSizeAndOnlyTheirOwnAction() {
        val reader = reader()
        val states = listOf(
            Triple(NeedsDownload(2_500_000), "Missing 2.5 megabytes", DeliveryAction.Fetch),
            Triple(Downloading(.2f), "InProgress", DeliveryAction.Cancel),
            Triple(WaitingForWifi, "Wifi 2.5 megabytes", DeliveryAction.MobileOnce),
            Triple(NeedsConfirmation, "Confirm 2.5 megabytes", DeliveryAction.Confirm),
            Triple(StorageFull(1), "Space 0.000001 megabytes", DeliveryAction.ManageStorage),
            Triple(NotReleased, "Unreleased", null),
            Triple(NeedsAppUpdate, "Update", DeliveryAction.OpenStore),
        )
        for ((answer, description, action) in states) {
            select(answer)
            val node = checkNotNull(reader.read(false))
            check(node.description == description && node.label == action?.name)
            if (action == null) check(node.click == null) else {
                val click = checkNotNull(node.click)
                check(click() && !click() && sent.single() == action)
                sent.clear()
            }
        }
    }

    @Test fun progressSpeaksAtMostFiveTimesAndOnlyLatestCancelWorks() {
        val reader = reader()
        select(Downloading(0f))
        val start = checkNotNull(reader.read(false))
        val stale = checkNotNull(start.click)
        val spoken = mutableListOf(checkNotNull(start.announcement))
        for (value in 0..100) {
            select(Downloading(value / 100f))
            repeat(2) {
                val node = checkNotNull(reader.read(false))
                check(node.click != null)
                node.announcement?.let(spoken::add)
            }
            check(spoken.size == value / 25 + 1)
        }
        select(Downloading(.3f))
        val latest = checkNotNull(reader.read(false))
        val cancel = checkNotNull(latest.click)
        check(latest.announcement == null)
        check(spoken == listOf("0 percent", "25 percent", "50 percent", "75 percent", "100 percent"))
        check(!stale() && cancel() && sent.single() == DeliveryAction.Cancel)
    }

    @Test fun failureSpeaksItsActionOncePerAttemptAndRequiresFreshPress() {
        repeat(2) {
            val reader = reader()
            select(NeedsDownload(2_500_000))
            val initial = checkNotNull(reader.read(false))
            val old = checkNotNull(initial.click)
            check(initial.announcement == null)
            val spoken = List(3) {
                select(NeedsDownload(2_500_000))
                reader.read(true)?.announcement
            }.filterNotNull()
            check(spoken == listOf("Download failed. Missing 2.5 megabytes. Fetch"))
            check(!old() && sent.isEmpty())
            check(reader.read(true)?.click?.invoke() == true)
            check(sent.single() == DeliveryAction.Fetch)
            sent.clear()
        }
    }
}
