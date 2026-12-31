package studio.apps.social.story

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.apps.social.comments.CommentFace
import studio.apps.social.comments.Take
import studio.apps.social.feed.Person
import studio.apps.social.feed.Picture
import studio.apps.social.feed.Said
import studio.apps.social.feed.Signed
import studio.kernel.AssetId

/** Invented stories, opened. Numeric literals are scenario inputs. */
@Suppress("MagicNumber")
internal object StorySamples {
    const val ANN = "ann"
    const val WORDS = "Never sleeping again."
    private val table = Picture(AssetId("img/table"), 0.74f, "A cup and a letter on a table")
    private val night = Picture(AssetId("img/night"), 0.56f, "Roofs at night")
    private val life = StoryLife(190, 1_440, "this morning, 08:10")

    val ann =
        StoryFace(
            ANN,
            by("Ann Verghese", "last night, 23:40"),
            life,
            Said(WORDS, table),
            persistentListOf(by("Kabir", "23:50"), by("Ben", "00:02").copy(day = "Today")),
        )
    val note = CommentFace("note", by("Ben", "00:03"), "Me neither.", take = Take.KEEP)
    val ben = StoryFace("ben", by("Ben", "this morning, 11:58"), life.copy(left = 40), Said("", night))
    val mira =
        StoryFace(
            "mira",
            by("Mira", "12:20"),
            life.copy(left = 700),
            Said("Somebody tell him that the gate was locked at nine."),
        )
    val up: PersistentList<StoryFace> = persistentListOf(ann, ben, mira)
    val many: PersistentList<StoryFace> =
        (1..8).map { ann.copy(id = "s$it", by = by("Person $it", "08:10")) }.toPersistentList()

    fun StoryFace.gone(): StoryFace = copy(life = life.copy(left = 0), said = null)

    fun StoryFace.kept(): StoryFace = copy(life = life.copy(kept = true))

    /** Its time is up, and he has it. */
    fun StoryFace.over(): StoryFace = copy(life = life.copy(left = 0, kept = true))

    /** As the strip shows the same story. */
    fun StoryFace.card(): StoryCard = StoryCard(id, by.from.name, life, said?.picture?.asset, said?.words.orEmpty())

    private fun by(
        name: String,
        minute: String,
    ) = Signed(Person(name, name), minute)
}
