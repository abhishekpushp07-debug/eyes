package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.ArtBinding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ArtBindingTest {
    @Test
    fun comparedImagesAndBounds() {
        val early =
            block(
                "art",
                """at='message(rhea-dmello,16.05,"[photo]")'
            |assets=["stage-before"]
                """.trimMargin(),
            )
        val names = listOf("console", "ladder", "marigold", "boy")
        val late =
            """at='message(advait-kulkarni,19.31,"[photo]")'
            |assets=["stage-after"]
            """.trimMargin() +
                names
                    .mapIndexed { i, name ->
                        "\n[[art.regions]]\nid='$name'\ncoords=[0.$i,0.1,0.08,0.2]"
                    }.joinToString("")
        val a = assertNotNull(ArtBinding.read(firstAnchors, early).getOrNull())
        val b = assertNotNull(ArtBinding.read(firstAnchors, block("art", late)).getOrNull())
        assertTrue(ArtBinding.comparable(a, b))
        assertEquals(names, b.regions.map { it.id })
        val bad = ArtBinding.read(firstAnchors, block("art", late.replace("0.08", "1.2")))
        assertEquals(ProblemCode.BIND_REGION_BOUNDS, bad.problemsOrEmpty().single().code)
    }
}
