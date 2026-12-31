package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.ArtBinding
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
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

    /** Such a name used to end in a chapter that nobody could read back, without a word of the line. */
    @Test
    fun aNameThatIsNoneOfAPictureIsRefusedAtItsLine() {
        fun read(name: String): ArtBinding? {
            val text = "at='message(rhea-dmello,16.05,\"[photo]\")'\nassets=[\"$name\"]"
            val art = ArtBinding.read(firstAnchors, block("art", text))
            art.problemsOrEmpty().forEach {
                assertEquals(3, it.ref?.line, name)
                assertContains(it.message, "\"$name\" cannot be the name of a picture")
            }
            if (name ==
                "img/e1/Front Yard.webp"
            ) {
                assertContains(art.problemsOrEmpty().single().message, ": \"front-yard\"")
            }
            return art.getOrNull()
        }
        for (name in listOf("yard.webp", "Yard", "the yard", "yard: one", "गेट", "img/e1/Front Yard.webp")) {
            assertNull(read(name), name)
        }
        assertNotNull(read("front-yard-2"))
    }
}
