package studio.apps.social.story

import studio.apps.social.SocialWords
import studio.script.model.words.P63Words

private const val HOUR = 60

internal fun SocialWords.until(time: String): String = this[P63Words.STORY_UNTIL, "time" to time]

/** Only whole hours are counted, so that nobody is promised more than there is. */
internal fun SocialWords.left(minutes: Int): String =
    if (minutes < HOUR) {
        counted(minutes.toLong(), P63Words.STORY_LEFT_MINUTE, P63Words.STORY_LEFT_MINUTES)
    } else {
        counted((minutes / HOUR).toLong(), P63Words.STORY_LEFT_HOUR, P63Words.STORY_LEFT_HOURS)
    }

/** What stands under a card. An empty ring has its words inside. */
internal fun SocialWords.under(life: StoryLife): String =
    when {
        life.kept -> this[P63Words.KEPT]
        life.up -> left(life.left)
        else -> ""
    }

internal fun SocialWords.spoken(card: StoryCard): String {
    val life = card.life
    val key =
        when {
            life.kept -> P63Words.A11Y_STORY_KEPT
            !life.up -> P63Words.A11Y_STORY_ENDED
            life.seen -> P63Words.A11Y_STORY_SEEN
            else -> P63Words.A11Y_STORY
        }
    return this[key, "name" to card.name, "left" to left(life.left), "time" to life.until]
}
