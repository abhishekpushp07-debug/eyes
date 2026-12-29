package studio.services.core

import java.io.IOException
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Test
import studio.services.core.config.*

private const val DAY = 86_400_000L
private const val BODY =
    """{"minVersion":2,"off":{"scene3d":["SampleModel"]},"release":{"sample":9},"sampling":0.25}"""
private val sample = EpisodeKey("sample")
private val fixtureKeys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

private fun envelope(payload: String, signed: String = payload): String {
    val signer = Signature.getInstance("SHA256withRSA")
    signer.initSign(fixtureKeys.private)
    signer.update(signed.toByteArray())
    val encode = Base64.getEncoder()
    val data = encode.encodeToString(payload.toByteArray())
    val signature = encode.encodeToString(signer.sign())
    return """{"payload":"$data","signature":"$signature"}"""
}

class RemoteConfigTest {
    private val verify = ConfigVerify(fixtureKeys.public as RSAPublicKey, 1, 0.5f, mapOf(sample to 7L))

    @Test fun builderInteroperability() {
        val encoded = X509EncodedKeySpec(Base64.getDecoder().decode(readln()))
        val key = KeyFactory.getInstance("RSA").generatePublic(encoded) as RSAPublicKey
        val doc = readln()
        val config = checkNotNull(ConfigVerify(key, 1, 0.5f).read(doc))
        check(config.minVersion == 2 && config.notice == NoticeKey.SampleMaintenance && config.sampling == 0.25f)
        check(config.remaining(Feature.entries.toSet(), "SampleModel").isEmpty())
        check(config.remaining(Feature.entries.toSet(), "Other") == setOf(Feature.Scene3d))
        check(verify.read(doc) == null)
        check(ConfigVerify(key, 1, 0.5f).read(readln())?.sampling == 0.00005f)
        val upgraded = ConfigVerify(key, 3, 0.5f)
        check(upgraded.read(doc) == null)
        val restored = ConfigCache(upgraded, doc).current.value
        check(restored == config.copy(minVersion = 3)) { "build floor erased cached disables" }
        check(restored.remaining(Feature.entries.toSet(), "SampleModel").isEmpty())
        check(restored.remaining(Feature.entries.toSet(), "Other") == setOf(Feature.Scene3d))
        check(ConfigCache(verify, doc).current.value == verify.defaults)
    }

    @Test fun lowerSamplingCeilingKeepsCachedDisables() = runBlocking {
        val doc = envelope(BODY)
        val next = ConfigVerify(fixtureKeys.public as RSAPublicKey, 1, 0f, mapOf(sample to 7L))
        check(next.read(doc) == null)
        val old = ConfigCache(verify)
        check(CachedConfig(old, { 0 }) { doc }.refresh() == ConfigResult.Applied)
        val cache = ConfigCache(next, old.envelope, old.lastAttempt)
        val expected = old.current.value.copy(sampling = 0f)
        check(cache.current.value == expected) { "ceiling erased cached disables" }
        var now = DAY - 1
        val acceptable = BODY.replace("0.25", "0.0")
        var reply = acceptable.replace("\"scene3d\":[\"SampleModel\"]", "")
        var calls = 0
        val client = CachedConfig(cache, { now }) {
            calls++
            envelope(reply)
        }
        check(client.refresh() == ConfigResult.Skipped && calls == 0)
        now = DAY
        check(client.refresh() == ConfigResult.Rejected && calls == 1)
        check(cache.current.value == expected && cache.envelope == doc)
        now += DAY
        reply = acceptable.replace("[\"SampleModel\"]", "\"*\"")
        check(client.refresh() == ConfigResult.Applied && calls == 2)
        check(cache.current.value == expected.copy(off = mapOf(Feature.Scene3d to DeviceRule.Everyone)))
    }

    @Test fun laterLocalReleaseKeepsCachedDisables() {
        val doc = envelope(BODY)
        val next = ConfigVerify(fixtureKeys.public as RSAPublicKey, 1, 0.5f, mapOf(sample to 10L))
        check(next.read(doc) == null)
        val restored = ConfigCache(next, doc).current.value
        check(restored == checkNotNull(verify.read(doc)).copy(release = mapOf(sample to 10L))) {
            "release floor erased cached disables"
        }
        val upgraded = ConfigVerify(fixtureKeys.public as RSAPublicKey, 3, 0.1f, mapOf(sample to 10L))
        val zero = envelope(BODY.replace("0.25", "0.0"))
        check(ConfigCache(upgraded, zero).current.value == restored.copy(minVersion = 3, sampling = 0f))
    }

    @Test fun restoreStillRequiresValidSignedSchema() {
        val next = ConfigVerify(fixtureKeys.public as RSAPublicKey, 3, 0.1f, mapOf(sample to 10L))
        for ((old, bad) in listOf(
            ":2," to ":0,", ":2," to ":2147483648,", "0.25" to "1.01", "0.25" to "-1e-1000",
            ":9}" to ":-1}", ":9}" to ":253402300800000}", "sample" to "other", "scene3d" to "other",
            "SampleModel" to "Unknown", "\"off\"" to "\"consent\":true,\"off\""
        )) {
            check(ConfigCache(next, envelope(BODY.replace(old, bad))).current.value == next.defaults)
        }
        check(ConfigCache(next, envelope(BODY, BODY.replace(":2,", ":3,"))).current.value == next.defaults)
    }

    @Test fun rejectionRetainsVerifiedBytesAndState() = runBlocking {
        val good = envelope(BODY)
        var reply = good
        var now = 0L
        val cache = ConfigCache(verify)
        val client = CachedConfig(cache, { now }) { reply }
        check(client.refresh() == ConfigResult.Applied)
        val first = client.current.value
        val malformed = listOf(
            "0.25" to "2.0", "0.25" to "0.500000000000000001", "0.25" to "-1e-1000", "0.25" to "null",
            "0.25" to "0.1,\"sampling\":0.1", "0.25" to "0.25e9999999999",
            "Version\":2" to "Version\":0", "Version\":2" to "Version\":2147483648",
            "\"off\"" to "\"notice\":\"other\",\"off\"", "scene3d" to "other", "SampleModel" to "Other",
            "[\"SampleModel\"]" to "[]", "[\"SampleModel\"]" to "[\"SampleModel\",\"SampleModel\"]",
            "[\"SampleModel\"]" to "true", "[\"SampleModel\"]" to "\"*\",\"scene3d\":\"*\"",
            "sample\"" to "other\"", ":9}" to ":6}", ":9}" to ":9.5}", ":9}" to ":253402300800000}",
            ":9}" to ":9,\"sample\":9}"
        ).map { (from, to) -> BODY.replace(from, to) } +
            listOf("unknown", "on", "access", "consent", "price", "cadence", "story").map {
                BODY.dropLast(1) + ""","$it":1}"""
            }
        val bitFlip = envelope(BODY.replace("0.25", "0.24"), BODY)
        val invalid = malformed.map { envelope(it) } + listOf(
            bitFlip, "x".repeat(16385), good.dropLast(1) + ",\"extra\":1}",
            good.replace("payload\":\"", "payload\":\"!")
        )
        for ((index, bad) in invalid.withIndex()) {
            now += DAY
            reply = bad
            check(client.refresh() == ConfigResult.Rejected) { "Bad fixture $index accepted" }
            check(client.current.value === first && cache.envelope == good)
        }
    }

    @Test fun absentOrLocallyDisabledFeaturesCannotBeAdded() {
        val config = checkNotNull(verify.read(envelope(BODY)))
        val all = Feature.entries.toSet()
        check(config.remaining(all, "SampleModel") == setOf(Feature.Video))
        check(config.remaining(all, "Other") == all)
        for (local in listOf(emptySet(), setOf(Feature.Video), setOf(Feature.Scene3d), all)) {
            for (a in DeviceRule.entries + null) for (b in DeviceRule.entries + null) {
                val off = buildMap {
                    if (a != null) put(Feature.Scene3d, a)
                    if (b != null) put(Feature.Video, b)
                }
                for (model in listOf("SampleModel", "Other")) {
                    check(local.containsAll(config.copy(off = off).remaining(local, model)))
                }
            }
        }
        check(config.delayed(sample, 7L) == 9L && config.delayed(sample, 10L) == 10L)
        check(config.delayed(sample, null) == null)
        check(ConfigVerify(fixtureKeys.public as RSAPublicKey, 1, 0.5f).read(envelope(BODY)) == null)
    }

    @Test fun dailyAttemptSurvivesFailedRepliesAndReopen() = runBlocking {
        var now = -1L
        val cache = ConfigCache(verify)
        val paths = mutableListOf<String>()
        fun open(source: ConfigCache = cache) = CachedConfig(source, { now }) { path ->
            paths.add(path)
            yield()
            when (paths.size) {
                1 -> null
                2 -> throw IOException()
                3 -> "bad"
                else -> envelope(BODY)
            }
        }
        val client = open()
        check(client.refresh() == ConfigResult.Skipped)
        now = 0
        val attempts = List(8) { async { client.refresh() } }.awaitAll()
        check(attempts.count { it == ConfigResult.Unavailable } == 1)
        check(attempts.count { it == ConfigResult.Skipped } == 7)
        now = DAY - 1
        check(open().refresh() == ConfigResult.Skipped)
        now = DAY
        check(client.refresh() == ConfigResult.Unavailable)
        now = 2 * DAY
        check(client.refresh() == ConfigResult.Rejected)
        check(client.current.value == verify.defaults)
        now = 3 * DAY
        check(client.refresh() == ConfigResult.Applied)
        now = DAY
        val restored = open(ConfigCache(verify, cache.envelope, cache.lastAttempt))
        check(restored.current.value == client.current.value && restored.refresh() == ConfigResult.Skipped)
        check(paths == List(4) { "/config.json" })
        check(open(ConfigCache(verify, "bad")).current.value == verify.defaults)
    }

    @Test fun oldRepliesCannotRemoveRestrictions() = runBlocking {
        var now = 0L
        val good = envelope(BODY)
        val cache = ConfigCache(verify, good)
        var reply = ""
        val client = CachedConfig(cache, { now }) { reply }
        val second = CachedConfig(cache, { now }) { good }
        for (body in listOf(BODY.replace(":2,", ":1,"), BODY.replace(":9}", ":7}"),
            BODY.replace("\"sample\":9", ""), BODY.replace("\"scene3d\":[\"SampleModel\"]", ""))) {
            reply = envelope(body)
            check(client.refresh() == ConfigResult.Rejected && cache.envelope == good)
            now += DAY
        }
        reply = envelope(BODY.replace(":2,", ":3,").replace("[\"SampleModel\"]", "\"*\""))
        check(client.refresh() == ConfigResult.Applied && cache.envelope == reply)
        check(client.current.value.minVersion == 3 && client.current.value.off[Feature.Scene3d] == DeviceRule.Everyone)
        now += DAY
        check(second.refresh() == ConfigResult.Rejected && cache.envelope == reply)
        check(second.current.value == client.current.value)
    }
}
