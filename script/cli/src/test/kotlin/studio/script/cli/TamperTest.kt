package studio.script.cli

import org.junit.Test
import studio.script.model.seal.PackSignature
import studio.script.model.seal.SealFault
import studio.script.model.seal.SealStatement
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Ten ways to change a sealed build on its way to a tester. Each is stopped by its own wall, before a line is given out. */
internal class TamperTest {
    private val sealed = SealedPractice()
    private val build = sealed.build
    private val picture = ASSETS + PracticeTitle.digest("lobby-map")

    @Test
    fun theUntouchedBuildOpens() {
        assertNull(sealed.refusal(build))
    }

    @Test
    fun aFlippedByteInAnEpisode() = refused(EPISODE, EPISODE to build.getValue(EPISODE).flipped())

    @Test
    fun twoEpisodesSwapped() = refused(EPISODE, EPISODE to build.getValue(NEXT), NEXT to build.getValue(EPISODE))

    @Test
    fun anEpisodeOfAnOlderEdition() = refused(EPISODE, EPISODE to SealedPractice(sealed.signer).build.getValue(EPISODE))

    @Test
    fun aPlainPackInPlaceOfASealedOne() = refused(EPISODE, EPISODE to PracticeTitle.folder.files.getValue(EPISODE))

    @Test
    fun aChangedIndex() = refused(SealFault.WRONG_INDEX.name, INDEX to build.getValue(INDEX).flipped())

    @Test
    fun aChangedStatement() =
        refused(
            SealFault.BAD_SIGNATURE.name,
            SealStatement.FILE to statement { it.copy(version = it.version.inc()) },
        )

    @Test
    fun anotherMarkOnADoor() {
        val moved = statement { it.copy(doors = it.doors.map { door -> door.copy(mark = "ZZZZZZZZ") }) }
        refused(SealFault.BAD_SIGNATURE.name, SealStatement.FILE to moved)
        // Even the owner's own key cannot give a ring to another mark: it opens for nobody.
        refused(SealedPractice.LOCKED, SealStatement.FILE to moved, signature(moved))
    }

    @Test
    fun theSignatureOfAnotherKey() {
        val strange = PackSignature.sign(build.getValue(SealStatement.FILE), SealedPractice.key()).encode()
        refused(SealFault.UNKNOWN_KEY.name, SealStatement.SIGNATURE_FILE to strange)
    }

    @Test
    fun bothSealFilesDeleted() {
        val open = PracticeTitle.folder.files + (INDEX to PracticeTitle.folder.index())
        assertEquals(SealFault.UNSIGNED.name, sealed.refusal(build - SealStatement.FILE - SealStatement.SIGNATURE_FILE))
        assertEquals(SealFault.UNSIGNED.name, sealed.refusal(open))
    }

    @Test
    fun aCutPicture() {
        val place = sealed.place(picture)
        refused(picture, place to build.getValue(place).run { copyOf(size.dec()) })
    }

    private fun refused(
        why: String,
        vararg changes: Pair<String, ByteArray>,
    ) = assertEquals(why, sealed.refusal(build + changes))

    private fun statement(change: (SealStatement) -> SealStatement): ByteArray =
        change(checkNotNull(SealStatement.read(build.getValue(SealStatement.FILE)))).encode()

    private fun signature(statement: ByteArray) =
        SealStatement.SIGNATURE_FILE to PackSignature.sign(statement, sealed.signer).encode()

    private fun ByteArray.flipped() = copyOf().also { it[size.dec()] = it.last().inc() }

    private companion object {
        const val EPISODE = "${PracticeTitle.FIRST}.pack"
        const val NEXT = "${PracticeTitle.SECOND}.pack"
    }
}
