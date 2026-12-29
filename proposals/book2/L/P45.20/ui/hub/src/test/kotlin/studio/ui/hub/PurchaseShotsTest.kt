package studio.ui.hub

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.services.core.pay.*
import studio.ui.hub.pay.*
import studio.ui.hub.pay.BuyProgress.Action
import studio.ui.hub.pay.BuyProgress.Row

// Inputs only. The screenshot runner and approved goldens are still required.
internal object PurchaseShots {
    enum class Scene { PassRow, Offer, NoPrice, Pending, Failed, Purchases }
    data class Case(val scene: Scene, val phone: String, val scale: Float, val theme: String, val language: String)

    val cases = buildList {
        for (scene in Scene.entries)
            for ((phone, scale) in listOf("PhoneTall" to 1f, "PhoneSmall" to 1.3f))
                for (theme in listOf("light", "dark"))
                    for (language in listOf("source", "long-pseudo"))
                        add(Case(scene, phone, scale, theme, language))
    }
}

class PurchaseShotPlanTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun sixScenesAcrossEightConfigurations() {
        val cases = PurchaseShots.cases
        check(cases.toSet().size == 48 && cases.size == 48)
        check(cases.groupingBy { it.scene }.eachCount().values.all { it == 8 })
        check(cases.filter { it.phone == "PhoneSmall" && it.scale == 1.3f }.size == 24)
        check(cases.filter { it.phone == "PhoneTall" && it.scale == 1f }.size == 24)
    }

    @Test fun passRowOffersPendingAndFailureHaveDistinctStates() {
        val reply = StoreResult.Value(listOf(details))
        val progress = BuyProgress(pass, "Confirming") { "Could not reach store" }
        check(progress.row == Row(Action.Offer))
        val unavailable = sheetWith(StoreResult.Failure(StoreFailure.Unavailable))
        val disabled = checkNotNull(unavailable.visible)
        check(disabled.price == null && progress.pressBuy(unavailable, disabled) == null)
        unavailable.dismiss()
        val offer = sheetWith(reply)
        val shown = checkNotNull(offer.visible)
        check(shown.price == details.formattedPrice)
        val first = checkNotNull(progress.pressBuy(offer, shown))
        progress.update(first, BuyState.Failed(StoreFailure.Unavailable))
        check(progress.row == Row(Action.Retry, "Could not reach store"))
        val fresh = sheetWith(reply)
        val retry = checkNotNull(progress.pressBuy(fresh, checkNotNull(fresh.visible)))
        progress.update(retry, BuyState.Pending)
        check(progress.row == Row(Action.None, "Confirming"))
    }

    @Test fun purchasesSectionShowsNamedPassAndServiceActionsOnly() {
        val proof = EntitlementSource.Purchase("fixture", "synthetic")
        val disk = EntitlementStore(temporary.newFile().toPath(), mapOf(TitleId("sample") to coverage)) { id, input ->
            id == pass && input == proof
        }
        val name = OwnedPass("Sample title", details.name)
        val section = PurchasesSection(mapOf(pass to name), disk.read())
        check(section.rows.isEmpty())
        check(disk.record(pass, proof))
        section.ownership(disk.read())
        check(section.rows == listOf(name))
        check(section.actions.toList() == listOf(PurchasesAction.Restore, PurchasesAction.OrderHistoryAndRefunds))
        check(section.help.size == 3)
    }
}
