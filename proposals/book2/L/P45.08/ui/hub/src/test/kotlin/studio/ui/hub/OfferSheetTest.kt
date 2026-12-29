package studio.ui.hub

import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import studio.services.core.fake.FakeStore
import studio.services.core.pay.*
import studio.ui.hub.pay.OfferSheet
import studio.ui.hub.pay.OfferSheet.Surface

object OfferSheetTest {
    @JvmStatic
    fun main(args: Array<String>) = runBlocking {
        val pass = ProductId("alpha")
        val other = ProductId("beta")
        val words = OfferSheet.Words("now", "later", "dates", "once", "single", "restore", "buy")
        val date = LocalDate.of(2100, 2, 1)
        val sheet = OfferSheet(
            words,
            mapOf(4 to setOf(pass, other), 3 to setOf(other), 2 to setOf(pass), 1 to emptySet(),
                5 to setOf(pass), 6 to setOf(pass), 7 to setOf(other)),
            setOf(4, 1, 2, 3),
            mapOf(6 to date, 5 to null, 7 to null, 4 to null, 8 to null),
        )
        val row = ProductDetails(pass, "A", "\u200f  STORE\u202fFORMAT  ")
        val store = FakeStore(listOf(row))
        fun open() = checkNotNull(sheet.pressPassRow(Surface.TitlePage, 2, pass))
        fun disabled() = check(checkNotNull(sheet.visible).let { it.price == null && !it.buyEnabled })

        for (surface in listOf(Surface.Phone, Surface.Other)) {
            check(sheet.pressPassRow(surface, 2, pass) == null)
        }
        for (episode in listOf(1, 3, 5, 8)) check(sheet.pressPassRow(Surface.TitlePage, episode, pass) == null)
        check(sheet.visible == null)
        val first = open()
        check(sheet.words == words && first.product == pass)
        check(first.available == listOf(2, 4))
        check(first.planned == mapOf(5 to null, 6 to date) && first.planned.keys.toList() == listOf(5, 6))
        check(sheet.pressPassRow(Surface.TitlePage, 3, other) == null && sheet.visible === first)
        disabled()
        store.failure = StoreFailure.Unavailable
        sheet.details(first, store.details(listOf(pass)))
        disabled()
        store.failure = null
        val details = store.details(listOf(pass))
        sheet.details(checkNotNull(sheet.visible), details)
        disabled()
        sheet.dismiss()
        val invalid = listOf(emptyList(), listOf(row.copy(id = other)), listOf(row, row),
            listOf(row, row.copy(id = other)), listOf(row.copy(formattedPrice = " ")))
        for (bad in invalid) {
            sheet.details(open(), StoreResult.Value(bad))
            disabled()
            sheet.dismiss()
        }
        val closed = open()
        sheet.dismiss()
        sheet.details(closed, details)
        check(sheet.visible == null)
        val fresh = open()
        sheet.details(closed, details)
        disabled()
        sheet.details(fresh, details)
        val shown = checkNotNull(sheet.visible)
        check(shown.buyEnabled && shown.price == row.formattedPrice)
        val failure = StoreResult.Failure(StoreFailure.Unavailable)
        sheet.details(fresh, failure)
        sheet.details(shown, StoreResult.Value(listOf(row.copy(formattedPrice = "replacement"))))
        check(sheet.visible === shown && shown.price === row.formattedPrice)
        sheet.dismiss()
        val losses = StoreFailure.entries.map { StoreResult.Failure(it) } + invalid.map { StoreResult.Value(it) }
        for (loss in losses) {
            val opening = open()
            sheet.details(opening, details)
            val priced = checkNotNull(sheet.visible)
            check(priced.buyEnabled)
            sheet.details(shown, loss)
            check(sheet.visible === priced)
            sheet.details(priced, loss)
            disabled()
            val withdrawn = checkNotNull(sheet.visible)
            check(withdrawn.available == priced.available && withdrawn.planned == priced.planned)
            for (stale in listOf(opening, priced, withdrawn)) {
                sheet.details(stale, details)
                check(sheet.visible === withdrawn && !withdrawn.buyEnabled)
            }
            sheet.dismiss()
        }
        println("OK OfferSheetTest: coverage, entry, one sheet, unavailable, 5 invalid replies, stale, exact format")
        println("OK OfferSheetTest: stale failures, direct replacement blocked, ${losses.size} withdrawals and retries")
    }
}
