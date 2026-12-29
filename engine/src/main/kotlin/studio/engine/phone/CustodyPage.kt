package studio.engine.phone

import kotlinx.collections.immutable.PersistentList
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
    /** As the player saw it. A picture that is no file has no name, and of a wrong code only the kind is said. */
    val name: String?,
    /** The minute under which the gallery keeps a picture. */
    val taken: StoryInstant?,
) {
    public enum class Kind { CHAT, PAPER, PICTURE, WRONG_CODE }
}

/** The page of the phone that lies on the table now, for the strip. Empty when no phone is being looked through. */
public fun TitleSession.custodyPage(
    frame: SessionState,
    title: TitlePack,
): PersistentList<CustodyLine> {
    val hand = Phones.inHand(frame)?.takeIf { state.value === frame }
    return CustodyPages(title, frame.looks).of(frame.view, listOfNotNull(hand)).toPersistentList()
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
    private val sent by lazy { episode.chatPictures(episode.raw.threads.keys).associateBy { it.asset } }

    fun line(look: LookEntry): CustodyLine {
        val thing = look.target
        val file = (thing as? Target.File)?.id
        val kind =
            when {
                thing is Target.Thread -> CustodyLine.Kind.CHAT
                file == null -> CustodyLine.Kind.WRONG_CODE
                files[file].let { it != null && it.source !is FileContent.Image } -> CustodyLine.Kind.PAPER
                else -> CustodyLine.Kind.PICTURE
            }
        val name = if (thing is Target.Thread) episode.sourceLabel(thing.id) else files[file]?.details?.name
        val taken = file?.takeIf { kind == CustodyLine.Kind.PICTURE }?.let(::taken)
        return CustodyLine(episode.raw.episode.episode, look.phone, look.at, kind, name, taken)
    }

    private fun taken(picture: AssetId): StoryInstant? {
        val message = sent[picture]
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
