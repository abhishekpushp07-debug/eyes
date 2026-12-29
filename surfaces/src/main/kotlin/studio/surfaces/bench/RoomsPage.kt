package studio.surfaces.bench

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.SecondaryButton

/**
 * Which of his recordings was made in the same place: this one on the left of the line, one after the other on its right. The key
 * that answers names the recording, so nobody answers with one that he only listened to.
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
    val reasons = rememberWordReasons(phone.titleSilent(), words).copy(broken = desk.broken)
    val names = roomChoices(others, desk, sent)
    val other = desk.other(others)
    val chosen = others.indexOf(other).takeIf { it >= FIRST }
    LaunchedEffect(desk, other, sounds) { other?.let { desk.run(sounds, it) } }
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0), Arrangement.spacedBy(Studio.dimens.space8)) {
        val there = other?.let { roomSide(it, names[others.indexOf(it)].name, phone.pictures) }
        val here = roomSide(desk.here, shownName(sent(desk.here.bench.note)), phone.pictures)
        twoRooms(here, there, { desk.heard }, reasons.shown, Modifier.weight(WHOLE))
        roomNames(names, chosen, { desk.choose(others[it]) })
        val side = Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space16)
        Row(side, Arrangement.spacedBy(Studio.dimens.space8), Alignment.CenterVertically) {
            Box(Modifier.weight(WHOLE)) {
                if (other != null && !desk.broken) turnKey(desk.heard != null, desk::press, Modifier.fillMaxWidth())
            }
            wordsSwitch(reasons, { words.ask(!reasons.shown) })
        }
        Column(side.padding(bottom = Studio.dimens.space12).heightIn(min = barHeight())) {
            if (chosen != null) sameRoom(names[chosen]) { answer(Target.File(others[chosen].bench.note)) }
        }
    }
}

/** After a miss the key steps back like the hollow pin, and still answers. */
@Composable
private fun sameRoom(
    room: RoomChoice,
    press: () -> Unit,
) {
    val label = Studio.lexicon.text(P62Words.ANSWER, "place" to room.name)
    if (room.wrong) {
        SecondaryButton(label, press, Modifier.fillMaxWidth())
    } else {
        PrimaryButton(label, press, Modifier.fillMaxWidth())
    }
}

/** Only the room is looked at here, so only its picture is read. */
@Composable
private fun roomSide(
    desk: BenchDesk,
    name: String,
    pictures: BenchPictures,
): RoomSide {
    val room =
        remember(desk) {
            with(
                desk.bench,
            ) { SoundBench(note, file, lengthMs, layers.filter { it.kind == LayerKind.ROOM }, emptyList()) }
        }
    val scene = rememberScene(desk, pictures, room)
    return remember(desk, name, scene) { RoomSide(name, desk.bench, scene, desk.reel) }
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
private fun shownName(sent: Bench.Sent?): String {
    val at = sent?.at ?: return sent?.name.orEmpty()
    // The year is the same for all of them and takes the room of a name.
    val day = at.date.format().substringBeforeLast(' ')
    return Studio.lexicon.text(P62Words.SENT, "name" to sent.name, "day" to day, "time" to at.clock.format())
}
