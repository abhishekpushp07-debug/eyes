MODULE = ':script:model'
P = 'studio.script.model.'
TESTS = [P + 'story.FieldTest', P + 'story.RaidRunTest', P + 'story.FollowRunTest', P + 'story.WatchRunTest', P + 'WordsTest']
S = 'script/model/src/main/kotlin/studio/script/model/story/'
W = 'script/model/src/main/kotlin/studio/script/model/words/P65Words.kt'
BREAKS = [
    ('08_openTail', S + 'Order.kt', 'target.openTail', 'false'),
    ('08_lastWord', S + 'Order.kt', 'moves.lastOrNull { it.at == at }', 'moves.firstOrNull { it.at == at }'),
    ('08_worst', S + 'Order.kt', 'maxOf(this, other)', 'minOf(this, other)'),
    ('08_whole', S + 'Order.kt', 'target.items.map { move(it) ?: return null }', 'target.items.mapNotNull { move(it) }'),
    ('08_capital', S + 'Order.kt', 'what.folded', 'what.folded.lowercase()'),
    ('08_near', S + 'Field.kt', 'if (near) NEAR else FAR', 'if (near) FAR else NEAR'),
    ('09_minute', S + 'RaidRun.kt', 'it.arrives <= now', 'it.arrives < now'),
    ('09_cellar', S + 'RaidRun.kt', 'doors.keys.containsAll(sent.values)', 'true'),
    ('09_twice', S + 'RaidRun.kt', 'sent.size < order.moves.size', 'false'),
    ('09_together', S + 'RaidRun.kt', 'there.sumOf { it.unit.strength } >= strength', 'there.maxOf { it.unit.strength } >= strength'),
    ('09_matters', S + 'RaidRun.kt', 'if (matters) Degree.LOST else Degree.COSTLY', 'Degree.LOST'),
    ('09_worst', S + 'RaidRun.kt', 'runs.map { it.degree }.fold(Degree.CLEAN, Degree::and)', 'runs.firstOrNull()?.degree ?: Degree.CLEAN'),
    ('09_time', S + 'RaidRun.kt', 'steps.sortedBy { it.minute }', 'steps'),
    ('09_heldBy', S + 'RaidRun.kt', 'there.first().unit.id', 'there.last().unit.id'),
    ('09_otherDoor', S + 'RaidRun.kt', 'it.at == door && it.minute < arrives', 'it.minute < arrives'),
    ('10_looksOnce', S + 'FollowRun.kt', 'times(event) == FIRST', 'true'),
    ('10_sight', S + 'FollowRun.kt', 'times(event) >= truth.sight', 'times(event) > truth.sight'),
    ('10_patience', S + 'FollowRun.kt', 'times(Event.NOTICED) >= truth.patience', 'times(Event.NOTICED) > truth.patience'),
    ('10_corner', S + 'FollowRun.kt', 'move.at == corner.at', 'true'),
    ('10_behind', S + 'FollowRun.kt', 'move.what == FieldBrief.step(turn.way, near = false)', 'true'),
    ('10_tooLong', S + 'FollowRun.kt', 'order.moves.size <= corners.size', 'true'),
    ('11_window', S + 'WatchRun.kt', 'frame in it.from..it.to', 'frame in it.from until it.to'),
    ('11_roll', S + 'WatchRun.kt', 'frames.size > shots', 'false'),
    ('11_otherClip', S + 'WatchRun.kt', 'it.at == clip.value', 'true'),
    ('11_best', S + 'WatchRun.kt', 'frames.minOfOrNull(truth::degree)', 'frames.maxOfOrNull(truth::degree)'),
    ('11_seconds', S + 'WatchRun.kt', 'maxOf(free, (sight.frame * SECOND_MS + fps - ONE) / fps)', '(sight.frame * SECOND_MS + fps - ONE) / fps'),
    ('03_noLine', W, 'AT to Line("{door}: {what}", "{door}: {what}", "{door}: {what}")', '"field.run.att" to Line("{door}: {what}", "{door}: {what}", "{door}: {what}")'),
    ('03_latin', W, 'Line("Aaram se chalo", "आराम से चलो", "Take it slow")', 'Line("Aaram se chalo", "Aaram se chalo", "Take it slow")'),
    ('03_slot', W, 'Line("{name} der se aaye", "{name} देर से आए", "{name} is too late")', 'Line("{name} der se aaye", "देर से आए", "{name} is too late")'),
    ('03_english', W, 'Line("Paas raho", "पास रहो", "Stay close")', 'Line("Paas raho", "पास रहो", "Paas raho")'),
    ('03_halfHindi', W, 'Line("Door raho", "दूर रहो", "Stay back")', 'Line("Door raho", "Door रहो", "Stay back")'),
    ('03_tag', 'script/model/src/main/kotlin/studio/script/model/Words.kt', 'tag.substringBefore(\'-\').equals("hi", ignoreCase = true)', 'tag.startsWith("hi", ignoreCase = true)'),
]
