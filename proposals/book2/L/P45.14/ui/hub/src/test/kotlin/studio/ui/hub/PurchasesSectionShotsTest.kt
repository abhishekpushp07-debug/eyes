package studio.ui.hub

import java.nio.file.Files
import studio.services.core.pay.*
import studio.ui.hub.pay.OwnedPass
import studio.ui.hub.pay.PurchasesSection

/** Independent source states for the two settings shots. Rendering and approved goldens remain open. */
internal class PurchasesSectionShots {
    val nothingOwned: PurchasesSection
    val onePassOwned: PurchasesSection

    init {
        val file = Files.createTempFile("purchases-section-", ".bin")
        try {
            val pass = ProductId("sample")
            val proof = EntitlementSource.Purchase("fixture", "synthetic")
            val names = mapOf(pass to OwnedPass("Sample title", "Season pass"))
            val access = mapOf(TitleId("sample") to mapOf(2 to setOf(pass)))
            val disk = EntitlementStore(file, access) { id, input -> id == pass && input == proof }
            nothingOwned = PurchasesSection(names, disk.read())
            check(disk.record(pass, proof))
            onePassOwned = PurchasesSection(names, disk.read())
        } finally {
            Files.deleteIfExists(file)
        }
    }
}
