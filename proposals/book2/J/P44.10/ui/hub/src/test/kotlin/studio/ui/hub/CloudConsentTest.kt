package studio.ui.hub

import kotlinx.coroutines.runBlocking
import org.junit.Test
import studio.kernel.TitleId
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudResult.Failure
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.fake.FakeCloud
import studio.services.core.identity.IdentityState.SignedIn
import studio.services.core.identity.IdentityState.SignedOut
import studio.services.core.identity.IdentityState.Unavailable
import studio.services.core.identity.PlayerRef
import studio.ui.hub.account.CloudConsent

class CloudConsentTest {
    private val title = TitleId("sample")
    private val other = TitleId("other")
    private val signed = SignedIn(PlayerRef(), "Sample")
    private val store = FakeCloud.Store(signed.player)
    private val phone = FakeCloud.Phone(signed)
    private val cloud = phone.connect(store)
    private val owner = CloudConsent()
    private val meta = CloudMeta(1, 1f, 20, 1000, "a", 1)

    private fun show(client: FakeCloud = cloud, target: TitleId = title) =
        owner.present(true) { client.firstAnswer(target) }

    @Test
    fun neitherCompletionNorSignInAloneOpensTheSheet() {
        check(owner.present(false) { error("too early") } == null)
        for (state in listOf(Unavailable, SignedOut, SignedIn(PlayerRef(), signed.displayName))) {
            phone.identity.publish(state)
            check(show() == null)
        }
        phone.identity.publish(signed)
        check(show() != null)
        check(phone.identity.requests == 0 && cloud.uploadAttempts == 0)
    }

    @Test
    fun decliningStaysLocalAndBlocksBothUploadMomentsAcrossSixEpisodes() = runBlocking {
        val sheet = checkNotNull(show())
        check(sheet.answer(false) && !sheet.answer(true))
        for (episode in 1..6) {
            check(show() == null)
            repeat(2) {
                val result = cloud.upload(title, byteArrayOf(1), meta.copy(episode = episode))
                check(result == Failure.ConsentRequired)
            }
        }
        check(cloud.uploadAttempts == 0 && cloud.peek(title) == Success(null))
        check(show(target = other) != null)
        check(show(FakeCloud.Phone(signed).connect(store)) != null)
    }

    @Test
    fun acceptingOnlyEnablesTheNextNaturalUpload() = runBlocking {
        val sheet = checkNotNull(show())
        check(sheet.answer(true) && !sheet.answer(false))
        check(show() == null && cloud.uploadAttempts == 0 && cloud.peek(title) == Success(null))
        // The host simulates the next background event on an empty remote slot.
        val offer = (cloud.offer(title) as Success).value
        check(offer.meta == null && offer.upload(byteArrayOf(1), meta) == Success(Unit))
        check(cloud.uploadAttempts == 1 && cloud.peek(title) == Success(meta))
    }

    @Test
    fun leavingChangingTitlesOrLosingEligibilityRetiresOnlyTheOldView() {
        val first = checkNotNull(show())
        val second = checkNotNull(show(target = other))
        check(!first.answer(true) && second.answer(false))
        val third = checkNotNull(show())
        owner.leave()
        check(!third.answer(true))
        val fourth = checkNotNull(show())
        check(owner.present(false) { error("too early") } == null)
        check(!fourth.answer(true) && cloud.consent(title) == null && cloud.consent(other) == false)
    }

    @Test
    fun leavingWhileAcquiringAnActionCannotReopenTheQuestion() {
        val stale = owner.present(true) {
            cloud.firstAnswer(title).also { owner.leave() }
        }
        check(stale == null && cloud.consent(title) == null)
        check(checkNotNull(show()).answer(false))
    }

    @Test
    fun nestedSelectionKeepsItsOwnButtonEvenOnTheSameTitleAfterColdReplacement() {
        lateinit var replacement: FakeCloud
        lateinit var selected: CloudConsent.Sheet
        val stale = owner.present(true) {
            val action = cloud.firstAnswer(title)
            val fresh = checkNotNull(phone.restart())
            replacement = fresh.connect(store)
            fresh.identity.publish(signed)
            selected = checkNotNull(show(replacement))
            action
        }
        check(stale == null && selected.answer(true) && !selected.answer(false))
        check(replacement.consent(title) == true && cloud.consent(title) == null)
        check(cloud.uploadAttempts == 0 && replacement.uploadAttempts == 0)
    }

    @Test
    fun delayedButtonsCannotChangeSettingsAfterReentryOrHostReplacement() {
        val earlier = checkNotNull(show())
        phone.identity.publish(SignedIn(PlayerRef(), signed.displayName))
        phone.identity.publish(signed)
        check(!earlier.answer(true))
        val pending = checkNotNull(show())
        val next = checkNotNull(phone.restart())
        val current = next.connect(store)
        next.identity.publish(signed)
        check(!pending.answer(true) && current.consent(title) == null)
        val shown = checkNotNull(show(current))
        check(checkNotNull(current.editConsent(title))(false))
        check(!shown.answer(true) && current.consent(title) == false)
        check(show(current) == null && current.uploadAttempts == 0)
    }
}
