package studio.apps.chat

import androidx.compose.runtime.Stable
import studio.apps.chat.list.RowOption
import studio.apps.chat.list.ThreadKinds
import studio.apps.chat.list.ThreadRowData
import studio.apps.chat.thread.HeaderWords
import studio.apps.chat.thread.SignWords
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.SeedHistory
import studio.script.model.words.P53Words

private const val MIDNIGHT = 0
private const val PREVIOUS_MINUTE = -1L
private const val SINGLE = 1
private const val NONE = 0

/** Title overrides are resolved once by the host. User-facing argument order belongs to the lexicon. */
@Stable
internal class ChatStrings(
    private val lexicon: Lexicon,
) {
    val typing: String get() = lexicon.text(LexKeys.CHAT_TYPING)
    val searchHint: String get() = lexicon.text(LexKeys.CHAT_SEARCH_LATER)
    val latest: String get() = lexicon.text(LexKeys.CHAT_LATEST)
    val header =
        HeaderWords(
            online = lexicon.text(LexKeys.CHAT_ONLINE),
            seen = { lexicon.text(LexKeys.CHAT_LAST_SEEN, "when" to it) },
            members = ::joinNames,
            heading = { title, subtitle ->
                if (subtitle.isBlank()) {
                    title
                } else {
                    lexicon.text(
                        LexKeys.CHAT_HEADING,
                        "title" to title,
                        "subtitle" to subtitle,
                    )
                }
            },
            sign =
                SignWords(
                    lexicon.text(P53Words.ONLINE_ELSEWHERE, "online" to lexicon.text(LexKeys.CHAT_ONLINE)),
                    lexicon.text(P53Words.ONLINE_AGAIN),
                ),
        )
    val kinds =
        ThreadKinds(
            groupPreview = { sender, preview ->
                lexicon.text(LexKeys.CHAT_GROUP_PREVIEW, "sender" to sender, "preview" to preview)
            },
            archiveTitle = { lexicon.text(LexKeys.CHAT_OLD, "title" to it) },
        )

    fun row(
        row: ThreadRowData,
        preview: String,
    ): String {
        val key =
            when {
                row.unread == NONE && row.waits -> P53Words.ROW_WAITS
                row.unread == NONE -> LexKeys.CHAT_DESCRIPTION_READ
                row.opened == NONE -> LexKeys.CHAT_DESCRIPTION
                row.opened < row.unread -> P53Words.ROW_PARTLY_OPENED
                row.unread == SINGLE -> P53Words.ROW_OPENED_ONE
                else -> P53Words.ROW_OPENED
            }
        return lexicon.text(
            key,
            "title" to row.label.title,
            "preview" to preview,
            "count" to row.unread.toString(),
            "opened" to row.opened.toString(),
        )
    }

    fun earlier(
        history: SeedHistory?,
        thread: ThreadId,
    ): String? {
        val count = history?.earlier?.get(thread) ?: return null
        return if (count > NONE) lexicon.text(LexKeys.CHAT_EARLIER, "count" to count.toString()) else null
    }

    fun dateLabel(
        date: StoryDate,
        today: StoryDate?,
    ): String =
        when {
            date == today -> {
                lexicon.text(LexKeys.CHAT_TODAY)
            }

            today != null && date == (StoryInstant(today, StoryClock(MIDNIGHT)) + PREVIOUS_MINUTE).date -> {
                lexicon.text(LexKeys.CHAT_YESTERDAY)
            }

            else -> {
                date.format()
            }
        }

    fun divider(count: Int): String {
        val key = if (count == SINGLE) LexKeys.CHAT_NEW_MESSAGE else LexKeys.CHAT_NEW_MESSAGES
        return lexicon.text(key, "count" to count.toString())
    }

    fun option(option: RowOption): String =
        when (option) {
            RowOption.INFO -> lexicon.text(LexKeys.CHAT_INFO)
            RowOption.SEARCH -> lexicon.text(LexKeys.CHAT_SEARCH_THREAD)
        }

    private fun joinNames(names: List<String>): String =
        names
            .reduceOrNull {
                left,
                right,
                ->
                lexicon.text(LexKeys.CHAT_JOIN, "left" to left, "right" to right)
            }.orEmpty()
}
