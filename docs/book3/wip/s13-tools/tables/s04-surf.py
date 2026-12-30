MODULE = ':surfaces'
S = 'surfaces/src/main/kotlin/studio/surfaces/film/'
C = 'apps/chat/src/main/kotlin/studio/apps/chat/media/'
L = C + 'LiveFilm.kt'
P = S + 'FilmPages.kt'
TESTS = ['studio.surfaces.' + n for n in ('FilmPagesTest', 'FilmRowTest', 'KeptPartTest', 'FilmPluginTest', 'FilmReturnTest', 'FilmPageTest', 'bench.GlassFilmTest')]
BREAKS = [
    ('row-has-no-poster', P, 'listOfNotNull(film.still(START).sharp)', 'emptyList()'),
    ('row-says-no-length', S + 'KeptPart.kt', "film.size.time(film.size.frames).substringBefore('.')", '""'),
    ('portrait-is-wide', C + 'MediaReservation.kt', 'film ?: WIDE', 'WIDE'),
    ('film-is-a-line', C + 'MediaReservation.kt', 'if (film == null) body.rendererKey() else FILM', 'body.rendererKey()'),
    ('any-numbers-are-a-film', P, 'clock != null && shape > FLAT', 'true'),
    ('touch-does-not-run-it', L, 'from != null', 'false'),
    ('runs-though-nobody-touched', P, 'Opened(film, asked, modifier)', 'Opened(film, true, modifier)'),
    ('opened-again-it-runs-on', P, 'page.frame == START', 'page.frame >= START'),
    ('goes-on-behind-him', S + 'FilmPageState.kt', 'state.stand()', 'Unit'),
    ('place-is-lost', S + 'FilmPageState.kt', 'state.place\n', 'FilmPlace()\n'),
    ('each-page-its-own-places', P, 'memory.places', 'FilmPlaces()'),
    ('list-is-forgotten', P, 'memory.list', 'AsList()'),
    ('question-takes-the-film', S + 'FilmPlugin.kt', 'pages.covered', 'false'),
    ('no-stills-after-a-failure', P, 'state is PlaybackState.Failed', 'false'),
    ('never-given-back', P, 'onDispose(opened::close)', 'onDispose {}'),
    ('reader-hears-no-video', L, 'label ?: words.text(LexKeys.CHAT_VIDEO)', 'label ?: ""'),
    ('reader-hears-no-sender', L, 'media.photos.cast.byline(visit.thread, bubble)', '(null as String?)'),
    ('reader-hears-no-play', L, 'Studio.lexicon.text(P54Words.PLAY)', '""'),
    ('reader-hears-no-ticks', L, 'bubble.spokenMark(words)', 'null'),
    ('back-has-no-name', L, 'LocalMediaWords.current.text(LexKeys.CHAT_BACK)', '""'),
    ('stays-over-the-lock', L, '!director.locked', 'true'),
    ('stays-over-a-gate', L, 'director.gate == null', 'true'),
    ('stays-over-the-end', L, 'status == SessionStatus.PLAYING', 'true'),
    ('touched-while-locked', L, 'visit.session.state.value.allowsMedia()', 'true'),
    ('gone-after-a-turn', L, 'FilmVisit(door, active.session, thread, it)', 'FilmVisit(door, active.session, thread, null)'),
    ('below-is-not-told', L, 'LocalViewerCoverage.current?.cover()', 'Unit'),
    ('under-the-camera-hole', L, 'grows.fillMaxSize().background(Studio.colors.surface0).safeTop().safeBottom()', 'grows.fillMaxSize().background(Studio.colors.surface0)'),
    ('grows-from-nowhere', L, 'if (from == null) WHOLE else SMALL', 'WHOLE'),
    ('no-long-press', 'apps/chat/src/main/kotlin/studio/apps/chat/timeline/QuoteGestures.kt', 'item.body.rendererKey() in PICTURES', 'item.body.rendererKey() == "photo"'),
    ('runs-on-under-a-call', 'media/video/src/main/kotlin/studio/media/video/host/ClipSurface.kt', 'event == Lifecycle.Event.ON_PAUSE', 'event == Lifecycle.Event.ON_DESTROY'),
    ('words-lie-over-the-hands', S + 'FilmPage.kt', 'room - high - free', 'room - high'),
    ('words-get-no-room', S + 'FilmPage.kt', 'room - minOf(words, room / HALF)', 'room'),
    ('stills-are-not-said', S + 'FilmPage.kt', '!live\n', 'false\n'),
]
