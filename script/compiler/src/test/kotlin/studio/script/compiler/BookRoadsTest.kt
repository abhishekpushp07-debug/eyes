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
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The book folder, and one title with one file of each kind that Book 3 adds. */
internal class BookRoadsTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun everyNewKindLandsInTheIndexWithItsHash() {
        val root = title()
        val source = read(root)
        assertEquals(
            mapOf("gate" to "clip", "gate.large" to "clip", "room" to "place", "street" to "bench"),
            AssetManifest.collect(source).files.associate { it.id to it.kind },
        )
        val out = assertNotNull(Emitter.emit(source, temporary.newFolder().toPath()).getOrNull())
        val pack = assertNotNull(TitlePack.decode(Files.readAllBytes(out.resolve("title.pack"))).getOrNull())
        for ((id, path) in mapOf("gate" to CLIP, "room" to PLACE, "street" to BENCH)) {
            val hash = digest(Files.readAllBytes(root.resolve(path)))
            assertEquals(hash, pack.assets[id])
            assertEquals(hash, digest(Files.readAllBytes(out.resolve("assets/$hash"))))
        }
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
                BENCH to listOf(media("tone.ogg").let { it.copyOf(it.size.dec()) }, whole),
            )
        for ((path, samples) in broken) {
            for (bytes in samples) assertRefused(ProblemCode.ASSET_INVALID, path, bytes)
        }
    }

    @Test fun aFileOverItsOwnLimitStopsTheTitle() {
        val room = media("triangle.glb")
        assertRefused(ProblemCode.ASSET_TOO_LARGE, PLACE, room.copyOf(PLACE_LIMIT.inc()))
        assertRefused(ProblemCode.ASSET_TOO_LARGE, CLIP, movie(CLIP_LIMIT))
        assertRefused(ProblemCode.ASSET_TOO_LARGE, BENCH, media("tone.ogg") + page(BENCH_EXTRA))
        val full = title()
        Files.write(full.resolve(PLACE), room.copyOf(PLACE_LIMIT))
        Files.write(full.resolve("assets/clip/e1/gate.large.mp4"), movie(CLIP_LIMIT))
        val problems = AssetManifest.collect(read(full)).problems
        assertTrue(problems.none { it.code == ProblemCode.ASSET_TOO_LARGE && it.ref != null })
    }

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
        put(root, "assets/clip/e1/gate.large.mp4", movie(HEAD))
        put(root, PLACE, media("triangle.glb"))
        put(root, BENCH, media("tone.ogg"))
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
        const val PLACE = "assets/place/room.glb"
        const val BENCH = "assets/bench/e1/street.ogg"
        const val NONE = 0
        const val HEAD = 8
        const val LONG_FORM = 1
        const val LONG_HEAD = 16L
        const val PLACE_LIMIT = 3 * 1024 * 1024
        const val CLIP_LIMIT = 8 * 1024 * 1024
        const val BENCH_EXTRA = 400
    }
}
