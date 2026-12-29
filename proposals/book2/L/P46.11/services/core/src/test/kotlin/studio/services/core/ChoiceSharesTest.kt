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
        check(shares.percentage(own) == null && paths.size == 1)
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
        consent.grant(Usage, true)
        nestedDays(consent, base, own, fixture)
        replacedGrants(consent, base, own, fixture)
        println("ChoiceSharesTest PASS 3 baseline paths, 11 invalid replies, 3 day races, 2 grant replacements")
    }

    private fun nestedDays(consent: ConsentStore, base: ShareWindow, own: DecisionMade, document: String) {
        val tomorrow = base.copy(day = base.day + 1)
        var page = base
        var calls = 0
        lateinit var client: ChoiceShares
        client = ChoiceShares(consent, { page }) {
            check(it == "/shares/SampleA/2/1.json")
            when (++calls) {
                1 -> {
                    check(client.percentage(own) == null)
                    page = tomorrow
                    check(client.percentage(own) == 40)
                    page = base
                    document
                }
                2 -> document.replace("[40,60,0]", "[60,40,0]")
                else -> error("daily budget exceeded")
            }
        }
        check(client.percentage(own) == null)
        check(client.percentage(own) == null)
        page = tomorrow
        check(client.percentage(own) == 40 && calls == 2)

        for (missing in listOf(false, true)) {
            page = base
            calls = 0
            client = ChoiceShares(consent, { page }) {
                check(++calls == 1)
                page = tomorrow.copy(online = false)
                if (missing) null else {
                    check(client.percentage(own) == null)
                    page = base
                    document
                }
            }
            check(client.percentage(own) == null)
            page = base
            check(client.percentage(own) == null && calls == 1)
        }
    }

    private fun replacedGrants(consent: ConsentStore, base: ShareWindow, own: DecisionMade, document: String) {
        var current = consent
        val profiles = object : ConsentStore by consent {
            override fun state(purpose: Purpose) = current.state(purpose)
        }
        for (replaceAccount in listOf(false, true)) {
            val grant = current.state(Usage)
            var calls = 0
            lateinit var client: ChoiceShares
            client = ChoiceShares(profiles, { base }) {
                check(++calls == 1)
                if (replaceAccount) current = AppConsentStore(ConsentSettings(), { 1 }, { 12 }) {}
                else current.decline(Usage)
                current.grant(Usage, true)
                check(current.state(Usage) == grant && current.state(Usage) !== grant)
                check(client.percentage(own) == null)
                document
            }
            check(client.percentage(own) == null)
            check(client.percentage(own) == null && calls == 1)
        }
    }
}
