package studio.script.model.seal

import java.security.spec.KeySpec
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * What an invited player is given: sixteen signs in four groups. Two digits say which door of the build is his, thirteen
 * signs are the key to it (65 bits), and the last one finds a slip of the finger before any work is done.
 *
 * The build itself never holds a code. It holds the rings of keys, each wrapped under the key of one door.
 */
public class Invitation private constructor(
    private val signs: String,
) {
    public val door: Int get() = signs.take(DOOR_SIGNS).toInt()

    /** As it is passed on: `07K7-QF2M-9XAB-CDE4`. */
    public val shown: String get() = Signs.grouped(signs)

    /**
     * The key of this door. It is slow on purpose (about a third of a second on a small phone) and is made once, when the
     * player comes in: the phone keeps the key and forgets the code. The same invitation gives the same key in every
     * later build of the title, so the next build opens by itself.
     */
    public fun keyFor(place: DoorPlace): ByteArray {
        val spec: KeySpec = PBEKeySpec(signs.drop(DOOR_SIGNS).toCharArray(), place.salt(), ROUNDS, KEY_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    override fun toString(): String = "Invitation(door=$door)"

    /** What a typed text is, so that three different mistakes get three different sentences. */
    public sealed interface Reading {
        public data class Whole(
            val invitation: Invitation,
        ) : Reading

        /** Not yet sixteen signs, and nothing wrong so far. */
        public data class Unfinished(
            val signs: Int,
        ) : Reading

        /** Sixteen signs that no invitation has: one of them is mistyped, or two changed places. */
        public data object Slip : Reading
    }

    public companion object {
        public const val LENGTH: Int = 16
        public const val RANDOM_BYTES: Int = 13
        public const val DOORS: Int = 99
        private const val FIRST_DOOR = 1
        private const val DOOR_SIGNS = 2
        private const val CHECK_SIGNS = 1
        private const val NO_DOOR = "00"
        private const val ROUNDS = 100_000
        private const val KEY_BITS = 256

        public fun of(raw: String): Invitation? = (read(raw) as? Reading.Whole)?.invitation

        public fun read(raw: String): Reading {
            val signs = Signs.clean(raw)
            val fine = signs.length <= LENGTH && Signs.known(signs) && signs.take(DOOR_SIGNS).all(Char::isDigit)
            return when {
                !fine -> Reading.Slip
                signs.length < LENGTH -> Reading.Unfinished(signs.length)
                signs.last() != Signs.check(signs.dropLast(CHECK_SIGNS)) || signs.startsWith(NO_DOOR) -> Reading.Slip
                else -> Reading.Whole(Invitation(signs))
            }
        }

        /** Finds the code in a whole pasted message, or nothing if there is none or more than one. */
        public fun find(message: String): Invitation? {
            val found = mutableMapOf<String, Invitation>()
            var match = written.find(message)
            while (match != null) {
                val invitation = of(match.value)
                if (invitation != null) found[invitation.signs] = invitation
                // An ordinary word of four letters may stand before the code, so a miss moves on by one sign only.
                val end = if (invitation == null) match.range.first else match.range.last
                match = written.find(message, end.inc())
            }
            return found.values.singleOrNull()
        }

        /** The caller brings [RANDOM_BYTES] random bytes: this module makes no randomness of its own. */
        public fun create(
            door: Int,
            random: ByteArray,
        ): Invitation {
            require(door in FIRST_DOOR..DOORS)
            val body = door.toString().padStart(DOOR_SIGNS, '0') + Signs.write(random, RANDOM_BYTES)
            return Invitation(body + Signs.check(body))
        }

        private val written =
            Regex("""(?<![0-9A-Za-z])[0-9A-Za-z]{4}(?:[ \u00a0\u2010-\u2015-]{0,3}[0-9A-Za-z]{4}){3}(?![0-9A-Za-z])""")
    }
}
