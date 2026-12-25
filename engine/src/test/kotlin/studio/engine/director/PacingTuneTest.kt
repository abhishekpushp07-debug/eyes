package studio.engine.director

import org.junit.Test
import studio.engine.referenceId
import studio.engine.sample
import studio.kernel.Hash
import studio.script.model.CanonicalJson
import studio.script.model.PacingProfile
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class PacingTuneTest {
    @Test
    fun installedProfileIsValidAndWaitingForTheFirstPlaytest() {
        val profile = sample(referenceId).first.manifest.pacing
        assertEquals(profile, profile.validate().getOrNull())
        val report = Fixtures.read("docs/book1/pacing-tune.md")
        assertTrue(report.contains("waiting", ignoreCase = true))
        val bytes = CanonicalJson.encode(PacingProfile.serializer(), profile)
        assertEquals(
            BASELINE,
            Hash.sha256(bytes).hex,
            "A profile change needs playtest evidence and three route timings",
        )
    }

    private companion object {
        const val BASELINE = "2b415a144dc374ced5e54b60a76b4c0b31e4faafbc222fe0da59a7cb00790796"
    }
}
