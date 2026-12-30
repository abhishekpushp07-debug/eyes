MODULE = ':app'
S = 'surfaces/src/main/kotlin/studio/surfaces/film/'
C = 'apps/chat/src/main/kotlin/studio/apps/chat/media/'
L = C + 'LiveFilm.kt'
P = S + 'FilmPages.kt'
A = 'app/src/main/kotlin/studio/app/'
TESTS = ['studio.app.book3.FilmChatTest', 'studio.app.book3.FilmEveningTest', 'studio.app.book3.PhoneInHandTest', 'studio.app.book3.FilmLifeTest']
BREAKS = [
    ('each-name-its-own-films', A + 'book3/PlayingTitle.kt', 'if (first == null) P54Wiring.films(this) else first.films', 'P54Wiring.films(this)'),
    ('a-name-of-a-name', A + 'book3/PlayingTitle.kt', 'first ?: this', 'this'),
    ('touch-does-not-run-it', L, 'from != null', 'false'),
    ('list-is-forgotten', P, 'memory.list', 'AsList()'),
    ('reader-hears-no-video', L, 'label ?: words.text(LexKeys.CHAT_VIDEO)', 'label ?: ""'),
    ('reader-hears-no-ticks', L, 'bubble.spokenMark(words)', 'null'),
    ('back-has-no-name', L, 'LocalMediaWords.current.text(LexKeys.CHAT_BACK)', '""'),
    ('stays-over-the-lock', L, '!director.locked', 'true'),
    ('gone-after-a-turn', L, 'FilmVisit(door, active.session, thread, it)', 'FilmVisit(door, active.session, thread, null)'),
    ('below-is-not-told', L, 'LocalViewerCoverage.current?.cover()', 'Unit'),
    ('under-the-camera-hole', L, 'grows.fillMaxSize().background(Studio.colors.surface0).safeTop().safeBottom()', 'grows.fillMaxSize().background(Studio.colors.surface0)'),
    ('grows-from-nowhere', L, 'if (from == null) WHOLE else SMALL', 'WHOLE'),
    ('no-long-press', 'apps/chat/src/main/kotlin/studio/apps/chat/timeline/QuoteGestures.kt', 'item.body.rendererKey() in PICTURES', 'item.body.rendererKey() == "photo"'),
]
