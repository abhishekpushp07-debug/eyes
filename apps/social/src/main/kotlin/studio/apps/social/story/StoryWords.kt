package studio.apps.social.story

import studio.apps.social.SocialKeys
import studio.apps.social.SocialWords

private const val HOUR = 60

internal fun SocialWords.until(time: String): String = this[SocialKeys.UNTIL, "time" to time]

/** Only whole hours are counted, so that nobody is promised more than there is. */
internal fun SocialWords.left(minutes: Int): String =
    if (minutes < HOUR) {
        counted(minutes.toLong(), SocialKeys.LEFT_MINUTE, SocialKeys.LEFT_MINUTES)
    } else {
        counted((minutes / HOUR).toLong(), SocialKeys.LEFT_HOUR, SocialKeys.LEFT_HOURS)
    }

/** What stands under a card. An empty ring has its words inside. */
internal fun SocialWords.under(life: StoryLife): String =
    when {
        life.kept -> this[SocialKeys.KEPT]
        life.up -> left(life.left)
        else -> ""
    }

internal fun SocialWords.spoken(card: StoryCard): String {
    val life = card.life
    val key =
        when {
            life.kept -> SocialKeys.SAY_STORY_KEPT
            !life.up -> SocialKeys.SAY_STORY_ENDED
            life.seen -> SocialKeys.SAY_STORY_SEEN
            else -> SocialKeys.SAY_STORY
        }
    return this[key, "name" to card.name, "left" to left(life.left), "time" to life.until]
}
