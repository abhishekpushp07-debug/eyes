package studio.platform

import android.content.Context
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import studio.kernel.TitleId
import studio.platform.seal.DoorKeys
import studio.platform.seal.PhoneVault
import studio.script.model.seal.Door
import studio.script.model.seal.Invitation
import studio.testkit.TestDispatchers
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
public class DoorKeysTest {
    private val app: Context = RuntimeEnvironment.getApplication()
    private val title = PracticeFolder.ID
    private val door = Door(PracticeFolder.DOOR, "7QF2M9XA", "ring")
    private val key = "a key of thirty-two bytes, or so".encodeToByteArray()
    private val folder = File(app.noBackupFilesDir, "doors")
    private val vault = PracticeVault()

    private fun nextStart() = DoorKeys(folder, vault)

    @Test
    public fun aKeyIsKeptReadBackAndForgotten() {
        assertNull(nextStart().key(title, door))
        assertTrue(nextStart().keep(title, door, key))
        assertContentEquals(key, nextStart().key(title, door))
        assertNull(nextStart().key(title, door.copy(mark = "7QF2M9XB")))
        assertNull(nextStart().key(TitleId("other"), door))
        val files = folder.walk().filter(File::isFile).toList()
        assertFalse(
            files
                .single()
                .readBytes()
                .decodeToString()
                .contains(key.decodeToString()),
        )

        val phone = nextStart()
        assertNotNull(phone.key(title, door))
        phone.forget(title)
        assertNull(phone.key(title, door))
        assertFalse(phone.lost(title))
        assertEquals(emptyList(), folder.walk().filter(File::isFile).toList())
    }

    @Test
    public fun whatCannotBeReadIsAskedForAgain() {
        nextStart().keep(title, door, key)
        val file = folder.walk().single(File::isFile)
        val good = file.readBytes()
        val ways =
            listOf<() -> Unit>(
                { file.writeBytes(good.copyOf(PracticeFolder.DOOR)) },
                { file.writeBytes(byteArrayOf()) },
                { vault.phone = vault.phone.inc() },
                { vault.works = false },
            )
        for (way in ways) {
            file.writeBytes(good)
            way()
            val phone = nextStart()
            assertNull(phone.key(title, door))
            assertTrue(phone.lost(title))
            phone.keep(title, door, key)
            assertFalse(phone.lost(title))
        }
    }

    @Test
    public fun aPhoneWithoutAKeyStoreLetsHimPlayThisTime() {
        vault.works = false
        val phone = nextStart()
        assertFalse(phone.keep(title, door, key))
        assertContentEquals(key, phone.key(title, door))
        assertNull(nextStart().key(title, door))
        // There is no Android key store on this computer: the real vault has to say so and not to throw.
        assertNull(PhoneVault.close(key, "here"))
        assertNull(PhoneVault.open(key, "here"))
    }

    /** The whole folder is what counts: whatever else lies in the app's storage goes into the backup of the phone. */
    @Test
    public fun theyLieWhereNoBackupLooks() {
        val file = File(app.noBackupFilesDir, "doors/$title/${door.mark}")
        checkNotNull(file.parentFile).mkdirs()
        file.writeBytes(key)
        val phone = DoorKeys(app)
        assertNull(phone.key(title, door))
        assertTrue(phone.lost(title), "it has looked there")
    }

    @Test
    public fun aPhoneThatCouldNotKeepTheKeySaysSoTheNextTime() {
        vault.works = false
        nextStart().keep(title, door, key)
        assertEquals(
            listOf(NOTHING),
            folder
                .walk()
                .filter(File::isFile)
                .map(File::length)
                .toList(),
            "no key in clear",
        )
        val phone = nextStart()
        assertNull(phone.key(title, door))
        assertTrue(phone.lost(title), "he was in before, and is asked again with a sentence of its own")
    }

    @Test
    public fun aKeyThatIsKeptAlreadyOutlivesAStoreThatFails() {
        assertTrue(nextStart().keep(title, door, key))
        vault.works = false
        assertFalse(nextStart().keep(title, door, key))
        vault.works = true
        assertContentEquals(key, nextStart().key(title, door))
    }

    @Test
    public fun oneInvitationOpensThisBuildAndTheNext(): Unit =
        runTest {
            val studio = PracticeFolder(app)
            studio.install(studio.sealed(studio.plain(SECOND)))
            val dispatchers = TestDispatchers(testScheduler).dispatchers
            val first = AssetPackSource(app, dispatchers, release = false, studio.seal(null, nextStart()))
            val stranger = Invitation.create(PracticeFolder.DOOR, ByteArray(Invitation.RANDOM_BYTES))
            assertFalse(first.admit(title, stranger))
            assertNotNull(first.lock(title))
            assertFailsWith<IllegalStateException> {
                first.admit(
                    title,
                    studio.invitation,
                ) { error("the phone went off") }
            }
            assertNotNull(first.lock(title), "what he says is written before the door counts as open")
            assertTrue(first.admit(title, studio.invitation))
            assertNotNull(first.title(title).getOrNull())
            assertTrue(first.admit(title, studio.invitation), "the right code is right on an open door too")
            assertFalse(first.admit(title, stranger))

            studio.install(studio.sealed(studio.plain(SECOND.inc())))
            val next = AssetPackSource(app, dispatchers, release = false, studio.seal(null, nextStart()))
            assertEquals(
                SECOND.inc(),
                next
                    .title(title)
                    .getOrNull()
                    ?.manifest
                    ?.version,
            )
        }

    private companion object {
        const val SECOND = 2
        const val NOTHING = 0L
    }
}
