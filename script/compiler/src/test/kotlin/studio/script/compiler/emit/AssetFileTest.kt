package studio.script.compiler.emit

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.AssetRef
import studio.script.model.ir.PictureMetadata
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A room has views and a photo may have a depth map. Whoever is asked about the one is asked about the other. */
internal class AssetFileTest {
    private fun title(name: String) =
        assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/$name")).getOrNull())

    /** A yes is said to everything a player sees of a thing, and to nothing else. */
    @Test
    fun aThingComesWithItsPartsAndHasOneDigestForAll() {
        fun file(
            path: String,
            kind: String,
        ) = AssetFile("assets/$path", kind, SIZE, path, AssetFacts())
        val room = file("place/hall.glb", "place")
        val door = file("place/hall-door.webp", "view")
        val window = file("place/hall-window.webp", "view")
        val photo = file("img/e1/hall-photo.webp", "image")
        val depth = file("img/e1/hall-photo.depth.webp", "depth")
        val film = file("clip/e1/yard.mp4", "clip")
        val others = listOf(film, file("clip/e1/yard.large.mp4", "clip"), file("place/shed-door.webp", "view"))
        val all = others + depth + photo + window + door + room

        assertEquals(listOf(room, door, window), all.thing("place", "hall"))
        assertEquals(listOf(photo, depth), all.thing("image", "hall-photo.webp"))
        val poster = file("img/e1/hall.webp", "image")
        assertEquals(listOf(poster), (all + poster).thing("image", "hall"), "a photo has no views")
        assertEquals(listOf(film), all.thing("clip", "yard"), "the large film comes to no phone")
        assertEquals(emptyList(), (all - room).thing("place", "hall"), "views of a room that is not there")
        assertEquals(film.sha256, all.thing("clip", "yard").digest(), "one file has its own digest")
        assertEquals(null, emptyList<AssetFile>().digest())

        fun List<AssetFile>.hall() = thing("place", "hall").digest()
        assertEquals(all.hall(), all.reversed().hall(), "in whatever order they were found")
        val changed =
            listOf(
                listOf(room, door.copy(sha256 = window.sha256), window.copy(sha256 = door.sha256)),
                listOf(room, door),
                listOf(room, door, window.copy(path = "assets/place/hall-yard.webp")),
                listOf(room.copy(sha256 = "other"), door, window),
            )
        assertEquals(
            changed.size,
            changed
                .map { it.hall() }
                .filter { it != all.hall() }
                .distinct()
                .size,
        )
    }

    /** The depth map moves the photo, so nobody lists it alone, and its fault is one of the photo. */
    @Test
    fun aPhotoLacksWhatItsDepthMapLacks() {
        val title = title("mini")
        val seasons = title.manifest.seasons.map { checkSeason(title, it) }
        val photo = AssetFile("assets/img/e1/gate.webp", "image", SIZE, "a", AssetFacts())
        val depth = AssetFile("assets/img/e1/gate.depth.webp", "depth", SIZE, "b", AssetFacts())
        val heavy = Problem(ProblemCode.ASSET_TOO_LARGE, Severity.ERROR, "", SourceRef(depth.path, FIRST))
        val shelf = AssetManifest(listOf(depth, photo), emptySet(), listOf(heavy))
        val packs = seasons.flatMap { assertNotNull(Placeholders.resolve(title, it, shelf).getOrNull()) }

        fun lacks(vararg refs: AssetRef) =
            Missing(shelf) { AssetRecord("CC0", standIn = false) }
                .needs(seasons, packs.map { it.withAssets(false, refs.toList()) })
                .filter { it.id.startsWith("gate") }
                .map { it.id to it.lacks }
        val sent = AssetRef("gate", "image", false, op = FIRST, picture = PictureMetadata("A gate.", emptyList()))
        for (needs in listOf(lacks(sent), lacks())) assertEquals(listOf("gate" to setOf(Lack.LIMIT)), needs)
    }

    /** The writer names the file of a note where he names a picture. Asking for such a picture would stop every release. */
    @Test
    fun aNoteWithANameOfItsOwnAsksForNoPicture() {
        val needs = assertNotNull(Emitter.look(title("p62")).getOrNull()).needs
        assertEquals(listOf("voice"), needs.filter { it.id == "porch" }.map { it.kind })
        assertEquals(emptyList(), needs.filter { Lack.FILE in it.lacks })
    }

    private companion object {
        const val SIZE = 1000L
        const val FIRST = 1
    }
}
