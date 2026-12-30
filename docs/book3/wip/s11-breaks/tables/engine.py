MODULE = ':engine'
F = 'studio.engine.field.'
TESTS = [F + 'FieldAnswerTest', F + 'KeptOrderTest', F + 'KeptPictureTest', 'studio.engine.query.FieldQueryTest', 'studio.engine.SavedPlayerTest']
S = 'script/model/src/main/kotlin/studio/script/model/story/'
E = 'engine/src/main/kotlin/studio/engine/'
A, K, Q = E + 'field/FieldAnswer.kt', E + 'field/KeptOrder.kt', E + 'query/Field.kt'
BREAKS = [
    ('12_lastOption', S + 'FieldAnswers.kt', 'options.indices.firstOrNull { index -> options[index].targets.any { end(it) == end } }', 'options.indices.lastOrNull { index -> options[index].targets.any { end(it) == end } }'),
    ('12_firstOrderOnly', S + 'FieldAnswers.kt', 'Order.of(answer)?.let(scene::play)?.degree', 'Order.of(answer)?.takeIf { it.moves.isNotEmpty() }?.let(scene::play)?.degree'),
    ('12_playedAnew', A, 'input.option ?: pack.fieldOption(input.interaction, input.target)', 'pack.fieldOption(input.interaction, input.target)'),
    ('12_number', A, 'input.target !is Target.Pick', 'true'),
    ('12_orderForgotten', A, 'pick(Input.Choose(input.interaction, option), input.target)', 'pick(Input.Choose(input.interaction, option), Target.Pick(option))'),
    ('12_compact', A, 'listOf(it.at, it.what)', 'listOf(it.what, it.at)'),
    ('12_silence', E + 'vm/ResolveDialog.kt', 'unanswered(interaction) ?: fieldSilence(interaction)', 'unanswered(interaction)'),
    ('12_silenceFirst', E + 'vm/ResolveDialog.kt', 'unanswered(interaction) ?: fieldSilence(interaction)'.replace('  ', ' '), 'fieldSilence(interaction) ?: unanswered(interaction)'),
    ('12_noPicture', A, 'issue == null', 'false'),
    ('12_oldMiss', A, 'input.option != Input.UNANSWERED', 'true'),
    ('12_anyTool', A, 'fieldScene(input.interaction) != null', 'true'),
    ('12_pictureLast', S + 'WatchRun.kt', 'order.moves.mapNotNull { it.what.toIntOrNull() }', 'order.moves.mapNotNull { it.what.toIntOrNull() }.takeLast(1)'),
    ('12_pictureMinute', E + 'field/KeptPicture.kt', 'seen.lastOrNull { it.frame <= picture.frame }', 'seen.firstOrNull { it.frame >= picture.frame }'),
    ('13_nextEvening', E + 'session/ViewState.kt', 'Player(coached, pagePins = pages, watched = player.watched, looks = looks)', 'Player(coached, pagePins = pages, watched = player.watched, looks = looks, ordering = player.ordering)'),
    ('13_halfGiven', K, 'false.takeIf { intent.given }', 'false.takeIf { intent.given || true }'),
    ('13_truthInView', Q, 'brief.copy(corners = seen)', 'brief'),
    ('13_otherQuestion', K, 'it.ask == interaction?.index', 'true'),
    ('13_ahead', K, 'ordering()?.given != null && keptOrder() == order', 'keptOrder() == order'),
    ('13_anyOrder', K, 'keptOrder() == order', 'true'),
    ('13_clockStopsEarly', K, 'input.interaction == interaction?.index && ordering()?.given != null', 'input.interaction == interaction?.index && keptOrder() != null'),
    ('13_clockRuns', K, 'input.interaction == interaction?.index', 'false'),
    ('13_changesAfter', K, 'ordering()?.given != null || !follows(intent)', '!follows(intent)'),
    ('13_paused', K, 'status != SessionStatus.PLAYING', 'false'),
    ('13_oldEvening', K, 'intent.playback != playback', 'false'),
    ('13_wayBack', K, 'intent.order.moves.take(behind.size) == behind', 'true'),
    ('13_halfWalk', K, 'if (intent.given) scene.play(intent.order) else Field.view(this, intent.order)', 'Field.view(this, intent.order)'),
    ('13_allCorners', Q, 'brief.corners.take(if (over) gone else gone.inc())', 'brief.corners'),
    ('13_nextAfterEnd', Q, 'if (over) gone else gone.inc()', 'gone.inc()'),
    ('13_onAfterEnd', Q, 'if (view.run.over) null else after(Order(view.order.moves + move))', 'after(Order(view.order.moves + move))'),
    ('13_minute', Q, 'it.step.minute <= minute', 'it.step.minute < minute'),
    ('13_callAgain', S + 'FieldRun.kt', 'now.toSet()', 'emptySet()'),
    ('13_sign', S + 'FieldRun.kt', 'signs[step.unit] ?: it.sign', 'it.sign ?: signs[step.unit]'),
    ('13_heldBy', S + 'RaidRun.kt', 'there.first().unit.id', 'there.last().unit.id'),
    ('13_draftLost', E + 'session/SessionSave.kt', 'frame.viewState.withDraftDismissal(state.dismissedDraft)', 'frame.viewState.let { v -> v.copy(player = v.player.copy(ordering = v.player.ordering?.takeIf { it.given != null })) }.withDraftDismissal(state.dismissedDraft)'),
    ('13_givenLost', E + 'session/SessionSave.kt', 'frame.viewState.withDraftDismissal(state.dismissedDraft)'.replace(' ', ''), 'frame.viewState.let { v -> v.copy(player = v.player.copy(ordering = null)) }.withDraftDismissal(state.dismissedDraft)'),
]
# one expression twice: only one of the two can stay as a text
BREAKS = [b for b in BREAKS if b[0] not in ('12_silenceFirst', '13_givenLost')]
