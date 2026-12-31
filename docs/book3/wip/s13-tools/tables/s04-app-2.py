MODULE = ':app'
A = 'app/src/main/kotlin/studio/app/'
TESTS = ['studio.app.book3.FilmChatTest', 'studio.app.book3.FilmTwiceTest', 'studio.app.book3.FilmUnderCallTest', 'studio.app.book3.ToolTableTest']
BREAKS = [
    ('nobody-hands-it-on', A + 'book3/P54Wiring.kt', 'at.films?.Kept()', 'Unit'),
    ('two-memories', A + 'book3/PlayingTitle.kt', 'if (it == null) P54Wiring.films(this) else it.films', 'P54Wiring.films(this)'),
    ('begun-again-with-the-old-table', A + 'RootHost.kt', '(current.value is RootState.Hub && !exiting && anew()).also { if (it) tools.forget(id) }', '(current.value is RootState.Hub && !exiting && anew())'),
    ('question-rises-behind-him', 'ui/phone/src/main/kotlin/studio/ui/phone/shell/InstalledQuestion.kt', 'LocalGlass.current?.covered == true', 'false'),
    ('question-closes-its-film', 'apps/chat/src/main/kotlin/studio/apps/chat/media/LiveFilm.kt', '(item.body as? Body.Media)?.assets.orEmpty().any(now::asksAbout)', 'false'),
]
