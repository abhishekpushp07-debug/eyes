package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.SourceRef
import studio.script.compiler.bind.TargetScope
import studio.script.model.ir.Moment
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class SoundTargetsTest {
    private val attic = AssetId("attic")
    private val scope = TargetScope(firstAnchors, bindingFile("[[bench]]\nnote = \"attic\"\n"), emptySet())

    private fun read(raw: String) = scope.target(raw, SourceRef("a.toml", 1))

    @Test
    fun aPlaceIsWrittenInSecondsOfARecordingOnTheBench() {
        assertEquals(Moment(attic, 410, within = 75), read("heard(attic, 8.2, 1.5)"))
        assertEquals(Moment(attic, 0, within = 25), read("heard(attic, 0)"))
        assertEquals(Moment(attic, 1_615, within = 25), read("heard(attic, 32.3)"), "1000 times 32.3 is a little less")
        assertEquals(
            Moment(attic, 29_970, within = 25),
            read("heard(attic, 599.4)"),
            "a recording runs for ten minutes",
        )
        val wrong =
            listOf("8.2s", "0:08", "-1", "1e2", "8.", ".5", "", "8.2, x", "8.2, 0.5, 1").map { "heard(attic, $it)" }
        for (raw in wrong + listOf("heard(attic)", "heard()", "heard(stair, 8.2)")) assertNull(read(raw), raw)
    }

    @Test
    fun aSideIsLeftOrRightOfARecordingOnTheBenchAndNoWordBesides() {
        for (side in listOf("left", "right")) assertEquals(Target.Hotspot(attic, side), read("side(attic, $side)"))
        assertEquals(Target.File(attic), read("recording(attic)"))
        val sides = listOf("attic, middle", "attic, LEFT", "attic", "attic, left, 1", "stair, left", "")
        for (raw in sides.map { "side($it)" } + listOf("recording(stair)", "recording()")) assertNull(read(raw), raw)
    }
}
