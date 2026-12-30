package studio.script.cli

import studio.script.model.seal.BuildMark
import studio.script.model.seal.DoorPlace
import studio.script.model.seal.Invitation
import studio.script.model.seal.KeyRing
import studio.script.model.seal.SealStatement
import studio.script.model.seal.SealVerdict
import studio.script.model.seal.SealedFolder
import studio.script.model.seal.TrustedKeys
import java.io.FileNotFoundException
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec

/** The practice title, sealed for one guest with a key that lives as long as this object. */
internal class SealedPractice(
    val signer: KeyPair = key(),
    through: String = PracticeTitle.SECOND,
) {
    val released = PracticeTitle.folder.releasedThrough(through)
    val build: Map<String, ByteArray> = released.seal(listOf(guest), signer)

    private val title get() = released.folder.pack.manifest.id

    /** Where a file of the title lies in this build. Only a guest can work it out. */
    fun place(path: String): String {
        val door = checkNotNull(SealStatement.read(build.getValue(SealStatement.FILE))).doors.single()
        return checkNotNull(KeyRing.open(door, doorKey, title)).place(path)
    }

    /** What a phone that trusts [signer] makes of these files: the fault, or the first file that does not open, or nothing. */
    fun refusal(files: Map<String, ByteArray>): String? {
        val trusted = TrustedKeys.read(checkNotNull(TrustedKeys.line(signer.public)))
        val folder = SealedFolder(title, trusted) { files[it] ?: throw FileNotFoundException(it) }
        val verdict = folder.open { door -> doorKey.takeIf { door.number == guest.invitation.door } }
        return when (verdict) {
            is SealVerdict.Refused -> {
                verdict.why.name
            }

            is SealVerdict.Locked -> {
                LOCKED
            }

            is SealVerdict.Open -> {
                released.folder.files.keys
                    .firstOrNull { verdict.read(it) == null }
            }
        }
    }

    companion object {
        const val LOCKED = "LOCKED"
        private const val DOOR = 1
        val guest =
            Guest(
                BuildMark.create(
                    ByteArray(BuildMark.LENGTH) {
                        it.toByte()
                    },
                ),
                Invitation.create(DOOR, ByteArray(Invitation.RANDOM_BYTES)),
            )
        private val doorKey by lazy {
            guest.invitation.keyFor(DoorPlace(PracticeTitle.folder.pack.manifest.id, guest.invitation.door, guest.mark))
        }

        fun key(): KeyPair =
            KeyPairGenerator
                .getInstance("EC")
                .apply {
                    initialize(ECGenParameterSpec("secp256r1"))
                }.generateKeyPair()
    }
}
