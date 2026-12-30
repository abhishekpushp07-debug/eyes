package studio.apps.social.comments

import studio.apps.social.SocialWords
import studio.apps.social.feed.Change
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.changes
import studio.apps.social.feed.dated
import studio.script.model.words.P63Words

/** What one touch does to a thing at this minute. */
internal enum class Take { KEEP, GIVE_BACK }

internal fun SocialWords.keeping(take: Take): String = this[if (take == Take.KEEP) P63Words.KEEP else P63Words.RELEASE]

internal fun SocialWords.before(change: Change): String = this[P63Words.WORDS_BEFORE, "time" to change.minute]

/** Who and when, what he said if it is still there, and what has become of it. */
internal fun SocialWords.spoken(comment: CommentFace): String {
    val by = comment.by
    val writer = this[P63Words.A11Y_POST, "name" to by.from.name, "time" to dated(by.minute, by.day)]
    return (listOf(writer, comment.words) + changes(comment.print)).filter(String::isNotEmpty).reduce(::spoken)
}

/** A touch on the name leads to the person, so the minute is said here too. */
internal fun SocialWords.pageOf(post: PostFace): String =
    spoken(
        this[P63Words.A11Y_POST, "name" to post.from.name, "time" to post.stamp.minute],
        this[P63Words.A11Y_PAGE, "name" to post.from.name],
    )

internal fun SocialWords.editedWithWords(change: Change): String =
    spoken(this[P63Words.A11Y_EDITED, "time" to change.minute], before(change))
