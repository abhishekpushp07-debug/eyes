package studio.surfaces.bench

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.bench.Bench
import studio.kernel.AssetId
import studio.script.model.ir.Target
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.words.P62Words
import studio.ui.kit.Studio

/**
 * Which of his recordings was made in the same place: this one on the left of the line, one after the other on its right. The key
 * that answers names the recording, so nobody answers with one that he only listened to. It gets its height first, and where the
 * glass is too low for the rest, that scrolls.
 */
@Composable
internal fun roomsPage(
    desk: RoomsDesk,
    others: PersistentList<BenchDesk>,
    phone: BenchPhone,
    sent: (AssetId) -> Bench.Sent?,
    answer: (Target) -> Unit,
) {
    val sounds = phone.rooms()
    val words = phone.words()
    val reasons = rememberWordReasons(phone.titleSilent(), words).copy(broken = desk.broken || desk.mute)
    val names = roomChoices(others, desk, sent)
    val other = desk.other(others)
    val chosen = others.indexOf(other).takeIf { it >= FIRST }
    LaunchedEffect(desk, other, sounds) { other?.let { desk.run(sounds, it) } }
    val side = Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space16)
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        // At least as high as the glass leaves it, so that the pictures take what is free, and higher where the least of all needs it.
        val rooms =
            Modifier
                .weight(WHOLE)
                .goesOn(scroll)
                .verticalScroll(scroll)
                .height(IntrinsicSize.Min)
        Column(rooms, Arrangement.spacedBy(Studio.dimens.space8)) {
            val there = other?.let { roomSide(it, desk.reel(it), names[others.indexOf(it)].name, phone.pictures) }
            val here = roomSide(desk.here, desk.reel(desk.here), shownName(sent(desk.here.bench.note)), phone.pictures)
            twoRooms(here, there, { desk.heard }, reasons.shown, Modifier.weight(WHOLE))
            roomNames(names, chosen, { desk.choose(others[it]) })
            whySilent(reasons.why(desk.broken, desk.mute), side)
            Row(side, Arrangement.spacedBy(Studio.dimens.space8), Alignment.CenterVertically) {
                Box(Modifier.weight(WHOLE)) {
                    if (other != null && !desk.broken) turnKey(desk.heard != null, desk::press, Modifier.fillMaxWidth())
                }
                wordsSwitch(reasons, { words.ask(!reasons.shown) })
            }
        }
        Column(side.padding(top = Studio.dimens.space8, bottom = Studio.dimens.space12).heightIn(min = barHeight())) {
            if (chosen != null) {
                val label = Studio.lexicon.text(P62Words.ANSWER, "place" to names[chosen].name)
                answerKey(label, names[chosen].wrong) { answer(Target.File(others[chosen].bench.note)) }
            }
        }
    }
}

/** Only the room is looked at here, so only its picture is read. */
@Composable
private fun roomSide(
    desk: BenchDesk,
    reel: Reel,
    name: String,
    pictures: BenchPictures,
): RoomSide {
    val room =
        remember(desk) {
            with(
                desk.bench,
            ) { SoundBench(note, file, lengthMs, layers.filter { it.kind == LayerKind.ROOM }, emptyList()) }
        }
    val scene = rememberScene(room, reel, pictures)
    return remember(desk, reel, name, scene) { RoomSide(name, desk.bench, scene, reel) }
}

/** Who sent it and when. */
@Composable
private fun roomChoices(
    others: PersistentList<BenchDesk>,
    desk: RoomsDesk,
    sent: (AssetId) -> Bench.Sent?,
): PersistentList<RoomChoice> {
    val names = counted(others.map { shownName(sent(it.bench.note)) })
    return names.zip(others) { name, other -> RoomChoice(name, desk.wrong(other)) }.toPersistentList()
}

/** Two of the same minute are counted, because a name must mean one recording. */
internal fun counted(names: List<String>): List<String> =
    names.mapIndexed { at, name ->
        val before = names.take(at).count { it == name }
        if (before == FIRST) name else "$name (${before + NEXT})"
    }

@Composable
internal fun shownName(sent: Bench.Sent?): String {
    val at = sent?.at ?: return sent?.name.orEmpty()
    // The year is the same for all of them and takes the room of a name.
    val day = at.date.format().substringBeforeLast(' ')
    return Studio.lexicon.text(P62Words.SENT, "name" to sent.name, "day" to day, "time" to at.clock.format())
}
