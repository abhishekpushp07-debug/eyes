package studio.engine.director

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.MediaPreviews
import studio.engine.query.PreviewMedia
import studio.engine.query.eventText
import studio.engine.query.words
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.Graphemes
import studio.kernel.Lexicon
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadKind
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.words.P53Words
import kotlin.time.Duration.Companion.seconds

/** How [item] is announced, now or after it has waited on a phone that lay away. */
public fun TitlePack.notice(
    context: Ctx,
    item: Item,
): Notice {
    val bubble = item as? Item.Bubble
    val event = (item as? Item.Pill)?.event
    val sender = bubble?.from ?: eventSender(event)
    val thread = threadFor(context)
    val app = (context as? OpContext.InApp)?.id ?: thread?.takeIf { it.kind == ThreadKind.APP }?.host
    val system = bubble == null || cast.contacts.any { it.id == sender && it.kind == ContactKind.SYSTEM }
    val kind = noticeKind(event, app, thread?.kind, system)
    val preview =
        app?.let { words(it, item) } ?: bubble?.let { preview(it.body) } ?: cast.eventText(item, lexicon).orEmpty()
    return Notice(context, sender, Graphemes.take(preview, PREVIEW_LIMIT), kind, item.seq)
}

/** A chat app speaks in its own lines, one from outside only in what it sends. All else there is the narrator's. */
private fun TitlePack.words(
    id: AppId,
    item: Item,
): String {
    val app = manifest.apps.firstOrNull { it.id == id } ?: return id.value
    val said =
        when (item) {
            is Item.Narration -> item.beats.firstOrNull()?.takeIf { app.kind == CHAT }
            is Item.Pill -> item.event.fields["perms"]?.let(::wish) ?: item.event.fields["text"]
            else -> null
        }
    return said?.takeIf { app.kind in speaking } ?: app.label
}

private fun TitlePack.wish(what: String): String =
    Lexicon.layered(Words.of(manifest.locale), Lexicon(lexicon)).text(P53Words.ASKS, "what" to what)

private const val CHAT = "chat"
private val speaking = setOf(CHAT, "external")

/** What an app has sent to the phone so far, wherever the player was. [app] is the name the story gives it. */
public fun RevealedWorld.sentBy(app: String): PersistentList<Item.Pill> =
    pills("app.notice").filter { it.event.fields["app"] == app }.toPersistentList()

/** A waiting line has no sender. Show its destination without quoting what the player will say. */
internal fun TitlePack.inputNotice(context: Ctx): Notice {
    val label =
        when (context) {
            is OpContext.InThread -> threadFor(context)?.title?.takeIf { it.isNotBlank() } ?: nameOnTheLine(context)
            is OpContext.InApp -> manifest.apps.firstOrNull { it.id == context.id }?.label ?: context.id.value
            OpContext.InScene -> manifest.name
        }
    val kind = if (CallLines(this).other(context) != null) NoticeKind.CALL else NoticeKind.MESSAGE
    return Notice(context, null, Graphemes.take(label, PREVIEW_LIMIT), kind)
}

/** A line without a word in the script has no title of its own. */
private fun TitlePack.nameOnTheLine(context: OpContext.InThread): String =
    CallLines(this).other(context)?.let { id -> cast.contacts.first { it.id == id }.name } ?: context.id.value

private fun TitlePack.threadFor(context: Ctx) =
    (context as? OpContext.InThread)?.let { ctx -> cast.threads.firstOrNull { it.id == ctx.id } }

private fun noticeKind(
    event: SysEvent?,
    app: AppId?,
    thread: ThreadKind?,
    system: Boolean,
): NoticeKind =
    when {
        event?.kind?.startsWith("call.") == true -> NoticeKind.CALL
        event?.kind == "reminder" -> NoticeKind.REMINDER
        app != null -> NoticeKind.APP
        thread == ThreadKind.GROUP -> NoticeKind.GROUP
        system -> NoticeKind.SYSTEM
        else -> NoticeKind.MESSAGE
    }

private fun TitlePack.eventSender(event: SysEvent?) =
    event
        ?.takeUnless { it.kind.startsWith("group.") }
        ?.let { it.fields["who"] ?: it.fields["who2"] }
        ?.let { cast.resolve(it)?.id }

internal fun PersistentList<Notice>.clearing(context: Ctx?): PersistentList<Notice> =
    if (context == null || isEmpty()) this else removingAll { it.kind != NoticeKind.BURST && it.context == context }

private fun TitlePack.phrase(key: String) = lexicon[key] ?: Lexicons.defaults.text(key)

private fun TitlePack.preview(body: Body): String =
    when (body) {
        is Body.Text -> {
            body.text
        }

        is Body.Media -> {
            mediaPreview(body)
        }

        is Body.Doc -> {
            phrase(LexKeys.NOTICE_DOCUMENT).replace("{name}", body.name)
        }

        is Body.Forward -> {
            val count =
                body.what
                    .trimStart()
                    .takeWhile { it.isDigit() }
                    .ifEmpty { "1" }
            phrase(LexKeys.NOTICE_FORWARDED).replace("{count}", count)
        }
    }

private fun TitlePack.mediaPreview(body: Body.Media): String =
    when (body.kind) {
        "photo" -> {
            phrase(LexKeys.NOTICE_PHOTO)
        }

        "voice" -> {
            val duration = body.length()
            val remainder = (duration % MINUTE).toString().padStart(DIGITS, '0')
            phrase(LexKeys.NOTICE_VOICE).replace("{length}", "${duration / MINUTE}:$remainder")
        }

        "screenshot" -> {
            phrase(LexKeys.NOTICE_SCREENSHOT)
        }

        "scan" -> {
            phrase(LexKeys.NOTICE_SCAN)
        }

        "video" -> {
            val film = PreviewMedia.Video(body.length().seconds.inWholeMilliseconds)
            MediaPreviews(words(lexicon)).format(film).text
        }

        "video.loop" -> {
            phrase(LexKeys.NOTICE_VIDEO)
        }

        "location.pin" -> {
            phrase(LexKeys.NOTICE_LOCATION)
        }

        else -> {
            phrase(LexKeys.NOTICE_MEDIA)
        }
    }

private fun Body.Media.length(): Int = seconds ?: ZERO

private const val PREVIEW_LIMIT = 80
private const val MINUTE = 60
private const val DIGITS = 2
private const val ZERO = 0
