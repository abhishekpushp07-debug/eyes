package studio.services.core

import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.text.DateFormat
import java.util.Base64
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Test
import studio.services.core.access.*
import studio.services.core.access.AccessConfig.NotReleased
import studio.services.core.config.*
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.services.core.pay.Entitlements
import studio.services.core.pay.ProductId
import studio.services.core.pay.TitleId

class AccessConfigTest {
    private val unit = UnitId("demo", "sample", "v1", 2)
    private val key = EpisodeKey("sample")
    private val installed = AccessDelivery(unit, DeliveryState.Installed, 8, false, true, 0)
    private val next = TitleSnapshot(Handover.Next, Pace.Own, null)
    private val history = setOf(unit.title to 1)
    private val free = Entitlements(mapOf(TitleId(unit.title) to mapOf(2 to emptySet())), emptyMap())
    private val cache = MutableStateFlow(Config(3, emptyMap(), 1f, emptyMap(), null))
    private var now = 9L
    private var reads = 0

    private fun policy(date: Long? = null) =
        AccessConfig(3, cache, mapOf(unit to AccessConfig.Release(key, date))) {
            reads++
            now
        }

    private fun AccessConfig.row(
        delivery: AccessDelivery = installed,
        current: UnitId? = null,
        finished: Set<Pair<String, Int>> = history,
    ) = access(next, unit, Progress(finished, current), delivery, free)

    @Test fun laterDateWinsAndTheClockCannotSupplyAMissingBuild() {
        val local = policy(10)
        check(local.row() == NotReleased(10))
        cache.value = cache.value.copy(release = mapOf(key to 12L))
        check(local.row() == NotReleased(12))
        check(policy(14).row() == NotReleased(14))
        check(policy().row() == NotReleased(12))
        now = 11
        check(local.row() == NotReleased(12))
        now = 12
        check(local.row() == EpisodeAccess.Ready)
        now = 13
        check(local.row(installed.copy(released = false)) == NotReleased(12))
        val unknown = unit.copy(version = "v2")
        val progress = local.Progress(history, null)
        check(local.access(next, unknown, progress, installed.copy(unit = unknown), free) == NotReleased(null))
    }

    @Test fun anUnrelatedDelayDoesNotBlockAnUndatedRelease() {
        cache.value = cache.value.copy(release = mapOf(EpisodeKey("other") to 12L))
        check(policy().row() == EpisodeAccess.Ready)
        check(policy().row(installed.copy(released = false)) == NotReleased(null))
    }

    @Test fun refreshOfTheCachedFloorOnlyStopsNewStarts() {
        val local = policy()
        check(local.row() == EpisodeAccess.Ready)
        cache.value = cache.value.copy(minVersion = 4)
        check(local.row() == NeedsAppUpdate)
        check(local.row(current = unit.copy(chapter = 1)) == NeedsAppUpdate)
        check(local.row(current = unit.copy(title = "other")) == NeedsAppUpdate)
        check(local.row(finished = history + ("other" to 2)) == NeedsAppUpdate)
        check(local.row(current = unit) == EpisodeAccess.Ready)
        check(local.row(current = unit.copy(file = "older", version = "v0")) == EpisodeAccess.Ready)
        check(local.row(finished = history + (unit.title to 2)) == EpisodeAccess.Ready)
        check(local.row(installed.copy(appTooOld = true), current = unit) == NeedsAppUpdate)
    }

    @Test fun restoredRestrictionsFollowTheEpisodeAcrossResumeAndNewStart() = runBlocking {
        val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val pin = keys.public as RSAPublicKey
        fun signed(episode: String): String {
            val payload = """{"minVersion":4,"off":{"video":"*"},"release":{"$episode":12},"sampling":0.25}"""
            val signer = Signature.getInstance("SHA256withRSA")
            signer.initSign(keys.private)
            signer.update(payload.toByteArray())
            val encode = Base64.getEncoder()
            val body = encode.encodeToString(payload.toByteArray())
            return """{"payload":"$body","signature":"${encode.encodeToString(signer.sign())}"}"""
        }

        val saved = ConfigCache(ConfigVerify(pin, 1, 0.5f, mapOf(key to 7L)))
        val doc = signed(key.value)
        check(CachedConfig(saved, { 0L }) { doc }.refresh() == ConfigResult.Applied)
        val tighter = ConfigVerify(pin, 3, 0.1f, mapOf(key to 11L))
        check(tighter.read(doc) == null)
        val restored = ConfigCache(tighter, saved.envelope, saved.lastAttempt)
        val client = CachedConfig(restored, { now }) { error("access attempted refresh") }
        check(client.current.value == saved.current.value.copy(sampling = 0.1f))
        check(client.current.value.remaining(setOf(Feature.Video), "Other").isEmpty())
        check(ConfigCache(tighter, signed("unknown")).current.value == tighter.defaults)

        val first = unit.copy(file = "first", chapter = 1)
        val catalogue = mapOf(
            first to AccessConfig.Release(EpisodeKey("first"), null),
            unit to AccessConfig.Release(key, 11L),
        )
        val owned = Entitlements(mapOf(TitleId(unit.title) to mapOf(1 to emptySet(), 2 to emptySet())), emptyMap())
        fun consumer(version: Int) = AccessConfig(version, client.current, catalogue) { now }
        val old = consumer(3)
        val playing = old.Progress(emptySet(), first)
        val complete = old.Progress(history, null)
        val delivered = installed.copy(unit = first)
        now = 11
        check(old.access(next, first, playing, delivered, owned) == EpisodeAccess.Ready)
        check(old.access(next, first, complete, delivered, owned) == EpisodeAccess.Ready)
        check(old.access(next, unit, complete, installed, owned) == NeedsAppUpdate)
        val updated = consumer(4)
        check(updated.row() == NotReleased(12))
        now = 12
        check(updated.row() == EpisodeAccess.Ready)
        check(updated.row(installed.copy(released = false)) == NotReleased(12))
        check(old.access(next, unit, complete, installed, owned) == NeedsAppUpdate)
        check(restored.envelope == doc && restored.lastAttempt == 0L)
    }

    @Test fun aDifferentProfileCannotSupplyProgressOrCompletion() {
        val old = policy()
        val local = policy()
        cache.value = cache.value.copy(minVersion = 4)
        for (foreign in listOf(old.Progress(history, unit), old.Progress(history + (unit.title to 2), null))) {
            check(local.access(next, unit, foreign, installed, free) ==
                EpisodeAccess.Unavailable(AccessBlock.SelectionMismatch))
        }
        check(local.row() == NeedsAppUpdate)
    }

    @Test fun deliveryOwnershipAndCadenceKeepTheirPriorityAndUseOneTick() {
        val pass = ProductId("sample")
        val unowned = Entitlements(mapOf(TitleId(unit.title) to mapOf(2 to setOf(pass))), emptyMap())
        val missing = installed.copy(state = DeliveryState.NotInstalled(8))
        val live = next.copy(pace = Pace.Live, gate = Gate(11, WaitReason.NextDay))
        val local = policy(10)
        val progress = local.Progress(history, null)
        fun row(ownership: Entitlements, facts: AccessDelivery) = local.access(live, unit, progress, facts, ownership)
        check(row(unowned, missing) == NotReleased(10))
        now = 10
        check(row(unowned, missing) == NeedsPass(pass))
        check(row(free, missing) == NeedsDownload(8))
        check(row(free, installed) == EpisodeAccess.Waiting(11, WaitReason.NextDay))
        now = 11
        check(row(free, installed) == EpisodeAccess.Ready)
        check(reads == 5)
    }

    @Test fun terminalAndMismatchedSelectionsStillWinOverTheFloor() {
        cache.value = cache.value.copy(minVersion = 4)
        val local = policy(10)
        val terminal = object : NoNextReason {}
        val end = next.copy(handover = Handover.NoNext(terminal))
        val progress = local.Progress(history, null)
        check(local.access(end, unit, progress, installed, free) == EpisodeAccess.Unavailable(terminal))
        check(local.row(installed.copy(unit = unit.copy(version = "v2"))) ==
            EpisodeAccess.Unavailable(AccessBlock.SelectionMismatch))
        check(local.row(finished = emptySet()) == EpisodeAccess.Unavailable(AccessBlock.PreviousChapterIncomplete))
        check(local.row() == NeedsAppUpdate)
    }

    @Test fun titleDateUsesTheSuppliedDeviceFormatAndLocalDay() {
        val date = policy(86_400_000).row() as NotReleased
        val format = DateFormat.getDateInstance(DateFormat.SHORT, Locale.FRANCE)
        format.timeZone = TimeZone.getTimeZone("GMT-08:00")
        check(date.displayDate(format) == "01/01/1970")
        format.timeZone = TimeZone.getTimeZone("UTC")
        check(date.displayDate(format) == "02/01/1970")
        check(NotReleased(null).displayDate(format) == null)
    }
}
