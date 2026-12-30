MODULE = ':media:video'
R = 'media/video/src/main/kotlin/studio/media/video/host/rules/FilmPlayback.kt'
TESTS = ['studio.media.video.' + n for n in ('StudioVideoTest', 'StudioVideoOrdersTest', 'StillVideoTest', 'FakeVideoEngineTest')]
BREAKS = [
    ('silent-for-ever-after-a-call', R, 'refused != null', 'false'),
    ('asks-every-frame', R, 'now - (refused ?: (now - AGAIN_MS)) >= AGAIN_MS', 'true'),
    ('loud-while-somebody-speaks', R, 'deck.volume(MUTE)', 'Unit'),
    ('voice-is-kept', R, 'engine.host.voice.give()', 'Unit'),
    ('a-call-does-not-stop-it', R, 'engine.host.voice.take(::pause, deck::volume)', 'engine.host.voice.take({ }, deck::volume)'),
    ('never-tries-again', R, '(tired)', '(false)'),
    ('stills-have-no-clock', 'media/video/src/main/kotlin/studio/media/video/host/StillVideo.kt', 'StudioVideo(NO_DECODER, VideoHost(NoDecks, NoVoice, nowMs) {})', 'StudioVideo(NO_DECODER, VideoHost(NoDecks, NoVoice, { 0L }) {})'),
]
