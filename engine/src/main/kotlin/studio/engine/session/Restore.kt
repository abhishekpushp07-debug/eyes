package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorSnapshot
import studio.engine.director.EpisodeEnding
import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.director.Recap
import studio.engine.director.RevealedWorld
import studio.engine.director.attention
import studio.engine.director.banners
import studio.engine.director.displayedLockIndex
import studio.engine.director.draft
import studio.engine.director.notice
import studio.engine.director.silent
import studio.engine.files.FileTimeline
import studio.engine.phone.examined
import studio.engine.phone.holds
import studio.engine.phone.onPhoneAt
import studio.engine.phone.takingUp
import studio.engine.save.SaveFile
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Invariants
import studio.engine.vm.MediaOrigin
import studio.engine.vm.Step
import studio.engine.vm.StoryRows
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.script.model.AttentionMode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.pack.TitlePack

@Suppress("LongParameterList")
internal data class Restored(
    val pack: EpisodePack,
    val file: SaveFile?,
    val carry: Carry,
    val seed: Long,
    val step: Step,
    val point: DirectorSnapshot?,
    val notice: SessionNotice? = null,
    val files: FileTimeline? = null,
    val media: PersistentMap<Int, MediaOrigin>? = null,
    val story: StoryRows? = null,
)

internal fun rebuild(
    title: TitlePack,
    pack: EpisodePack,
    file: SaveFile?,
    seed: Long,
): Outcome<Restored> {
    val current = file?.current
    val done =
        file
            ?.season
            ?.results
            ?.lastOrNull()
            ?.takeIf { current == null }
    val carry = current?.carry ?: done?.carry ?: Carry()
    val origin = current?.seed ?: seed
    val start = World.start(title, pack, carry, origin)
    val boot =
        when {
            current != null -> restoreCurrent(title, pack, file, start)
            done != null -> file.finished(title, pack, start, origin)
            else -> Restored(pack, file, carry, origin, Vm.run(pack, start), null)
        }
    return boot.checked()
}

private fun Restored.checked(): Outcome<Restored> {
    val current = file?.current
    return when {
        current != null && current.key != step.world.episode -> issue(ProblemCode.SAVE_CORRUPT, "Wrong episode")
        Invariants.check(pack, step.world).isNotEmpty() -> issue(ProblemCode.SAVE_CORRUPT, "Invalid replay state")
        point != null && !point.valid(step) -> issue(ProblemCode.SAVE_CORRUPT, "Invalid reveal position")
        else -> Outcome.Ok(this)
    }
}

internal fun DirectorSnapshot.valid(step: Step): Boolean {
    if (revealed !in INITIAL..step.world.seq ||
        completedEmits !in INITIAL..step.emits.size ||
        elapsedHoldMs < ZERO_MS ||
        (ended && step.world.status != Status.ENDED)
    ) {
        return false
    }
    for (index in completedEmits until step.emits.size) {
        val event = step.emits[index]
        if (event is Emit.ItemAdded && event.item.seq > revealed) return event.item.seq == revealed.inc()
    }
    return revealed == step.world.seq
}

/** The episode plays once more for its rows, hands and operations. If it no longer can, its recorded result stands. */
private fun SaveFile.finished(
    title: TitlePack,
    pack: EpisodePack,
    start: World,
    seed: Long,
): Restored {
    val result = season.results.last()
    val story = StoryRows.Builder()
    val played = season.replay(title, pack, start.episode.copy(episode = season.results.size), story)
    val valid = played?.takeIf { Invariants.check(pack, it).isEmpty() }
    val world = (valid ?: start).copy(status = Status.ENDED, result = result, stats = result.stats)
    val step = Step(world, persistentListOf(), Block.Ended)
    val rows = if (valid == null) null else story.build()
    return Restored(pack, this, result.carry, seed, step, pack.finishedPoint(world.seq), story = rows)
}

private fun EpisodePack.finishedPoint(revealed: Int): DirectorSnapshot {
    val text = (ops.lastOrNull { it is Op.Lock && it.endsEpisode } as? Op.Lock)?.text
    return DirectorSnapshot(revealed, lockText = text, ending = text?.let(::EpisodeEnding), ended = true)
}

/** Preview and lock text are deliberately absent on disk. Resolve them from the installed script. */
internal fun DirectorSnapshot.wording(
    title: TitlePack,
    pack: EpisodePack,
    step: Step,
): DirectorSnapshot {
    val lock = displayedLockIndex(step.emits)?.let { step.emits[it] as Emit.Locked }
    return copy(
        notices = previews(title, pack, step.world),
        lockText = lock?.text.takeIf { lockText != null },
        ending = lock?.takeIf { ending != null }?.let { EpisodeEnding(it.text) },
    )
}

/** Opening a context clears all of its notices. The remaining ones are its most recent matching events. */
private fun DirectorSnapshot.previews(
    title: TitlePack,
    pack: EpisodePack,
    world: World,
): PersistentList<Notice> {
    if (notices.isEmpty()) return notices
    val view = RevealedWorld(world, world.seq, pack)
    // The fixed hold ends before the next row can post. Replay may also have stopped for input.
    val limit = if (elapsedHoldMs > ZERO_MS) revealed.toLong() else revealed.toLong().inc()
    val through = minOf(world.seq.toLong(), limit).toInt()
    val reachable = notices.removingAll { !it.reachableThrough(through) }
    if (reachable.isEmpty()) return reachable
    val candidates = mutableMapOf<Notice, ArrayDeque<Notice>>()
    val unaddressed = mutableMapOf<Pair<Int?, Int>, Notice>()
    for (event in world.noticeEvents(through)) {
        for (notice in event.previews(
            title,
            this,
            view.onPhoneAt(event.item.seq),
            world.examined(pack, event.item.seq),
        )) {
            if (notice.kind == NoticeKind.BURST) {
                unaddressed[notice.seq to notice.part] = notice
            } else {
                candidates.getOrPut(notice.copy(preview = "")) { ArrayDeque() }.addLast(notice)
            }
        }
    }
    // Older saves may have assigned these parts to the chat where the event ran.
    val restored =
        reachable.asReversed().mapNotNull { saved ->
            // Only an exact, unused candidate can claim a preview ahead of the revealed prefix.
            unaddressed[saved.seq to saved.part]
                ?: candidates[saved.copy(preview = "")]?.removeLastOrNull()
                ?: saved.takeIf { (it.seq ?: INITIAL) <= revealed }
        }
    return restored.asReversed().toPersistentList()
}

private fun Notice.reachableThrough(through: Int): Boolean {
    val occurrence = seq ?: return true
    return part >= INITIAL && occurrence in FIRST_OCCURRENCE..through
}

private fun World.noticeEvents(limit: Int): List<Emit.ItemAdded> =
    buildList {
        for ((thread, state) in threads) {
            val ctx = OpContext.InThread(thread)
            for (item in state.items) if (item.seq <= limit && !item.silent) add(Emit.ItemAdded(ctx, item))
        }
        for ((ctx, items) in timelines) {
            for (item in items) if (item.seq <= limit && !item.silent) add(Emit.ItemAdded(ctx, item))
        }
    }.sortedBy { it.item.seq }

private fun Emit.ItemAdded.previews(
    title: TitlePack,
    point: DirectorSnapshot,
    here: (ThreadId) -> Boolean,
    examined: Boolean,
): List<Notice> {
    val pending = item.seq > point.revealed
    if (pending) {
        val alert = title.attention(context, item, point.focus, examined = examined)
        // Only a focus wait or a draft can suspend playback between posting and revealing this row.
        if (!alert.notify || (!alert.waitForFocus && title.draft(context, item).isEmpty())) return emptyList()
    }
    val banners = title.banners(context, item, here)
    return when {
        banners.isNotEmpty() -> banners
        !pending && !examined && title.manifest.attention == AttentionMode.FOLLOW -> emptyList()
        else -> listOf(title.notice(context, item))
    }
}

private const val FIRST_OCCURRENCE = 1
private const val ZERO_MS = 0L

internal fun SessionState.restoring(
    boot: Restored?,
    restoredRecap: Recap?,
): SessionState {
    val file = boot?.file ?: return this
    val view = file.current?.let { file.view.withoutPendingDismissals(it.director.revealed) } ?: file.view
    val draft = view.draft?.let { restoredDraft(boot, it) }
    val saved = boot.point
    val through = saved?.revealed ?: INITIAL
    val closed = RevealedWorld(this.view.raw, minOf(through, this.view.revealed), this.view.pack)
    val player = if (draft == view.draft) view else view.copy(player = view.player.copy(draft = draft))
    val notified = saved?.notices?.maxOfOrNull { it.seq ?: INITIAL } ?: INITIAL
    return copy(
        readThrough = file.view.readThrough,
        viewState = player.takingUp(closed, this.view),
        notice = boot.notice,
        restoredThrough = maxOf(through, notified),
        restoredRecap = restoredRecap,
        committedInputs =
            file.current
                ?.journal
                ?.inputs
                ?.size ?: INITIAL,
    )
}

private fun restoredDraft(
    boot: Restored,
    draft: ViewState.Draft,
): ViewState.Draft? {
    val world = boot.step.world
    if (boot.file?.current == null || draft.page != world.pending.page || draft.page in world.pages) return null
    val page = boot.pack.pages.getOrNull(draft.page) ?: return null
    val count = page.lines.sumOf { line -> line.count { it is PagePart.Blank } }
    if (draft.words.size != count) return null
    val selected = draft.selected?.takeIf { it in draft.words.indices && draft.words[it] == null }
    val words = draft.words.map { word -> word?.takeIf { it in page.bank } }.toPersistentList()
    if (selected == null && words.all { it == null }) return null
    return ViewState.Draft(draft.page, words, selected)
}

internal fun Restored.recap(
    title: TitlePack,
    clock: WallClock,
): Recap? {
    val saved = point ?: return null
    val through = saved.revealed
    if (saved.ended || saved.ending != null) return null
    val save = file ?: return null
    val now = clock.epochMs()
    val view = RevealedWorld(step.world, through, pack)
    if (through <= INITIAL || !save.returningAfterBreak(now)) return null
    val earlier =
        step.world
            .noticeEvents(through)
            .asReversed()
            .asSequence()
            .filter { it.item.seq > INITIAL && view.holds(it.context, it.item.seq) }
            .flatMap { event -> event.recapNotices(title, view.onPhoneAt(event.item.seq)) }
            .filterNot {
                it.context == OpContext.InScene ||
                    (it.kind == NoticeKind.BURST && it.seq in save.view.player.dismissedNotices)
            }.take(RECAP_CANDIDATES)
            .toList()
    return Recap(earlier.toPersistentList(), now - save.updatedMs)
}

private fun SaveFile.returningAfterBreak(now: Long): Boolean =
    updatedMs > ZERO_MS && now >= updatedMs && now - updatedMs > Recap.RETURN_AFTER_MS

private fun Emit.ItemAdded.recapNotices(
    title: TitlePack,
    here: (ThreadId) -> Boolean,
): List<Notice> {
    val batch = title.banners(context, item, here)
    if (batch.isNotEmpty()) return batch.asReversed()
    if (!title.attention(context, item, focus = null).notify) return emptyList()
    return listOf(title.notice(context, item))
}

// Allow a historic row to be discarded if it also appears as the outstanding notice.
private const val RECAP_CANDIDATES = 4
