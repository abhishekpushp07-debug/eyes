package studio.script.compiler

import studio.kernel.AssetId
import studio.script.compiler.assets.MediaLimit
import studio.script.compiler.assets.kilobytes
import studio.script.compiler.report.MediaGate
import studio.script.compiler.report.MediaWeights
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.story.FilmWords
import studio.script.model.story.MomentMark
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Kilobytes of the sample.
internal class MediaGateTest {
    private fun faults(
        change: Map<String, Int> = emptyMap(),
        pack: EpisodePack = MediaSample.pack(),
    ): List<String> = MediaGate(MediaWeights(MediaSample.files(change))).faults(listOf(pack))

    @Test
    fun theSampleIsAllowed() = assertEquals(emptyList(), faults())

    @Test
    fun whatIsTooHeavySaysByHowMuchAndWhichFile() {
        assertEquals(
            "s1.e3: place room weighs 3,001 KB of 3,000 KB. Drop a stand or make the rounds smaller. " +
                "Heaviest: room 2,621 KB, room-round 240 KB, room-door 140 KB.",
            faults(mapOf("place/room.glb" to 2_621)).single(),
        )
        assertContains(faults(mapOf("model/box.glb" to 701)).single(), "model box weighs 701 KB of 700 KB")
        val small = faults(mapOf("clip/e3/call.mp4" to 7_301)).single()
        assertContains(small, "its films in the small size weighs 8,001 KB of 8,000 KB")
        assertContains(small, "Heaviest: call 7,301 KB, cart 700 KB.")
        assertContains(
            faults(mapOf("clip/e3/cart.large.mp4" to 21_501)).last(),
            "large size weighs 24,001 KB of 24,000 KB",
        )
        assertContains(faults(mapOf("img/e3/photo.webp" to 9_500)).single(), "everything but films weighs 12,")
    }

    @Test
    fun aPhoneWithoutTheBetterFormMustBeAbleToAnswer() {
        val hidden = faults(pack = MediaSample.pack(side = "back")).single()
        assertContains(hidden, "model box: option 1 of question 3 cannot be given in its pictures.")
        assertContains(
            faults(mapOf("place/room-door.webp" to -1)).single(),
            "place room needs room-door, and the folder",
        )
    }

    @Test
    fun aMissingFileIsNamedWhateverItsNeighboursAreCalled() {
        val sample =
            listOf(
                "place/room.glb",
                "place/room-round.webp",
                "model/box.glb",
                "clip/e3/call.mp4",
                "clip/e3/cart.large.mp4",
            )
        for (path in sample) {
            val name = path.substringAfterLast('/').removeSuffix(".webp")
            assertContains(faults(mapOf(path to -1)).single(), " needs $name, and the folder has none. Make it again.")
        }
        val drawing = mapOf("place/room-door.webp" to -1, "place/room-door.json" to 4)
        assertContains(faults(drawing).single(), "needs room-door,")
    }

    @Test
    fun oneFilmHasALimitOfItsOwn() {
        val long = faults(mapOf("clip/e3/cart.large.mp4" to 13_000)).single()
        assertEquals("s1.e3: film cart weighs 13,000 KB of 12,000 KB. Shorten it.", long)
    }

    @Test
    fun whereToStandIsAnsweredWithThePictureThatIsSeenFromThere() {
        val pack = MediaSample.pack(MediaSample.room("lamp", "crate"), touched = "by-door")
        assertEquals(emptyList(), faults(pack = pack))
        assertContains(faults(pack = MediaSample.pack(touched = "cellar")).single(), "option 1 of question 1 cannot")
    }

    @Test
    fun whatThePhoneWouldLeaveOutWithoutAWordIsSaidHere() {
        val said = faults(pack = MediaSample.pack(place = MediaSample.room("crate"))).single()
        assertContains(said, "places.room left out")
        assertContains(said, "lamp")
    }

    @Test
    fun aPosterMayNotGiveAMomentAway() {
        val told = MomentMark(4, 9, "A hand on the latch.", AssetId("call-poster"))
        val film = MediaSample.film("call").copy(words = FilmWords(listOf(told)))
        val pack = MediaSample.pack(films = listOf(film, MediaSample.film("cart")))
        assertContains(faults(pack = pack).single(), "the poster of call is also the still of one of its moments")
    }

    @Test
    fun whatNobodyShowsAndWhatIsNotMadeYetAreNamed() {
        assertEquals(
            "assets/place/cellar.glb is in the folder and nobody shows it. Bind it or delete it.",
            faults(mapOf("place/cellar.glb" to 10, "place/room.json" to 9)).single(),
        )
        val refs = listOf(AssetRef("photo", "image", true))
        assertEquals(emptyList(), faults(pack = MediaSample.pack(header = MediaSample.header(false, refs))))
        val release = MediaSample.pack(header = MediaSample.header(true, refs))
        assertEquals("s1.e3: image photo is still a placeholder.", faults(pack = release).single())
    }

    @Test
    fun theTableOfTheDocumentIsTheTableOfTheCode() {
        val page = Files.readString(Fixtures.repoRoot().resolve("docs/budgets.md"))
        for (limit in MediaLimit.entries) assertContains(page, "| ${limit.label} | ${kilobytes(limit.bytes)} |")
    }
}
