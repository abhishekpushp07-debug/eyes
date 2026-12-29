package studio.engine.phone

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.query.chatPictures
import studio.engine.query.pictureFacts
import studio.engine.query.sourceLabel
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.ir.FileContent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.ExamTable
import studio.script.model.story.PhoneTurns

/** What was opened on somebody else's phone, in words that a paper can quote. What was left shut has no line. */
@Suppress("LongParameterList") // One flat line, so that a screen and a paper need nothing else.
public data class CustodyLine(
    val episode: Int,
    val phone: PhoneId,
    val at: StoryInstant,
    val kind: Kind,
    /** As the player saw it: the chat, the file, the words under a picture. Null for a wrong code and a bare picture. */
    val name: String?,
    /** The minute under which the gallery keeps a picture. */
    val taken: StoryInstant?,
) {
    public enum class Kind { CHAT, PAPER, PICTURE, WRONG_CODE }
}

/** What was opened on the phone that lies on the table now, for the strip. Empty when no phone is being looked through. */
public fun TitleSession.custody(
    frame: SessionState,
    title: TitlePack,
): PersistentList<CustodyLine> {
    val hand = Phones.inHand(frame)?.takeIf { state.value === frame }
    return CustodyPages(title, frame.looks).of(frame.view, listOfNotNull(hand)).toPersistentList()
}

/** Every examination of the season that is over, for the papers that quote it. Empty when the frame is no longer the current one. */
public suspend fun TitleSession.pastCustody(
    frame: SessionState,
    title: TitlePack,
): PersistentList<CustodyLine> {
    val lines = CustodyPages(title, frame.looks).finished(pastEpisodes(frame) + frame.view)
    return if (state.value === frame) lines else persistentListOf()
}

/** The lines of a season. [log] is the whole of it, and each line comes from the pack of its own episode. */
internal class CustodyPages(
    private val title: TitlePack,
    private val log: List<Look>,
) {
    /** Every examination that is over. The phone in the player's hand is not, while its episode runs. */
    fun finished(episodes: List<RevealedWorld>): PersistentList<CustodyLine> =
        episodes.flatMap { of(it, if (it.ended) it.hands() else it.hands().dropLast(ONE)) }.toPersistentList()

    fun of(
        episode: RevealedWorld,
        hands: List<Phones.Hand>,
    ): List<CustodyLine> {
        val pack = episode.pack ?: return emptyList()
        val exams = ExamTable.TABLE.of(pack) ?: return emptyList()
        val names = CustodyNames(title, episode)
        return hands.flatMap { hand ->
            val exam = exams.of(hand.phone) ?: return@flatMap emptyList()
            val seen = log.during(episode.raw.episode, hand)
            looks(hand.phone, episode.start(hand), seen, LookMinutes(title, pack, exam.cost)).map(names::line)
        }
    }

    private companion object {
        const val ONE = 1
    }
}

private class CustodyNames(
    title: TitlePack,
    private val episode: RevealedWorld,
) {
    private val files =
        title.files
            ?.files
            .orEmpty()
            .associateBy { it.id }
    private val sent by lazy { episode.chatPictures(episode.raw.threads.keys).groupBy { it.asset } }

    fun line(look: Examination.Seen): CustodyLine {
        val thing = look.target
        val file = (thing as? Target.File)?.id
        val kind =
            when {
                thing is Target.Thread -> CustodyLine.Kind.CHAT
                file == null -> CustodyLine.Kind.WRONG_CODE
                files[file].let { it != null && it.source !is FileContent.Image } -> CustodyLine.Kind.PAPER
                else -> CustodyLine.Kind.PICTURE
            }
        val name =
            when (thing) {
                is Target.Thread -> episode.sourceLabel(thing.id)
                else -> files[file]?.details?.name ?: sent[file]?.firstNotNullOfOrNull { it.caption }
            }
        val taken = file?.takeIf { kind == CustodyLine.Kind.PICTURE }?.let(::taken)
        return CustodyLine(episode.raw.episode.episode, look.phone, look.at, kind, name, taken)
    }

    private fun taken(picture: AssetId): StoryInstant? {
        val message = sent[picture]?.firstOrNull()
        val pack = episode.pack ?: return null
        val art = message?.art ?: pack.header.assetRefs.firstOrNull { it.id == picture.value } ?: return null
        val facts = pack.pictureFacts(art, message?.message?.at)
        return facts.made ?: facts.sent
    }
}

/** Every phone the player held in this episode, one after another. */
private fun RevealedWorld.hands(): List<Phones.Hand> {
    val first = pack?.let(PhoneTurns.TABLE::of) ?: return emptyList()
    return listOf(Phones.Hand(first.phone, first.holder, NO_ROW, null)) + raw.hands.filter { it.since <= revealed }
}

private const val NO_ROW = 0
