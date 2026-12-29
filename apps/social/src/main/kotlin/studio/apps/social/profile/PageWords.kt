package studio.apps.social.profile

import studio.apps.social.SocialWords
import studio.apps.social.feed.changes
import studio.apps.social.feed.spoken
import studio.script.model.words.P63Words

/** Nobody is said to have no followers when nobody has counted them. */
internal fun SocialWords.counts(about: About): String {
    val posts = counted(about.posts.toLong(), P63Words.PAGE_POST_ONE, P63Words.PAGE_POST_COUNT)
    val followers = about.followers?.let { counted(it, P63Words.PAGE_FOLLOWER_ONE, P63Words.PAGE_FOLLOWER_COUNT) }
    return if (followers == null) posts else joined(posts, followers)
}

internal fun SocialWords.spoken(kept: KeptFace): String =
    (
        listOf(
            kept.said.words,
            kept.said.picture
                ?.let(::spoken)
                .orEmpty(),
        ) + changes(kept.print)
    ).filter(String::isNotEmpty)
        .reduce(::spoken)
