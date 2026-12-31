package studio.panel

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.script.model.seal.BuildMark
import studio.script.model.seal.Invitation

@Serializable
public enum class PanelLanguage {
    @SerialName("hinglish")
    HINGLISH,

    @SerialName("hindi")
    HINDI,

    @SerialName("english")
    ENGLISH,
}

/** What lets a guest in, and by what his build is known. The same three things stand in the list a build is sealed for. */
@Serializable
public data class PanelDoor(
    val number: Int,
    val mark: String,
    val code: String,
    /** When it was given out. */
    val day: PanelDay,
) {
    /** Exactly as it was given out: a book in which one sign is wrong has to be noticed, not read kindly. */
    internal fun isSound(): Boolean =
        Invitation.of(code)?.let { it.shown == code && it.door == number } == true &&
            BuildMark.of(mark)?.shown == mark
}

/** One invited player. The [name] is whatever the owner calls him: no real one is needed, and it stands nowhere else. */
@Serializable
public data class PanelGuest(
    val name: String,
    val phone: String,
    val language: PanelLanguage,
    val door: PanelDoor,
    val yes: PanelYes = PanelYes(),
)

/**
 * Who is in the panel of one season of one title. It is the only place where a name meets a mark and a code, and it lies
 * in the owner's private folder. Whoever leaves is taken out whole; only the number of those who left stays.
 */
@Serializable
public data class PanelBook(
    val cap: Int = CAP,
    /** Doors are counted on and never given again, so an old build cannot let a new guest in, or the other way round. */
    val lastDoor: Int = NONE,
    val left: Int = NONE,
    val guests: List<PanelGuest> = emptyList(),
) {
    public val full: Boolean get() = guests.size >= cap
    public val outOfDoors: Boolean get() = lastDoor >= Invitation.DOORS

    /** Without the reviewer of the store, who has a door like everybody else and is nobody's player. */
    public val players: List<PanelGuest> get() = guests.filterNot { it.name.equals(STORE, ignoreCase = true) }

    /** The book with one guest more, the last in the list. Nothing when it is [full], [outOfDoors] or has the [name]. */
    public fun invite(
        name: String,
        phone: String,
        language: PanelLanguage,
        day: PanelDay,
        random: (Int) -> ByteArray,
    ): PanelBook? {
        if (full || outOfDoors || guests.any { it.name.equals(name, ignoreCase = true) }) return null
        val number = lastDoor.inc()
        val taken = guests.map { it.door.mark }
        val mark = generateSequence { BuildMark.create(random(BuildMark.LENGTH)).shown }.first { it !in taken }
        val code = Invitation.create(number, random(Invitation.RANDOM_BYTES)).shown
        val guest = PanelGuest(name, phone, language, PanelDoor(number, mark, code, day))
        return copy(lastDoor = number, guests = guests + guest)
    }

    public fun without(guest: PanelGuest): PanelBook = copy(left = left.inc(), guests = guests - guest)

    /** By name, number of the door, mark, or code. A code is also found in the middle of a message. */
    public fun find(text: String): PanelGuest? {
        val sought = text.trim()
        val code = (Invitation.of(sought) ?: Invitation.find(sought))?.shown
        val mark = BuildMark.of(sought)?.shown
        return guests.find { it.name.equals(sought, ignoreCase = true) }
            ?: guests.find { it.door.number == sought.toIntOrNull() || it.door.mark == mark || it.door.code == code }
    }

    /** Which yes each guest has given stands in the files they handed in, and the last word he is known to have said counts. */
    public fun heard(files: List<PanelFile>): PanelBook {
        val said = files.groupBy({ it.mark.shown }, { it.yes })
        val nothing = PanelYes()
        return copy(
            guests = guests.map { it.copy(yes = PanelYes.last(said[it.door.mark].orEmpty() + it.yes - nothing)) },
        )
    }

    public fun text(): String = json.encodeToString(serializer(), this)

    private fun isSound(): Boolean =
        cap in ONE..Invitation.DOORS && left >= NONE &&
            guests.all {
                it.door.isSound() && it.door.number <= lastDoor
            } &&
            listOf<(PanelGuest) -> Any>({ it.name.trim() }, { it.door.number }, { it.door.mark }).all { key ->
                guests.distinctBy(key).size == guests.size
            }

    public companion object {
        public const val CAP: Int = 30

        /** The name under which `round-store.md` has the owner invite the reviewer of the store. */
        public const val STORE: String = "store"
        private const val NONE = 0
        private const val ONE = 1
        private val json =
            Json {
                prettyPrint = true
                encodeDefaults = true
                explicitNulls = false
            }

        /**
         * Nothing for a book that is damaged or was written by a later version. Whoever calls this leaves such a file as
         * it is: to write over it would lose people who hold a build.
         */
        public fun read(text: String): PanelBook? =
            try {
                json.decodeFromString(serializer(), text).takeIf { it.isSound() }
            } catch (_: IllegalArgumentException) {
                null
            }
    }
}
