package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.SourceRef
import studio.script.compiler.bind.TargetScope
import studio.script.model.ir.Moment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class SoundTargetsTest {
    private val attic = AssetId("attic")

    @Test
    fun aPlaceIsWrittenInSecondsOfARecordingOnTheBench() {
        val scope = TargetScope(firstAnchors, bindingFile("[[bench]]\nnote = \"attic\"\n"), emptySet())

        fun read(raw: String) = scope.target(raw, SourceRef("a.toml", 1))
        assertEquals(Moment(attic, 410, within = 75), read("heard(attic, 8.2, 1.5)"))
        assertEquals(Moment(attic, 0, within = 25), read("heard(attic, 0)"))
        val wrong =
            listOf("8.2s", "0:08", "-1", "1e2", "8.", ".5", "", "8.2, x", "8.2, 0.5, 1").map { "heard(attic, $it)" }
        for (raw in wrong + listOf("heard(attic)", "heard()", "heard(stair, 8.2)")) assertNull(read(raw), raw)
    }
}
