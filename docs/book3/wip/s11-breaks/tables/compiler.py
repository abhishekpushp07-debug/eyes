MODULE = ':script:compiler'
P = 'studio.script.compiler.'
TESTS = [P + 'FieldBindingTest', P + 'FieldAssetsTest', P + 'bind.BindingsReferenceTest']
B = 'script/compiler/src/main/kotlin/studio/script/compiler/bind/FieldSpec.kt'
C = 'script/compiler/src/main/kotlin/studio/script/compiler/check/FieldCheck.kt'
BREAKS = [
    ('14_frameTwice', B, 'sight.take(index).any { it.frame == sight[index].frame }', 'false'),
    ('14_noDoor', B, 'runner.doors.isEmpty()', 'false'),
    ('14_threeSeconds', B, 'fps * LONG_ENOUGH', 'fps * LONG_ENOUGH - fps'),
    ('14_twinDoors', B, 'choices.values.take(index).any { it.sounds(words) }', 'false'),
    ('14_twinUnits', B, 'this.unit.take(index).any { it.sign.sounds(unit.sign) }', 'false'),
    ('14_twinIds', B, 'this.unit.take(index).none { it.id.sounds(unit.id) }', 'true'),
    ('14_noId', B, 'unit.id.isNotBlank()', 'true'),
    ('14_nobodysEyes', B, 'corner.eyes?.isBlank() == true', 'false'),
    ('14_fromInside', B, 'shown.to - shown.from + ONE', 'shown.to - shown.from'),
    ('14_anyPlan', B, 'AssetId.of(file).getOrNull() == null', 'file.isBlank()'),
    ('14_emptyCue', B, 'corner.cue.isBlank()', 'corner.cue.isEmpty()'),
    ('14_wayUnknown', B, 'corner.right !in ways', 'false'),
    ('14_betterHides', B, 'best(it.frame) == shown.degree', 'true'),
    ('14_mute', B, 'call.indices.filter { call[it].line.isBlank() }', 'call.indices.filter { false }'),
    ('14_twoScenes', C, 'rows.take(index).any { it.at == row.at }', 'false'),
    ('14_retry', C, 'episode.pack.interactions[question].resolve == Resolution.RETRY', 'false'),
    ('14_signTwice', C, 'unit && call.sign != null', 'false'),
    ('14_oneOfItsOrders', C, 'ends[index].isEmpty() || null in ends[index]', 'ends[index].filterNotNull().isEmpty()'),
    ('14_silent', C, 'row.walk != null && runsOut', 'false'),
    ('14_listDelay', C, 'it["optionDelayMs"] != null', 'false'),
    ('14_listAlways', C, 'it["optionPolicy"] == "always"', 'false'),
    ('14_farForgotten', C, 'listOf(true, false)', 'listOf(true)'),
    ('14_afterWindow', C, 'listOf(it.from, it.to.inc())', 'listOf(it.from)'),
    ('14_nobodySent', C, 'listOf(null) + brief.doors.keys.map { Order.Move(it, unit.id) }', 'brief.doors.keys.map { Order.Move(it, unit.id) }'),
    ('14_stopSilent', C, 'orders.size > MOST', 'false'),
    ('14_firstEnd', C, 'tried.ends.entries.firstOrNull { it.key !in taken }', 'tried.ends.entries.firstOrNull()'),
    ('14_bareHidden', C, 'found.any { it.severity == Severity.ERROR }', 'found.isNotEmpty()'),
    ('14_otherQuestion', C, 'episode.asked(row.at)?.takeIf(::isScene)', 'episode.asked(row.at)'),
    ('14_wornAtTwo', C, 'lines.withIndex().drop(OFTEN)', 'lines.withIndex().drop(OFTEN.dec())'),
    ('14_nobodySays', C, '!unit && call.sign.isNullOrBlank()', 'false'),
    ('14_clipKind', 'script/model/src/main/kotlin/studio/script/model/story/Field.kt', 'val fps: Int = FPS', 'val fps: Int = FPS'),
]
BREAKS = BREAKS[:-1]
