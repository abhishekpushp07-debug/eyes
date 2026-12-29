package studio.services.core

import studio.services.core.consent.*
import studio.services.core.consent.Purpose.Usage
import studio.services.core.telemetry.*

object ChoiceSharesTest {
    @JvmStatic
    fun main(args: Array<String>) {
        val consent = AppConsentStore(ConsentSettings(), { 1 }, { 12 }) {}
        val base = ShareWindow(TitleId.SampleA, 2, 1, 12, true, true, true, true, false)
        var page = base
        val own = DecisionMade(base.title, 1, 1, 1)
        val fixture = """{"title":"SampleA","titleVersion":2,"episode":1,"decisions":{"1":[40,60,0]}}"""
        var document: String? = fixture
        val paths = mutableListOf<String>()
        val shares = ChoiceShares(consent, { page }) { paths.add(it); document }
        check(shares.percentage(own) == null)
        consent.decline(Usage)
        check(shares.percentage(own) == null)
        consent.grant(Usage, true)
        for (blocked in listOf(base.copy(titlePage = false), base.copy(finished = false), base.copy(enabled = false),
            base.copy(online = false), base.copy(deletionPending = true), base.copy(episode = 2))) {
            page = blocked
            check(shares.percentage(own) == null)
        }
        check(paths.isEmpty())
        page = base
        check(shares.percentage(own) == 60)
        check(shares.percentage(own.copy(option = 2)) == 0)
        check(shares.percentage(own.copy(option = 3)) == null)
        check(shares.percentage(own.copy(ordinal = 2)) == null)
        check(paths == listOf("/shares/SampleA/2/1.json"))
        consent.decline(Usage)
        check(shares.percentage(own) == null)
        consent.grant(Usage, true)
        page = base.copy(episode = 2)
        check(shares.percentage(own.copy(episode = 2)) == null && paths.size == 2)
        page = base.copy(day = 13)
        document = null
        repeat(2) { check(shares.percentage(own) == null) }
        check(paths.size == 3)
        page = base
        check(shares.percentage(own) == null && paths.size == 3)
        for (bad in listOf("abc", " ".repeat(32769), fixture.replace("SampleA", "SampleB"),
            fixture.replace("Version\":2", "Version\":3"), fixture.replace("60", "61"), fixture.replace("60", "105"),
            fixture.replace("60", "060"), fixture.replace("60", "-5"), fixture.replace("60", "\"60\""),
            fixture.replace("[40,60,0]", "[50,50],\"1\":[30,70]"), fixture.replace("]}}", "]},\"extra\":0}"))) {
            check(ChoiceShares(consent, { page }) { bad }.percentage(own) == null)
        }
        check(ChoiceShares(consent, { page }) { consent.decline(Usage); fixture }.percentage(own) == null)
        println("ChoiceSharesTest PASS own slot, 3 path-only attempts, eligibility, withdrawal, 11 invalid replies")
    }
}
