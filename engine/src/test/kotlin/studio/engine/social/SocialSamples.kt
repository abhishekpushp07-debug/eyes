@file:Suppress("MagicNumber")

package studio.engine.social

import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.SysEvent
import studio.script.model.story.SocialTable
import studio.script.model.story.StoryLine

internal val pond = ThreadId("pond")
internal val ann = ContactId("ann")
internal val bo = ContactId("bo")

/** Two days that follow each other, written as `day(1, 22, 10)`. */
internal fun day(
    number: Int,
    hour: Int,
    minute: Int = 0,
): StoryInstant = StoryInstant(StoryDate(2030, 3, number), StoryClock(hour * 60 + minute))

internal fun pc(
    number: Int,
    episode: Int = 1,
): StoryLine = StoryLine(SeasonId("winter"), episode, number)

/** The operation of a line is its sequence number less one, as in an episode without branches. */
internal fun line(
    seq: Int,
    at: StoryInstant?,
    text: String,
    from: ContactId = ann,
    episode: Int = 1,
): FeedLine =
    FeedLine(
        PlayerPin(pond, seq, episode),
        pc(seq - 1, episode).takeIf {
            seq > 0
        },
        Item.Bubble(seq, at, from, Body.Text(text)),
    )

internal fun pill(
    seq: Int,
    at: StoryInstant?,
    episode: Int = 1,
): FeedLine = FeedLine(PlayerPin(pond, seq, episode), pc(seq - 1, episode), Item.Pill(seq, at, SysEvent("app.notice")))

internal fun source(
    lines: List<FeedLine>,
    minute: StoryInstant?,
    vararg tables: SocialTable,
    kept: Set<PlayerPin> = emptySet(),
): FeedSource = FeedSource(lines, tables.toList(), minute) { line -> line.place.seq.takeIf { line.place in kept } }

internal val Social.Thing.words: String? get() = (line.body as? Body.Text)?.text
