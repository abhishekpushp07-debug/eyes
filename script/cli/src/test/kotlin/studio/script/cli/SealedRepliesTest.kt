package studio.script.cli

import org.junit.Test
import studio.panel.PanelLine
import studio.panel.PanelReply
import studio.script.model.seal.DoorPlace
import studio.script.model.seal.SealVerdict
import studio.script.model.seal.SealedFolder
import studio.script.model.seal.SealedPack
import studio.script.model.seal.TrustedKeys
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class SealedRepliesTest {
    private val store = ThrowawayStore()
    private val compiled = PracticeTitle.compiled()
    private val out = Files.createTempDirectory("sealed-")
    private val build = out.resolve("mini")
    private val guest = SealedPractice.guest
    private val doors = private("${guest.invitation.door} ${guest.mark.shown} ${guest.invitation.shown}")

    @Test
    fun theRepliesLieInTheBuildUnderTheKeyOfTheTitle() {
        val replies =
            listOf(reply("It was the clock. \"Look\" again."), reply("Nell means the gate.").copy(until = LATER))
        val (code, printed) = seal(PanelReply.write(replies))
        assertEquals(SUCCESS, code, printed)
        assertContains(printed, "2 replies")
        val sealed = Files.readAllBytes(build.resolve(PanelReply.FILE))
        assertEquals(SealedPack.TITLE_SLOT, SealedPack.read(sealed)?.slot)
        val title = PracticeTitle.folder.pack.manifest.id
        val verdict =
            SealedFolder(title, TrustedKeys.read(store.trustedLine)) { Files.readAllBytes(build.resolve(it)) }
                .open { door -> guest.invitation.keyFor(DoorPlace(title, door.number, guest.mark)) }
        assertIs<SealVerdict.Open>(verdict)
        assertEquals(replies, PanelReply.read(checkNotNull(verdict.read(PanelReply.FILE)).decodeToString()))
        assertContains(checkNotNull(verdict.read(INDEX)).decodeToString(), "\"path\":\"${PanelReply.FILE}\"")
    }

    @Test
    fun aListWithoutAReplyIsRefused() {
        val whole = PanelReply.write(listOf(reply("Look again.")))
        for (text in listOf("", "[]", "no list", whole.removeSuffix("]"), whole.replace("\"clock\"", "\"hour\""))) {
            refused(seal(text), "no reply", text)
        }
        val file = Files.write(Files.createTempFile("replies-", ".json"), "\u00ff".toByteArray(Charsets.ISO_8859_1))
        refused(call("--doors", doors, "--replies", "$file"), "no reply")
    }

    @Test
    fun aReplyToAnEpisodeThatIsNotReleasedIsRefused() {
        val fine = reply("Look again.")
        val later = fine.copy(at = fine.at.copy(episode = NEXT))
        refused(seal(PanelReply.write(listOf(fine, later))), "Reply 2 ")
        refused(seal(PanelReply.write(listOf(fine.copy(at = fine.at.copy(season = NEXT))))), "Reply 1 ")
        assertEquals(SUCCESS, seal(PanelReply.write(listOf(fine, later)), through = "s1/e02").first)
    }

    @Test
    fun aReplyThatQuotesALaterLineIsRefusedAndTheLineIsNotPrinted() {
        val fine = reply("Read it once more: someone just returned the book we lost last year.")
        val quote = reply("Wait for it.\n\"A machine is FEEDING  pages into the slot\", she says.")
        val list = PanelReply.write(listOf(fine, quote))
        val told = seal(list)
        refused(told, "Reply 2 ")
        assertFalse("machine" in told.second, told.second)
        assertEquals(SUCCESS, seal(list, through = "s1/e02").first)
    }

    /** They speak to invited players. An ordinary release has nobody to answer, and there they would stand in clear. */
    @Test
    fun repliesNeedDoorsAndAPlaceOutsideEveryRepository() {
        val text = PanelReply.write(listOf(reply("Look again.")))
        refused(call("--doors", "none", "--replies", private(text)), "sealed")
        val checkout = Files.createTempDirectory("checkout-")
        Files.createDirectories(checkout.resolve(".git"))
        val file = Files.writeString(checkout.resolve("replies.json"), text)
        refused(call("--doors", doors, "--replies", "$file"), "git work tree")
    }

    private fun reply(text: String) = PanelReply(PanelLine(ONE, ONE, LINE, EDITION), clock = "23:58", text = text)

    private fun private(text: String): String = Files.writeString(Files.createTempFile("private-", ""), text).toString()

    private fun refused(
        call: Pair<Int?, String>,
        why: String,
        of: String = why,
    ) {
        val (code, printed) = call
        assertEquals(CONTENT_ERROR, code, "$of: $printed")
        assertTrue(why in printed, "$of: $printed")
        assertEquals(printed, printed.lines().single())
        assertFalse(Files.exists(build))
    }

    private fun seal(
        replies: String,
        through: String = "s1/e01",
    ) = call("--doors", doors, "--replies", private(replies), through = through)

    private fun call(
        vararg words: String,
        through: String = "s1/e01",
    ): Pair<Int?, String> {
        val sink = ByteArrayOutputStream()
        val all = arrayOf("seal", "$compiled", "--through", through, "--out", "$out", "--draft", "a test", *words)
        val code = panelCommand(all, Fixtures.repoRoot(), PrintStream(sink), store::environment)
        return code to sink.toString().trim()
    }

    private companion object {
        const val ONE = 1
        const val NEXT = 2
        const val LINE = 14
        const val LATER = 18
        const val EDITION = 0xabcdef
    }
}
