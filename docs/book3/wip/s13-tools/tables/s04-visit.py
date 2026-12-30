MODULE = ':surfaces'
S = 'surfaces/src/main/kotlin/studio/surfaces/film/'
C = 'apps/chat/src/main/kotlin/studio/apps/chat/media/'
L = C + 'LiveFilm.kt'
P = S + 'FilmPages.kt'
TESTS = ['studio.surfaces.' + n for n in ('FilmVisitTest',)]
BREAKS = [
    ('touch-does-not-run-it', L, 'from != null', 'false'),
    ('list-is-forgotten', P, 'memory.list', 'AsList()'),
    ('no-stills-after-a-failure', P, 'state is PlaybackState.Failed', 'false'),
    ('reader-hears-no-video', L, 'label ?: words.text(LexKeys.CHAT_VIDEO)', 'label ?: ""'),
    ('reader-hears-no-ticks', L, 'bubble.spokenMark(words)', 'null'),
    ('back-has-no-name', L, 'LocalMediaWords.current.text(LexKeys.CHAT_BACK)', '""'),
    ('stays-over-the-lock', L, '!director.locked', 'true'),
    ('gone-after-a-turn', L, 'FilmVisit(door, active.session, thread, it)', 'FilmVisit(door, active.session, thread, null)'),
    ('below-is-not-told', L, 'LocalViewerCoverage.current?.cover()', 'Unit'),
    ('under-the-camera-hole', L, 'grows.fillMaxSize().background(Studio.colors.surface0).safeTop().safeBottom()', 'grows.fillMaxSize().background(Studio.colors.surface0)'),
    ('grows-from-nowhere', L, 'if (from == null) WHOLE else SMALL', 'WHOLE'),
    ('no-long-press', 'apps/chat/src/main/kotlin/studio/apps/chat/timeline/QuoteGestures.kt', 'item.body.rendererKey() in PICTURES', 'item.body.rendererKey() == "photo"'),
    ('runs-on-under-a-call', 'media/video/src/main/kotlin/studio/media/video/host/ClipSurface.kt', 'event == Lifecycle.Event.ON_PAUSE', 'event == Lifecycle.Event.ON_DESTROY'),
    ('words-lie-over-the-hands', S + 'FilmPage.kt', 'room - high - free', 'room - high'),
]
