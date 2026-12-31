MODULE = ':surfaces'
S = 'surfaces/src/main/kotlin/studio/surfaces/film/'
L = 'apps/chat/src/main/kotlin/studio/apps/chat/media/LiveFilm.kt'
Q = 'engine/src/main/kotlin/studio/engine/query/FilmQuery.kt'
T = 'ui/phone/src/main/kotlin/studio/ui/phone/shell/ToolMemory.kt'
P, W, G, M, O = S + 'FilmPages.kt', S + 'FilmPlaces.kt', S + 'FilmPageState.kt', S + 'FilmMemory.kt', S + 'WallWritten.kt'
TESTS = ['studio.surfaces.' + n for n in ('FilmPagesTest', 'FilmRowTest', 'FilmPluginTest', 'FilmReturnTest', 'FilmKeptTest', 'FilmAgainTest', 'FilmVisitTest', 'FilmWrittenTest', 'QuestionKeptTest', 'FilmRoomTest', 'FilmLeavesLineTest')]
ROOT = '/tmp/claude-0/s/678034537761/scratchpad/e/'
FILES = {'surfaces/src/test/kotlin/studio/surfaces/FilmConversation.kt': open(ROOT + 'FilmConversation.more.kt').read(),
         'surfaces/src/test/kotlin/studio/surfaces/FilmLeavesLineTest.kt': open(ROOT + 'FilmLeavesLineTest.kt').read()}
BREAKS = [
    # The code of S04 before my mends.
    ('old-tool-wins', G, 'spot !in places && it.spot() == spot', 'it.spot() == spot'),
    ('old-walls-unordered', M, 'laid.keys.filterIsInstance<Int>().sorted()', 'laid.keys.filterIsInstance<Int>()'),
    ('old-tools-any-shape', T, '(activity?.consumeRestored(NAME) as? Map<*, *>)?.tables()', '(activity?.consumeRestored(NAME) as? Map<String, Map<String, List<Any?>>>)'),
    ('old-empty-page', P, 'memory::saved', 'memory::save'),
    # The frame is not kept, or kept for somebody else.
    ('frame-lost', W, 'at(FRAME) ?: START', 'START'),
    ('zoom-lost', W, 'if (near.size < NEAR.count()) FilmZoom() else near.let { (scale, x, y) -> FilmZoom(scale, Offset(x, y)) }', 'FilmZoom()'),
    ('marks-lost', W, 'marks ?: FilmMarks()', 'FilmMarks()'),
    ('message-forgotten', W, 'FilmSpot(AssetId(it), message(MESSAGE))', 'FilmSpot(AssetId(it), null)'),
    ('any-film-is-this-one', W, 'all.entries.lastOrNull { it.key.film == film }', 'all.entries.lastOrNull()'),
    ('the-first-not-the-last', W, 'message?.let { FilmSpot(film, it) } ?: last(film)?.key ?: FilmSpot(film)', 'message?.let { FilmSpot(film, it) } ?: all.keys.firstOrNull { it.film == film } ?: FilmSpot(film)'),
    ('second-message-goes-on', W, 'all[spot] ?: all[FilmSpot(spot.film)] ?: FilmPlace()', 'all[spot] ?: last(spot.film)?.value ?: FilmPlace()'),
    ('question-left-nothing', W, 'all[FilmSpot(spot.film)]', '(null as FilmPlace?)'),
    ('marks-stay-behind', W, 'last(spot.film)?.value?.marks ?: place.marks', 'place.marks'),
    ('open-one-not-asked', W, 'left - open.keys + open.mapValues { (_, page) -> page.place }', 'left'),
    ('runs-on-behind-him', W, 'page.place.copy(runs = false)', 'page.place'),
    ('behind-the-end', W, 'frame.coerceIn(frames)', 'frame'),
    ('end-of-a-longer-film', W, 'marks.to?.takeIf { it in frames && it >= (from ?: it) }', 'marks.to'),
    ('no-number-is-a-zoom', W, 'at<Float>(it)?.takeIf(Float::isFinite)', 'at<Float>(it)'),
    # The settings, or a killed app.
    ('films-not-read', M, 'saved.at<List<*>>(FILMS).orEmpty()', 'emptyList<Any>()'),
    ('open-not-read', M, 'saved.message(OPEN)', '(null as OpenFilm?)'),
    ('list-not-read', M, 'saved.at(CHOSEN)', '(null as Boolean?)'),
    ('walls-not-read', M, 'saved.at<Map<*, *>>(WALLS).orEmpty()', 'emptyMap<Any, Any>()'),
    ('old-walls-dropped', M, 'written + walls.mapValues { (_, wall) -> wall.save() }', 'walls.mapValues { (_, wall) -> wall.save() }'),
    ('clocks-of-the-wall-before', M, '(here ?: before)', 'here'),
    ('clocks-of-any-wall', M, 'earlier == null && it.isAbout(wall.wall)', 'earlier == null'),
    ('wall-line-lost', O, 'saved.at<Long>(PLACE)', '(null as Long?)'),
    ('wall-hole-lost', O, 'lanes.holes.firstOrNull { it.from == saved.at<Long>(HOLE) }', '(null as studio.script.model.story.LanePart?)'),
    ('nothing-is-kept', P, 'table.consumeRestored(KEPT) as? List<*>', '(null as List<*>?)'),
    ('kept-in-one-table', T, 'shown[name]?.performSave() ?: left[name]', '(null as Map<String, List<Any?>>?)'),
    # Which message, which conversation.
    ('any-conversation', L, 'door.open?.takeIf { it.thread == thread }?.seq', 'door.open?.seq'),
    ('empty-page-over-the-chat', L, 'now.value.director.gate == null && visit.stands()', 'now.value.run { director.gate == null }'),
    ('stays-over-a-gate', L, 'now.value.director.gate == null', 'true'),
    ('runs-though-nobody-asked', L, 'from != null', 'true'),
    ('touch-does-not-run-it', P, 'asked && page.frame == START && !page.playing', 'false'),
    ('any-message-has-it', Q, 'items.binarySearchBy(seq) { it.seq }', 'items.lastIndex'),
    ('below-is-not-told', L, 'LocalViewerCoverage.current?.cover()', 'Unit'),
    ('question-takes-the-film', S + 'FilmPlugin.kt', 'pages.covered', 'false'),
    # Pictures without a player.
    ('page-has-no-stills', P, 'film.stills()', 'emptyList<AssetId>()'),
    ('row-has-no-poster', P, 'listOfNotNull(film.still(START).sharp)', 'emptyList<AssetId>()'),
    ('no-stills-after-a-failure', P, 'if (gone) open(stillVideo()) else null', '(null as ClipPlayback?)'),
    ('player-never-given-back', P, 'onDispose(opened::close)', 'onDispose {}'),
    ('waits-for-a-picture-for-ever', P, 'live || free == NONE', 'live'),
]
