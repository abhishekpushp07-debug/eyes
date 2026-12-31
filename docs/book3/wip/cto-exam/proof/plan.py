"""What proof.py runs. A patch: (branch, module, classes). A break: (pocket, module, classes, name, [(file, right, wrong)], what is expected)."""
JOINED, S11, S15 = 'origin/book3/joined', 'origin/book3/s11', 'origin/book3/s15'
BASE = '4ecaa34b6'  # where the P65 patches were written
OUT = '/home/user/examiner-out'

PATCHES = [  # (name up to the first '-', branch, module, classes)
    ('P75.14', JOINED, ':panel', ['SeasonReachTest']),
    ('P53.02', JOINED, ':script:compiler', ['WatchRowsTest']),
    ('P53.08', JOINED, ':script:compiler', ['FairWatchTest']),
    ('P56.08', JOINED, ':script:compiler', ['RoundEndTest']),
    ('P61.14', JOINED, ':script:compiler', ['ClockBindingTest']),
    ('T', JOINED, ':script:compiler', ['CompareBindingTest']),
    ('P75.04', JOINED, 'python', ['tools/book3/test_season_debt.py']),
    ('P53.16', JOINED, ':surfaces', ['ChannelSheetTest']),
    ('P71.16', JOINED, ':surfaces', ['StatementDeskTest']),
    ('P57.20', JOINED, ':ui:settings', ['AfterShotsTest']),
    ('P58.14', JOINED, ':ui:phone', ['PictureSheetTapTest']),
    ('P58.16', JOINED, ':apps:photos', ['ClipPageTest']),
    ('P65.03', S11, ':script:model', ['WordsTest']),
    ('P65.08', S11, ':script:model', ['FieldTest', 'RaidRunTest']),
    ('P65.12', S11, ':engine', ['ExaminerOrderTest']),
    ('P65.13', S11, ':engine', ['KeptOrderTest']),
    ('P65.14', S11, ':script:compiler', ['ExaminerFieldTest']),
    ('P65.15', S11, ':sim', ['ExaminerFieldTest']),
    ('P65.04', S11, 'build-logic', ['LedgerCheckTaskTest']),
    ('P65.06', S11, 'build-logic', ['GateScopeTest']),
    ('P65.02', S11, ':ui:settings', ['SettingsRowTest']),
    ('P65.17', S11, ':surfaces', ['ExaminerSmallPhoneTest']),
    ('P72.09', S15, ':script:compiler', ['SealBindingTest']),
]

E, S = 'engine/src/main/kotlin/studio/engine', 'surfaces/src/main/kotlin/studio/surfaces'
VIEW, CUT, SAME = f'{E}/session/ViewState.kt', f'{E}/ending/Cut.kt', 'sim/src/main/kotlin/studio/sim/SameStory.kt'
SIGNS, MEAN = f'{E}/query/WatchSigns.kt', f'{E}/phone/Meanwhile.kt'
FILM, STUDIO = (f'media/video/src/main/kotlin/studio/media/video/host/rules/{name}.kt' for name in ('FilmPlayback', 'StudioVideo'))
OBJ, MARK = f'{S}/hearing/Objection.kt', f'{S}/timeline/SilenceMark.kt'
RED, GREEN, TOLD = 'red', 'green', 'to be seen'


def unsaved(field, kind, form):
    keep = '        @EncodeDefault(EncodeDefault.Mode.NEVER)\n' + (f'        @Serializable(with = {form}::class)\n' if form else '')
    return [(VIEW, f'{keep}        val {field}: {kind}', f'        @kotlinx.serialization.Transient\n        val {field}: {kind}')]


SAVES = ['SavedPlayerTest', 'HistoricalSaveTest', 'ReplayerTest']
VIDEO = ['StudioVideoTest', 'StudioVideoOrdersTest', 'FakeVideoEngineTest']
THUMB = ['SilenceMarkTest', 'NightHandTest', 'TouchedTest', 'NightToolTest']

BREAKS = [
    # P75.14 and P53.02 with my own test beside them (PATCH+ is put in first)
    ('P75.14', ':panel', ['SeasonReachTest'], 'PATCH+the epilogue is no end', [('panel/src/main/kotlin/studio/panel/SeasonReach.kt', 'behind >= last.episode ->', 'behind == last.episode ->')], RED),
    ('P75.14', ':panel', ['SeasonReachTest'], 'the epilogue is no end, without my test', [('panel/src/main/kotlin/studio/panel/SeasonReach.kt', 'behind >= last.episode ->', 'behind == last.episode ->')], TOLD),
    ('P53.02', ':script:compiler', ['WatchRowsTest'], 'PATCH+a phone in a hand needs a name', [('script/compiler/src/main/kotlin/studio/script/compiler/check/WatchRows.kt', 'row.through == player && row.way != WatchWay.IN_HAND && row.name.isEmpty()', 'row.through == player && row.name.isEmpty()')], RED),
    ('P53.02', ':script:compiler', ['WatchRowsTest'], 'a phone in a hand needs a name, without my test', [('script/compiler/src/main/kotlin/studio/script/compiler/check/WatchRows.kt', 'row.through == player && row.way != WatchWay.IN_HAND && row.name.isEmpty()', 'row.through == player && row.name.isEmpty()')], TOLD),
    # P71.05
    ('P71.05', ':engine', ['ComposedJournalTest', 'HalfWrittenTest'], 'his last word is not kept', [(f'{E}/paper/HalfWritten.kt', 'ViewState.Writing(intent.ask, intent.page.picked)', 'ViewState.Writing(intent.ask, intent.page.picked.run { if (size > 1) removingAt(lastIndex) else this })')], RED),
    ('P71.05', ':engine', ['ComposedJournalTest', 'HalfWrittenTest'], 'another paper is taken too', [(f'{E}/paper/HalfWritten.kt', '    if (view.pack?.statement(intent.ask) != intent.page.statement) return viewState\n', '')], RED),
    ('P71.05', ':engine', ['ComposedJournalTest', 'HalfWrittenTest', 'SavedPlayerTest'], 'what he writes waits for his next answer before it is saved', [(f'{E}/session/SessionSave.kt', 'if (!replacement && previous == current && view == latest.view) return', 'if (!replacement && previous == current) return')], RED),
    ('P71.05', ':engine', ['ComposedJournalTest', 'HalfWrittenTest'], 'the clauses go into history backwards', [(f'{E}/session/ReplayCodes.kt', 'for (clause in paper.picked) addWord(clause)', 'for (clause in paper.picked.asReversed()) addWord(clause)')], RED),
    # P52.13
    ('P52.13', ':engine', ['MeanwhileTest', 'HandOverStopTest'], 'a restore gives the last row twice', [(f'{E}/director/HandOverPlayback.kt', 'event.item.seq <= last) continue', 'event.item.seq < last) continue')], RED),
    ('P52.13', ':engine', ['MeanwhileTest', 'HandOverStopTest'], 'after a restore each row comes as if it came now', [(f'{E}/director/RestorePlayback.kt', 'if (world.cameAway(event.item.seq)) settle(event.context, event.item) else replay(event, places)', 'replay(event, places)')], RED),
    ('P52.13', ':engine', ['MeanwhileTest', 'HandOverStopTest'], 'the clock runs through their minutes', [(MEAN, 'copy(clock = clock, away', 'copy(away')], RED),
    ('P52.13', ':engine', ['MeanwhileTest', 'HandOverStopTest'], 'the first unread row is not counted', [(MEAN, 'it >= from && raw', 'it > from && raw')], RED),
    # P52.06
    *[('P52.06', ':engine', SAVES, f'the save forgets {field}', unsaved(field, kind, form), RED) for field, kind, form in (
        ('laid', 'PersistentList<Target>', 'SavedList'), ('names', 'PersistentMap<String, String>', 'SavedMap'), ('kept', 'PersistentList<Target>', 'SavedList'),
        ('looks', 'PersistentList<Look>', 'SavedList'), ('creditsSeen', 'Boolean', None), ('ordering', 'Ordering?', None))],
    # P63.26
    ('P63.26', ':engine', ['SetForLaterTest', 'StructureHashTest'], 'a line that sends itself keeps the old shape', [('script/model/src/main/kotlin/studio/script/model/pack/StructureHash.kt', 'if (op.meta.sendsItself) "say itself" else "say"', '"say"')], RED),
    ('P63.26', ':engine', ['SetForLaterTest'], 'it waits for a tap', [(f'{E}/vm/OpsSend.kt', '!op.meta.dated && !op.meta.sendsItself &&', '!op.meta.dated &&')], RED),
    ('P63.26', ':engine', ['SetForLaterTest'], 'the world does not know when it was set', [(f'{E}/vm/ItemHash.kt', ' + setAt?.let { ".set.${it.epochMinute}" }.orEmpty()', '')], RED),
    # P53.10
    ('P53.10', ':engine', ['WatchSignsTest', 'WatchPropertyTest'], 'the sign outlives the window', [(SIGNS, 'any { it.openAt(now) && it.read(message) }', 'any { it.read(message) }')], RED),
    ('P53.10', ':engine', ['WatchSignsTest', 'WatchPropertyTest'], 'a message taken back does not count as the next item', [(SIGNS, 'is Item.Bubble, is Item.Deleted -> true', 'is Item.Bubble -> true')], RED),
    ('P53.10', ':engine', ['WatchSignsTest', 'WatchPropertyTest'], 'the sign stands after the end', [(SIGNS, '    if (frame.status != SessionStatus.PLAYING) return false\n', '')], RED),
    ('P53.10', ':engine', ['WatchSignsTest', 'WatchPropertyTest'], 'the sign stands though the account is gone', [(SIGNS, 'it.read(message) } && !gone(peer)', 'it.read(message) }')], RED),
    # P72.03
    ('P72.03', ':script:compiler', ['RoadsTest'], '6,000 seasons', [('script/compiler/src/test/kotlin/studio/script/compiler/check/RoadsTest.kt', 'SEASONS = 600\n', 'SEASONS = 6_000\n')], GREEN),
    # P73.19
    ('P73.19', ':engine', ['CutTest'], 'to the end of the season from every road', [('engine/src/test/kotlin/studio/engine/ending/CutTest.kt', 'WHOLE_ROADS = 11L', 'WHOLE_ROADS = 66L')], GREEN),
    ('P73.19', ':engine', ['CutTest'], 'ADDED: a question he never came to gives nothing', [('engine/src/test/kotlin/studio/engine/ending/CutTest.kt', '        assertNull(file.cut(mini.title, other.pack', '        assertNull(file.cut(mini.title, mini.pack(mini.episodes.first), Turn(mini.episodes.first, 4_000, BOTH), NOW))\n        assertNull(file.cut(mini.title, other.pack')], GREEN),
    ('P73.19', ':engine', ['CutTest', 'SecondRoadTest'], 'one input too many', [(CUT, 'journal.inputs.take(inputs)', 'journal.inputs.take(inputs + 1)')], RED),
    ('P73.19', ':engine', ['CutTest', 'SecondRoadTest'], 'an old road that no longer fits counts as exact', [(CUT, 'return found.takeIf { again?.tells(result, pack) == true }', 'return found.takeIf { again?.tells(result, pack) != null }')], RED),
    # P69.08
    ('P69.08', ':sim', ['SameStoryTest'], 'a moved minute is only other words', [(SAME, 'is Op.Say -> at\n', 'is Op.Say -> null\n')], RED),
    ('P69.08', ':sim', ['SameStoryTest'], 'the walks compare a world with itself', [(SAME, 'WorldHash.of(before.world) != WorldHash.of(after.world)', 'WorldHash.of(before.world) != WorldHash.of(before.world)')], RED),
    ('P69.08', ':sim', ['SameStoryTest'], 'the saves are compared with themselves', [(SAME, 'save.worlds(title, old) != save.worlds(title, new)', 'save.worlds(title, new) != save.worlds(title, new)')], RED),
    # P68.14, the pure half
    ('P68.14', ':sim', ['PlaceTiersTest'], 'the tape is answered with its ends turned', [(f'{E}/place/Places.kt', 'let { (a, b) -> reading(place, a, b) }', 'let { (a, b) -> reading(place, b, a) }')], TOLD),
    # P58.03: no break, its limit measured three times with nobody beside it
    *[('P58.03', ':engine', ['GalleryViewTest.twoThousandPhotosAreReadyInTime'], f'ALONE, look {number}', [], GREEN) for number in (1, 2, 3)],
    # Android
    ('P68.14', ':surfaces', ['PlaceSessionTest', 'PlaceAnswerTest', 'PlaceScreenTest'], 'his finger takes the thing behind', [(f'{S}/place/PlaceSession.kt', 'under.firstOrNull { it in wanted', 'under.lastOrNull { it in wanted')], RED),
    ('P70.18', ':surfaces', ['ObjectionTest', 'ObjectionMountedTest'], 'a touch on the very end counts', [(OBJ, ' || time.leftAt(moment) == AT_ONCE) return false', ') return false')], RED),
    ('P70.18', ':surfaces', ['ObjectionTest', 'ObjectionMountedTest'], 'a finger from before counts', [(OBJ, 'if (over || moment - began < readyMs || ', 'if (over || ')], RED),
    ('P70.18', ':surfaces', ['ObjectionTest', 'ObjectionMountedTest'], 'after the breath his papers lie open at once', [(OBJ, 'late = breath != null', 'late = false')], RED),
    ('P54.12', ':media:video', VIDEO, 'a closed film keeps its decoder', [(FILM, '        pause()\n        drop()\n        closed = true', '        pause()\n        closed = true')], RED),
    ('P54.12', ':media:video', VIDEO, 'the next film asks before the last one gave back', [(STUDIO, '        open.asReversed().forEach { (role, film) -> if (role !in granted) film.drop() }\n        open.forEach { (role, film) -> film.seat(role, role in granted) }\n', '        open.forEach { (role, film) -> film.seat(role, role in granted) }\n        open.asReversed().forEach { (role, film) -> if (role !in granted) film.drop() }\n')], RED),
    ('P54.12', ':media:video', VIDEO, 'a film that lost its window keeps its decoder', [(FILM, '        surface = null\n        drop()\n', '        surface = null\n')], RED),
    *[('P67.10', ':surfaces', THUMB, f'{name} {right:.0f} becomes {wrong:.0f} ms', [(MARK, line.format(right), line.format(wrong))], TOLD) for name, line, right, wrong in (
        ('SETTLES', 'SETTLES: Double = {}', 120.0, 180.0), ('SETTLES', 'SETTLES: Double = {}', 120.0, 60.0), ('DONE', 'DONE: Double = {}', 300.0, 420.0),
        ('DONE', 'DONE: Double = {}', 300.0, 200.0), ('LONG', 'LONG = {}', 400.0, 600.0), ('LONG', 'LONG = {}', 400.0, 310.0))],
]
