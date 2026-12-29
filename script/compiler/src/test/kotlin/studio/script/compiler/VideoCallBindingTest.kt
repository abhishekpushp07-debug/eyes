package studio.script.compiler

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.story.VideoCall
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

internal class VideoCallBindingTest {
    @get:Rule val folder = TemporaryFolder()

    private val fixture by lazy { CallFixture(folder.root.toPath()) }

    private fun compile(
        binding: String,
        cast: String = FILMED,
        script: String = SCRIPT,
    ): CompiledCalls {
        val clips = Files.createDirectories(folder.root.toPath().resolve("assets/clip/e1"))
        val film = checkNotNull(javaClass.getResourceAsStream("/film/plain.small.mp4")).use { it.readBytes() }
        for (name in listOf(WAITS, HELLO)) Files.write(clips.resolve("$name.mp4"), film)
        return fixture.compile(script, binding, CallFixture.CALLS_APP, cast)
    }

    /** One mistake, one message with our code, and what the writer reads. */
    private fun refusal(
        binding: String,
        cast: String = FILMED,
        script: String = SCRIPT,
    ): String {
        val error = compile(binding, cast, script).errors.single()
        assertEquals(ProblemCode.BIND_CALL_INVALID, error.code, error.message)
        return error.message
    }

    private fun CompiledCalls.at(text: String): Int =
        pack.ops.indexOfFirst { ((it as? Op.Say)?.body as? Body.Text)?.text?.startsWith(text) == true }

    @Test
    fun aFilmedCallStandsInThePackWithTheLengthOfItsClips() {
        val bound = compile(FILM + piece("Dekha?", "ravi-later"))
        assertEquals(emptyList(), bound.errors)
        val call = bound.calls.single()
        assertEquals(true, call.kept)
        val pieces =
            listOf(
                VideoCall.Piece(call.opensAt, AssetId(WAITS), loop = true, lengthMs = ONE_SECOND),
                VideoCall.Piece(bound.at("Dikh"), AssetId(HELLO), lengthMs = ONE_SECOND),
                VideoCall.Piece(bound.at("Dekha?"), AssetId("ravi-later"), lengthMs = UNKNOWN),
            )
        assertEquals(VideoCall(AssetId("ravi-still"), pieces), call.video)
    }

    @Test
    fun theFilmedCallIsTheSameStoryAsThePlainOne() {
        val plain = compile("")
        val bound = compile(FILM)
        assertEquals(plain.pack.ops, bound.pack.ops)
        assertEquals(plain.pack.interactions, bound.pack.interactions)
        assertEquals(plain.pack.header.structureHash, bound.pack.header.structureHash)
        assertNotEquals(plain.pack.direction, bound.pack.direction)
        assertNull(plain.film)
    }

    @Test
    fun aCallIsKeptWithoutAnyFilm() {
        for (at in listOf(RING, line("Yeh dekho"))) {
            val bound = compile("[[call]]\nat = '$at'\nkept = true\n", CallFixture.CAST)
            assertEquals(emptyList(), bound.errors)
            assertEquals(true, bound.calls.single().kept, at)
            assertNull(bound.calls.single().video)
            assertNull(bound.film)
        }
        assertEquals(false, compile("").calls.single().kept)
    }

    @Test
    fun aNewMoodMayBeginWithHisTurn() {
        val mood = "[[call.piece]]\nat = \"Reply\"\nclip = \"ravi-hopes\"\nloop = true\n"
        val bound = compile(FILM + mood)
        assertEquals(emptyList(), bound.errors)
        val pieces =
            bound.calls
                .single()
                .video
                ?.pieces
                .orEmpty()
        assertEquals(bound.pack.ops.indexOfFirst { it is Op.Ask }, pieces.last().at)
    }

    @Test
    fun aBlockBelongsToOneCallThatWasAnswered() {
        assertContains(refusal("[[call]]\nat = '${line("Pahunch")}'\nkept = true\n"), "answered")
        assertContains(refusal("[[call]]\nat = 'event(\"Calling\")'\nkept = true\n"), "answered")
        assertContains(refusal(FILM + "[[call]]\nat = '${line("Phir")}'\nkept = true\n"), "two blocks")
    }

    @Test
    fun aPieceStandsInsideItsCallAndAloneOnItsLine() {
        assertContains(refusal(FILM + piece("Ghar", "ravi-after")), "outside the call")
        assertContains(refusal(FILM + piece("Dikh", "ravi-again")), "One clip")
        assertContains(refusal(FILM + piece("Dekh raha", "ravi-listens")), "Nobody speaks")
        assertContains(refusal(FILM + "[[call.piece]]\nat = '${line("Phir")}'\n"), "'clip'")
    }

    @Test
    fun aFaceWaitsWhereverThePlayerThinks() {
        val faceless = "[[call]]\nat = '$RING'\nstill = \"ravi-still\"\n" + piece("Dikh", HELLO)
        assertContains(refusal(faceless), "line 8")
    }

    @Test
    fun noForkLiesInsideAPiece() {
        val first = piece("Ek baat", "ravi-tells")
        assertContains(refusal(FILM + first, script = FORKED), "line 17")
        val both = FILM + first + piece("Tumne", "ravi-saw") + piece("Phir", "ravi-bye")
        assertEquals(emptyList(), compile(both, script = FORKED).errors)
    }

    @Test
    fun aFilmedCallHasAStill() {
        assertContains(refusal(FILM.replace("still = \"ravi-still\"\n", "")), "'still'")
        assertContains(refusal("[[call]]\nat = '$RING'\nstill = \"No Such Name\"\n"), "'still'")
    }

    @Test
    fun nobodyIsFilmedWithoutTheOwnersYes() {
        assertContains(refusal(FILM, CallFixture.CAST), "Ravi Kumar")
        assertContains(refusal(FILM, FILMED.replace("filmed = true", "filmed = \"soon\"")), "Ravi Kumar")
        assertContains(refusal(FILM, FILMED.replace("filmed = true", "filmed = false")), "Ravi Kumar")
        val picture = "[[call]]\nat = '$RING'\nstill = \"ravi-still\"\n"
        assertEquals(emptyList(), compile(picture, CallFixture.CAST).errors, "A picture is not a film")
    }

    @Test
    fun everyFileOfTheCallIsNamedToThePlayersPhone() {
        val bound = compile(FILM.replace("kept", "alt = \"Ravi on a bench\"\nkept") + piece("Dekha?", "ravi-later"))
        val refs = bound.pack.header.assetRefs
        assertEquals(listOf("ravi-still", WAITS, HELLO, "ravi-later"), refs.map { it.id })
        assertEquals(listOf("image", "clip", "clip", "clip"), refs.map { it.kind })
        assertEquals(listOf(true, false, false, true), refs.map { it.placeholder })
        assertEquals("Ravi on a bench", refs.first().picture?.alt)
        assertEquals(emptyList(), bound.problems.filter { it.code == ProblemCode.ASSET_UNUSED })
        val missing = bound.problems.filter { it.code == ProblemCode.ASSET_MISSING }
        assertEquals(setOf(Severity.WARNING), missing.map { it.severity }.toSet(), "A still stands in for the clip")
    }

    @Test
    fun theSecondsOfFilmAreListedForEachRoad() {
        val bound = compile(FILM + piece("Dekha?", WAITS) + piece("Phir", "ravi-later"))
        val told = checkNotNull(bound.film)
        assertContains(told, "s1 e1 Ravi Kumar, line 6: 1 to 2 seconds of film on a road")
        assertContains(told, "2 seconds in 3 clips, 1 without a length")
    }

    @Test
    fun aWordOfTheWrongKindIsRefusedWhereItIsRead() {
        val wrong = compile("[[call]]\nat = '$RING'\nkept = \"yes\"\n")
        assertEquals(listOf(ProblemCode.BIND_INVALID), wrong.errors.map { it.code })
        assertEquals(
            JsonPrimitive(true),
            compile(FILM)
                .pack.direction.entries
                .single { "call." in it.key }
                .value["kept"],
        )
    }

    private companion object {
        const val ONE_SECOND = 1_000L
        const val UNKNOWN = 0L
        const val WAITS = "ravi-waits"
        const val HELLO = "ravi-hello"
        const val RING = "event(\"Incoming video\")"
        val FILMED = CallFixture.CAST.replace("name = \"Ravi Kumar\"", "name = \"Ravi Kumar\"\nfilmed = true")

        fun line(text: String) =
            (if (text in setOf("Pahunch", "Ghar")) "ravi" else "call-ravi").let { "message($it, \"$text\")" }

        fun piece(
            text: String,
            clip: String,
        ) = "[[call.piece]]\nat = '${line(text)}'\nclip = \"$clip\"\n"

        val FILM =
            """
            [[call]]
            at = '$RING'
            still = "ravi-still"
            kept = true
            [[call.piece]]
            at = '$RING'
            clip = "$WAITS"
            loop = true

            """.trimIndent() + piece("Dikh", HELLO)
        val SCRIPT =
            """
            = EP 1 | Ek | 2 Jan 2030 | Ravi video par hai aur koi use dekh raha hai.
            @ Ravi
            15:10 Ravi: Pahunch gaye?
            * Incoming video call · Ravi
            @ CALL · Ravi
            15:11 Ravi: Dikh raha hoon?
            15:11 Ravi: Yeh dekho.
            ? Reply
            - [ok] Haan. => Ravi: "Theek." {HAAN}
            - [ok] Nahin. => Ravi: "Achha." {NAHIN}
            % IF HAAN | he can see him
            15:12 Ravi: Dekha?
            % END
            15:12 ME: Dekh raha hoon.
            15:13 Ravi: Phir milte hain.
            * Video call ended · Ravi · 0 min 52 sec
            @ Ravi
            * Calling · Ravi · ringing
            * Voice call ended · Ravi · 0 min 18 sec · it rang out
            15:20 Ravi: Ghar pahunch gaya.
            ! Kal.
            """.trimIndent()
        val FORKED =
            SCRIPT.replace(
                "15:13 Ravi: Phir",
                "15:13 Ravi: Ek baat.\n% IF HAAN | he saw it\n15:13 Ravi: Tumne dekha.\n% END\n15:13 Ravi: Phir",
            )
    }
}
