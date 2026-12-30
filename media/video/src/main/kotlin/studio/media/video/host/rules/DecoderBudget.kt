package studio.media.video.host.rules

private const val STILLS_ONLY = 0
private const val ONE_FILM = 1
private const val TWO_FILMS = 2

/** Phones sold with 1 GB report less than this, phones sold with 2 GB more. */
private const val FILM_BYTES = 1_500_000_000L

/** Phones sold with 4 GB report less than this, phones sold with 6 GB more. */
private const val TWO_FILMS_BYTES = 5_000_000_000L

/**
 * How many films may move at once on this phone, for [StudioVideo.permit]. [tier] is what `deviceTierName` says, and a
 * name nobody knows counts as weak; [ramBytes] is what the phone reports as its whole memory. The borders lie where no
 * phone is, so that two of the same kind never differ. With 4 GB two takes are one film and one row of stills.
 */
public fun decoderBudget(
    tier: String,
    ramBytes: Long,
): Int =
    when {
        ramBytes < FILM_BYTES -> STILLS_ONLY
        ramBytes < TWO_FILMS_BYTES || tier !in STRONG -> ONE_FILM
        else -> TWO_FILMS
    }

/**
 * Whether the camera in front of a wall may move. A weak phone draws every camera from its stills, as the lanes are
 * drawn everywhere: a wall asks for whole minutes and for cameras, which stills show as well, and it holds the pictures
 * of all its films already. That stays so until a weak phone has been measured (decision 95). A film he watches alone
 * keeps what [decoderBudget] lends it.
 */
public fun wallMoves(tier: String): Boolean = tier in STRONG

private val STRONG = setOf("STANDARD", "HIGH")
