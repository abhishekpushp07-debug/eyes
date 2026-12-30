package studio.ui.hub

import java.lang.reflect.Modifier
import kotlinx.coroutines.runBlocking
import org.junit.Test
import studio.ui.hub.account.RestoreOffer
import studio.ui.hub.account.TwoSaves
import studio.ui.hub.account.TwoSaves.Card
import studio.ui.hub.account.TwoSaves.Phone.OtherPhone
import studio.ui.hub.account.TwoSaves.Phone.ThisPhone
import studio.ui.hub.account.TwoSaves.Result
import studio.ui.hub.account.TwoSaves.Review

class TwoSavesTest {
    private val view = TwoSaves()
    private val here = Card(ThisPhone, 2, 0.75f, 440, 1000)
    private val there = Card(OtherPhone, 1, 0.25f, 900, 800)
    private val events = mutableListOf<String>()
    private var slot = 1
    private val remote = 2
    private val copies = mutableListOf<Int>()
    private var consent = true
    private var review = Review.Verified
    private var onReview: (() -> Unit)? = null
    private var onRetain: (() -> Unit)? = null

    private fun offer(local: Card = here, cloud: Card = there) =
        view.present(local, cloud, { consent }, { selected ->
            events += "verify"
            onReview?.invoke()
            if (selected()) review else Review.Refused
        }, { phone ->
            events += "retain"
            copies += if (phone == ThisPhone) slot else remote
            onRetain?.invoke()
        }, {
            events += "install"
            slot = remote
        })

    @Test
    fun cloudRequiresAChoiceAndKeepsLocalBeforeInstalling() = runBlocking {
        val sheet = checkNotNull(offer())
        check(events.isEmpty() && sheet.local == here && sheet.cloud == there)
        check(sheet.choose(OtherPhone) == Result.Installed)
        check(sheet.choose(ThisPhone) == Result.Retired)
        check(events == listOf("verify", "retain", "install") && slot == 2 && copies == listOf(1))
    }

    @Test
    fun closeDoesNothingAndNextVisitCanKeepLocal() = runBlocking {
        val old = checkNotNull(offer())
        old.close()
        check(old.choose(OtherPhone) == Result.Retired && events.isEmpty() && slot == 1 && copies.isEmpty())
        val fresh = checkNotNull(offer())
        old.close()
        check(fresh.choose(ThisPhone) == Result.KeptLocal)
        check(events == listOf("verify", "retain") && slot == 1 && copies == listOf(2))
    }

    @Test
    fun noAutomaticRetryOrSwapOnVerificationFailure() = runBlocking {
        for ((state, expected) in listOf(
            Review.Refused to Result.Refused,
            Review.UpdateRequired to Result.UpdateRequired,
            Review.Pending to Result.Pending,
        )) {
            review = state
            val sheet = checkNotNull(offer())
            check(sheet.choose(OtherPhone) == expected && sheet.choose(OtherPhone) == Result.Retired)
        }
        check(events == List(3) { "verify" } && slot == 1 && copies.isEmpty())
    }

    @Test
    fun replacementAndWithdrawalRetireOldActions() = runBlocking {
        lateinit var fresh: TwoSaves.Sheet
        onReview = { fresh = checkNotNull(offer()) }
        check(checkNotNull(offer()).choose(OtherPhone) == Result.Retired)
        onReview = null
        onRetain = { consent = false }
        check(fresh.choose(OtherPhone) == Result.Retired)
        check(offer() == null && slot == 1 && copies == listOf(1))
        consent = true
        check(fresh.choose(OtherPhone) == Result.Retired)
    }

    @Test
    fun lostObservationCannotBeCaughtAndReusedForEitherChoice() = runBlocking {
        for (phone in TwoSaves.Phone.entries) {
            var reading = true
            val sheet = checkNotNull(view.present(here, there, {
                check(reading) { "signed out" }
                true
            }, { selected ->
                reading = false
                check(runCatching { selected() }.exceptionOrNull()?.message == "signed out")
                reading = true
                Review.Verified
            }, { copies += slot }, { slot = remote }))
            check(sheet.choose(phone) == Result.Retired)
            check(sheet.choose(phone) == Result.Retired && copies.isEmpty() && slot == 1)
        }
    }

    @Test
    fun freshStartAfterSignOutNeedsItsOwnDivergenceChoice() = runBlocking {
        val welcome = RestoreOffer()
        val prior = Any()
        var session: Any? = prior
        fun prompt(owner: Any? = session) = checkNotNull(welcome.present(1, 0.25f, 800, { session === owner }) {
            error("start again must not download")
        })
        val previous = prompt()
        session = null
        check(!previous.startAgain())
        session = Any()
        val fresh = prompt()
        check(!previous.startAgain() && fresh.startAgain() && !fresh.startAgain())
        val sheet = checkNotNull(offer())
        previous.dismiss()
        check(view.present(here, there, { session === prior }, { error("stale lookup") },
            { error("stale retention") }, { error("stale install") }) == null)
        check(events.isEmpty() && copies.isEmpty() && slot == 1)
        check(sheet.choose(OtherPhone) == Result.Installed)
        check(events == listOf("verify", "retain", "install") && copies == listOf(1) && slot == 2)
    }

    @Test
    fun equalLabelsDoNotReplaceTheOriginalSessionClientEditionOrConsent() = runBlocking {
        data class Client(val label: Int)
        val client = Client(1)
        val original = Any()
        for (change in 0..3) {
            var session: Any? = original
            var connected = client
            var edition = 1
            var allowed = true
            val sheet = checkNotNull(view.present(here, there, {
                session === original && connected === client && edition == 1 && allowed
            }, { selected ->
                when (change) {
                    0 -> session = null
                    1 -> connected = client.copy()
                    2 -> edition = 2
                    else -> allowed = false
                }
                check(!selected())
                session = original
                connected = client
                edition = 1
                allowed = true
                Review.Verified
            }, { error("obsolete retention") }, { error("obsolete install") }))
            check(sheet.choose(OtherPhone) == Result.Retired)
        }
    }

    @Test
    fun departureDuringValidationCannotAttachEvenOnAnEmptyPage() {
        check(view.present(here, there, {
            view.leave()
            true
        }, { Review.Verified }, {}, {}) == null)
        check(view.present(here, there, {
            checkNotNull(offer()).close()
            true
        }, { Review.Verified }, {}, {}) == null)
        check(offer() != null && events.isEmpty())
    }

    @Test
    fun uncertainRetentionBlocksFurtherActions() = runBlocking {
        onRetain = { error("unknown commit") }
        val sheet = checkNotNull(offer())
        val failure = runCatching { sheet.choose(OtherPhone) }.exceptionOrNull()
        check(failure?.message == "unknown commit" && slot == 1 && offer() == null)
    }

    @Test
    fun cardsContainOnlyNumericFactsAndAClosedPhoneLabel() {
        val fields = Card::class.java.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }
        check(fields.map { it.name }.toSet() == setOf("phone", "episode", "fraction", "playSeconds", "lastPlayedAtEpochMs"))
        check(fields.all { it.type.isPrimitive || it.type == TwoSaves.Phone::class.java })
        check(TwoSaves.Phone.entries == listOf(ThisPhone, OtherPhone))
        check(offer(here.copy(fraction = Float.NaN)) == null && offer(here, here) == null)
        check(offer(there, here) == null && offer(here, there.copy(lastPlayedAtEpochMs = -1)) == null)
        check(offer(here.copy(episode = 0)) == null && offer(here.copy(playSeconds = -1)) == null)
    }
}
