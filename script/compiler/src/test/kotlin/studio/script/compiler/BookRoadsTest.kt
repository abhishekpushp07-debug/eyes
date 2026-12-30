package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.digest
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TitleWalker
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The book folder, and one title with one file of each kind that Book 3 adds. */
@Suppress("MagicNumber")
internal class BookRoadsTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun everyNewKindLandsInTheIndexWithItsHash() {
        val root = title()
        val source = read(root)
        assertEquals(
            mapOf(
                "street" to "bench",
                "gate" to "clip",
                "gate.large" to "clip",
                "room" to "place",
                "room-door" to "view",
            ),
            AssetManifest.collect(source).files.associate { it.id to it.kind },
        )
        val out = assertNotNull(Emitter.emit(source, temporary.newFolder().toPath()).getOrNull())
        val pack = assertNotNull(TitlePack.decode(Files.readAllBytes(out.resolve("title.pack"))).getOrNull())
        for ((id, path) in mapOf("gate" to CLIP, "room" to PLACE, "room-door" to VIEW, "street" to BENCH)) {
            val hash = digest(Files.readAllBytes(root.resolve(path)))
            assertEquals(hash, pack.assets[id])
            assertEquals(hash, digest(Files.readAllBytes(out.resolve("assets/$hash"))))
        }
    }

    @Test fun theLargeFilmStaysInTheWorkshop() {
        val root = title()
        for (same in listOf(false, true)) {
            if (same) Files.write(root.resolve(LARGE), Files.readAllBytes(root.resolve(CLIP)))
            val out = assertNotNull(Emitter.emit(read(root), temporary.newFolder().toPath()).getOrNull())
            val pack = assertNotNull(TitlePack.decode(Files.readAllBytes(out.resolve("title.pack"))).getOrNull())
            assertEquals(setOf("gate"), pack.assets.keys.filterTo(mutableSetOf()) { it.startsWith("gate") })
            val (small, large) = listOf(CLIP, LARGE).map { digest(Files.readAllBytes(root.resolve(it))) }
            val index = Files.readString(out.resolve("index.json"))
            for (hash in setOf(small, large)) {
                assertEquals(hash == small, hash in index)
                assertEquals(hash == small, Files.exists(out.resolve("assets/$hash")))
            }
            val named =
                Regex(
                    "\"sha256\":\"([0-9a-f]+)\"",
                ).findAll(index).mapTo(mutableSetOf()) { it.groupValues.last() }
            assertEquals(named, assertNotNull(Emitter.look(read(root)).getOrNull()).digests)
        }
    }

    @Test fun aFilmWithOnlyALargeSizeIsNamed() {
        val root = title()
        Files.delete(root.resolve(CLIP))
        val here = AssetManifest.collect(read(root)).problems.filter { it.ref?.file == LARGE }
        val told = here.single { it.code == ProblemCode.ASSET_MISSING }
        assertEquals(Severity.WARNING, told.severity)
        assertEquals("Only the large film is here, and that one is never installed. Missing asset: gate", told.message)
        val released = Emitter.prepare(read(root), CompileOptions(release = true)).compilation.problems
        assertTrue(told.copy(severity = Severity.ERROR) in released)
        put(root, CLIP, movie())
        assertTrue(AssetManifest.collect(read(root)).problems.none { "large film" in it.message })
        val asked = FilmTitle(FilmText.STORY, FilmText.bind()).film("yard.large.mp4", "plain.large.mp4").source
        val words = AssetManifest.collect(asked).problems.map { it.message }
        assertNotNull(
            words.singleOrNull { it.endsWith("Missing asset: yard") },
            "a binding asks for it, and it is told once",
        )
    }

    @Test fun aBookFileIsFoundByItsName() {
        val root = title()
        put(root, "book/desk.toml", "[[row]]\nid = \"one\"\n".encodeToByteArray())
        assertEquals(mapOf("desk" to root.resolve("book/desk.toml")), read(root).book)
    }

    @Test fun aBrokenFileStopsTheTitle() {
        val whole = movie()
        val broken =
            mapOf(
                CLIP to
                    listOf(
                        whole.copyOf(whole.size.dec()),
                        whole.copyOf(HEAD),
                        box("free") + whole,
                        whole + ByteArray(HEAD.dec()),
                        ByteArray(NONE),
                    ),
                PLACE to listOf(media("triangle.glb").let { it.copyOf(it.size.dec()) }, whole),
                VIEW to listOf(media("triangle.glb")),
                BENCH to listOf(media("tone.ogg").let { it.copyOf(it.size.dec()) }, whole),
            )
        for ((path, samples) in broken) {
            for (bytes in samples) assertRefused(ProblemCode.ASSET_INVALID, path, bytes)
        }
    }

    @Test fun aFileOverItsOwnLimitStopsTheTitle() {
        assertRefused(ProblemCode.ASSET_TOO_LARGE, CLIP, movie(CLIP_LIMIT))
        assertRefused(ProblemCode.ASSET_TOO_LARGE, BENCH, media("tone.ogg") + page(BENCH_EXTRA))
        val large = title()
        Files.write(large.resolve(LARGE), movie(CLIP_LIMIT))
        assertEquals(emptyList(), oversized(large))
    }

    @Test fun aPlaceIsWeighedWithEverythingThatBelongsToIt() {
        val root = title()
        put(root, "assets/place/room-two.glb", ByteArray(PLACE_LIMIT))
        put(root, "assets/place/room-two-door.webp", ByteArray(NONE))
        val others = listOf(VIEW, "assets/place/room.json").sumOf { Files.size(root.resolve(it)) }.toInt()
        put(root, PLACE, ByteArray(PLACE_LIMIT - others))
        assertEquals(emptyList(), oversized(root))
        put(root, "assets/place/room-window.webp", byteArrayOf(Byte.MAX_VALUE))
        assertEquals(listOf(PLACE), oversized(root))
        assertRefused(ProblemCode.ASSET_TOO_LARGE, PLACE, media("triangle.glb").copyOf(PLACE_LIMIT))
    }

    @Test fun aSidecarWithoutItsAssetIsNamed() {
        val root = title()
        val strays = listOf("assets/audio/bench/e1/lost.bench.json", "assets/place/lost.json")
        for (path in strays) put(root, path, "{}\n".encodeToByteArray())
        val problems = AssetManifest.collect(read(root)).problems
        val lost = problems.filter { it.message == "No matching asset" }
        assertEquals(strays, lost.map { it.ref?.file })
        assertTrue(lost.all { it.code == ProblemCode.ASSET_UNUSED && it.severity == Severity.WARNING })
    }

    @Test fun aFileThatNoRoadLeadsToIsNamedWithItsPlace() {
        val root = title()
        val lost =
            listOf(
                "assets/clip/gate.mp4",
                "assets/clip/e1/Gate.mp4",
                "assets/img/e1/a.PNG",
                "assets/models/a.glb",
                "book/A.toml",
                "book/s1/phones.toml",
                "book/phones.tml",
                "Book/phones.toml",
                "books/phones.toml",
                "season/s1/e1.story",
            )
        for (path in lost) put(root, path, movie())
        put(root, "assets/LICENSES.md", movie())
        put(root, "assets/_raw/gate.mov", movie())
        put(root, "drafts/phones.toml", movie())
        val problems = AssetManifest.collect(read(root)).problems.filter { it.stops() }
        assertEquals(lost.sorted(), problems.mapNotNull { it.ref?.file }.sorted())
        assertContains(problems.first { it.ref?.file == lost.first() }.message, "assets/clip/e<N>/<name>.mp4")
    }

    @Test fun anEpisodeMayWeighMoreThanTheAverageButNotAnyAmount() {
        fun films(
            episode: Int,
            vararg sizes: Int,
        ): Path {
            val root = title()
            sizes.forEachIndexed { index, size -> put(root, "assets/clip/e$episode/film-$index.mp4", movie(size)) }
            return root
        }

        fun heavy(root: Path) =
            AssetManifest
                .collect(read(root))
                .problems
                .filter {
                    it.stops()
                }.map { it.message.substringBefore(':') }
        assertEquals(emptyList(), heavy(films(1, HALF_FILM)))
        assertEquals(listOf("The small films of episode 1"), heavy(films(1, HALF_FILM, HALF_FILM)))
        val whole = films(1, HALF_FILM)
        for (name in listOf("a", "b")) put(whole, "assets/clip/e2/$name.large.mp4", movie(CLIP_LIMIT))
        assertEquals(emptyList(), heavy(whole), "a large film is not installed")
        put(whole, "assets/clip/e2/c.large.mp4", movie(CLIP_LIMIT))
        assertEquals(listOf("The large films of episode 2"), heavy(whole), "but it has a wall of its own")
        val release = Emitter.emit(read(whole), temporary.newFolder().toPath(), CompileOptions(release = true))
        assertEquals(4, assertIs<Outcome.Err>(release).problems.count { "hold a large film" in it.message })
    }

    private fun oversized(root: Path): List<String?> =
        AssetManifest
            .collect(read(root))
            .problems
            .filter { it.code == ProblemCode.ASSET_TOO_LARGE && it.ref != null }
            .map { it.ref?.file }

    @Test fun aLongFormBoxIsRead() {
        val long = ByteBuffer.wrap(box("mdat", HEAD)).putInt(NONE, LONG_FORM).putLong(HEAD, LONG_HEAD)
        val rest = ByteBuffer.wrap(box("moov")).putInt(NONE, NONE)
        val root = title()
        Files.write(root.resolve(CLIP), box("ftyp") + long.array() + rest.array())
        assertTrue(AssetManifest.collect(read(root)).problems.none { it.stops() })
    }

    private fun assertRefused(
        code: ProblemCode,
        path: String,
        bytes: ByteArray,
    ) {
        val root = title()
        Files.write(root.resolve(path), bytes)
        val refused = assertIs<Outcome.Err>(Emitter.emit(read(root), temporary.newFolder().toPath()))
        val codes = refused.problems.filter { it.stops() && it.ref?.file == path }.map { it.code }
        assertTrue(code in codes, "$path ${bytes.size}")
    }

    private fun Problem.stops() = severity == Severity.ERROR

    private fun read(root: Path): TitleSource = assertNotNull(ManifestReader.read(root).getOrNull())

    private fun title(): Path {
        val base = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val root = temporary.newFolder().toPath()
        for (file in TitleWalker.files(base)) put(root, base.relativize(file).toString(), Files.readAllBytes(file))
        put(root, CLIP, movie())
        put(root, LARGE, movie(HEAD))
        put(root, PLACE, media("triangle.glb"))
        put(root, VIEW, media("square.webp"))
        put(root, "assets/place/room.json", "{}\n".encodeToByteArray())
        put(root, BENCH, media("tone.ogg"))
        put(root, "assets/audio/bench/e1/street.bench.json", "{}\n".encodeToByteArray())
        return root
    }

    private fun put(
        root: Path,
        path: String,
        bytes: ByteArray,
    ) {
        val file = root.resolve(path)
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
    }

    private fun media(name: String): ByteArray =
        assertNotNull(javaClass.getResourceAsStream("/media/$name")).use { it.readBytes() }

    private fun movie(body: Int = 0): ByteArray = box("ftyp") + box("moov") + box("mdat", body)

    private fun box(
        name: String,
        body: Int = 0,
    ): ByteArray =
        ByteBuffer
            .allocate(HEAD + body)
            .putInt(HEAD + body)
            .put(name.encodeToByteArray())
            .array()

    /** Ogg pages that add bytes and no time. */
    private fun page(count: Int): ByteArray {
        val tone = media("tone.ogg")
        val last = tone.copyOfRange(String(tone, Charsets.ISO_8859_1).lastIndexOf("OggS"), tone.size)
        return List(count) { last }.reduce(ByteArray::plus)
    }

    private companion object {
        const val CLIP = "assets/clip/e1/gate.mp4"
        const val LARGE = "assets/clip/e1/gate.large.mp4"
        const val PLACE = "assets/place/room.glb"
        const val VIEW = "assets/place/room-door.webp"
        const val BENCH = "assets/audio/bench/e1/street.ogg"
        const val NONE = 0
        const val HEAD = 8
        const val LONG_FORM = 1
        const val LONG_HEAD = 16L
        const val PLACE_LIMIT = 3_000_000
        const val CLIP_LIMIT = 8 * 1024 * 1024
        const val BENCH_EXTRA = 400
        const val HALF_FILM = 5 * 1024 * 1024
    }
}
