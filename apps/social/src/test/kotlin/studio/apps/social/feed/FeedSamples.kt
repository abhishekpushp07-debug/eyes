package studio.apps.social.feed

import kotlinx.collections.immutable.persistentListOf
import studio.kernel.AssetId

/** Invented posts of people with dull names. Numeric literals are scenario inputs. */
@Suppress("MagicNumber")
internal object FeedSamples {
    private const val DAY = "Yesterday"
    private const val EARLIER = "13 Mar 2030"
    val ann = Person("ann", "Ann Verghese", AssetId("img/person"))
    val ben = Person("ben", "Ben", AssetId("img/person"))
    val mira = Person("mira", "Mira")
    val table = Picture(AssetId("img/table"), 1.4f, "A cup and a letter on a table")
    val night = Picture(AssetId("img/night"), 0.6f, "Roofs at night")
    val acts = FeedActs({}, {}, {}, {})

    val curtains = PostFace("curtains", Stamp(EARLIER, "08:03"), ann, Said("New curtains."), SmallPrint(1, 1))

    val posts =
        persistentListOf<EntryFace>(
            PostFace(
                "tea",
                Stamp(DAY, "23:47"),
                ann,
                Said("Home all evening. Tea, a book, nobody.", table),
                SmallPrint(12, 3, edited = Change("23:52")),
            ),
            PostFace("boat", Stamp(DAY, "22:05"), ben, Said("The last boat is always the best one."), SmallPrint(4)),
            PostFace(
                "gate",
                Stamp(DAY, "21:30"),
                mira,
                Said("Somebody tell him that the gate was locked at nine.", night, "0:14"),
                SmallPrint(31, 8, kept = true),
            ),
            PostFace("gone", Stamp(DAY, "19:12"), ben, Said(""), SmallPrint(gone = Change("00:14", "Today"))),
            NoteFace("private", Stamp(EARLIER, "21:15"), "Mira’s page is private now."),
            curtains,
        )

    val hindi =
        persistentListOf(
            PostFace(
                "home",
                Stamp("कल", "23:47"),
                Person("a", "अनीता"),
                Said(
                    "आज पूरी शाम घर पर ही थी। चाय बनाई, पुरानी चिट्ठियाँ पढ़ीं और खिड़की से बारिश देखती रही। " +
                        "किसी से बात नहीं हुई, किसी का फ़ोन नहीं आया। कभी कभी ऐसी शामें भी अच्छी लगती हैं। " +
                        "कल सुबह जल्दी उठना है, इसलिए अब सोने जा रही हूँ। सबको शुभ रात्रि।",
                ),
                SmallPrint(12, 3, edited = Change("23:52")),
            ),
            PostFace("late", Stamp("कल", "22:05"), Person("b", "बिमल"), Said("नाव", night)),
        )
}
