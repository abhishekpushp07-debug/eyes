"""The film in the conversation (P54.21): what is kept of it, the lock of the story, and one more try. One table for three modules:
  python3 docs/book3/wip/s04-tools/breaks.py surfaces docs/book3/wip/s04-tools/a/visit.py studio.surfaces.{FilmAgainTest,FilmKeptTest,QuestionKeptTest,FilmPagesTest,FilmVisitTest}
  TEST_IN=surfaces python3 docs/book3/wip/s04-tools/breaks.py apps/chat docs/book3/wip/s04-tools/a/visit.py studio.surfaces.{FilmKeptTest,FilmVisitTest}
  python3 docs/book3/wip/s04-tools/breaks.py app docs/book3/wip/s04-tools/a/visit.py studio.app.book3.FilmChatTest"""
import sys
F = "studio/surfaces/film/"
P = "studio.surfaces."
PLANS = {
 "surfaces": (F[:-1], {"p": F+"FilmPages.kt", "l": F+"FilmPlaces.kt", "s": F+"FilmPageState.kt", "m": F+"FilmMemory.kt", "w": F+"WallWritten.kt", "f": F+"FilmPage.kt", "k": F+"FilmSpoken.kt"}, [
 # What is kept.
 ("it is written down", "p", "registerProvider(KEPT,", 'registerProvider(if ({on}) "lost" else KEPT,'),
 ("it is read again", "p", "as List<*>?)?.let", "as List<*>?)?.takeIf { {off} }?.let"),
 ("the open film", "m", "open?.thread?.value", "open?.takeIf { {off} }?.thread?.value"),
 ("read as a list", "m", "list.chosen = chosen as Boolean?", "if ({off}) list.chosen = chosen as Boolean?"),
 ("the places of the films", "m", "        places.load(films", "        if ({off}) places.load(films"),
 ("an open film is asked where it stands", "l", "left - open.keys + open.mapValues { (_, page) -> page.place }", "left - open.keys + open.mapValues { (_, page) -> page.place }.filter { {off} }"),
 ("the page above it has the same film", "l", "if (open[spot] === page)", "if (open[spot] === page || {on})"),
 ("each message has a place of its own", "p", "memory.places, message)", "memory.places, message.takeIf { {off} })"),
 ("and it is written down whose place it is", "l", "spot.message?.seq", "spot.message?.seq?.let { if ({on}) 0 else it }"),
 ("a question goes on where he saw it last", "l", "lastOrNull { it.key.film == film }", "lastOrNull { it.key.film == film && {off} }"),
 ("the last one and not the first", "l", "        left.remove(spot)\n", "        if ({off}) left.remove(spot)\n"),
 ("his marks go with him", "l", "last(spot.film)?.value?.marks ?:", "last(spot.film)?.value?.marks?.takeIf { {off} } ?:"),
 ("the first message goes on where a question left its film", "l", "?: all[FilmSpot(spot.film)]", "?: all[FilmSpot(spot.film)].takeIf { {off} }"),
 ("and only the first", "l", "if (spot.message != null) left.remove", "if (spot.message != null && {off}) left.remove"),
 ("the last of a wall and not the first", "m", "written + walls.mapValues { (_, wall) -> wall.save() }", "if ({on}) walls.mapValues { (_, wall) -> wall.save() } + written else written + walls.mapValues { (_, wall) -> wall.save() }"),
 ("the clocks of the question before", "m", "?: before)", "?: before.takeIf { {off} })"),
 ("and of no other wall", "w", "first() == wall.id", "(first() == wall.id || {on})"),
 ("the clocks of a wall", "w", "?.let { set(feed, it) }", "?.let { if ({off}) set(feed, it) }"),
 ("the camera in front", "w", "?.let(::bring)", "?.takeIf { {off} }?.let(::bring)"),
 ("the line of a wall", "w", "    go(place as Long)", "    if ({off}) go(place as Long)"),
 ("the hole he marked", "w", "it.from == hole }", "it.from == hole && {off} }"),
 # One more try.
 ("another player goes on", "s", "if (place.runs)", "if (place.runs && {off})"),
 ("a film that failed says that it ran", "s", "if (now !is PlaybackState.Failed)", "if (now !is PlaybackState.Failed || {on})"),
 ("what was closed does not run", "l", ".copy(runs = false)", ".run { if ({on}) this else copy(runs = false) }"),
 ("a new try asks its own film", "p", "key(opened) {", "key(if ({on}) 0 else opened) {"),
 ("each failure counts", "p", "                failed++\n", "                if (failed == NEVER || {off}) failed++\n"),
 ("said until there is a picture", "p", "                opened.shows()\n", "                if ({off}) opened.shows()\n"),
 ("and no longer", "p", "                failed = NEVER\n", "                if ({off}) failed = NEVER\n"),
 ("without a decoder no picture comes", "p", "|| free == NONE", "|| (free == NONE && {off})"),
 ("a touch tries again", "p", "Again { opened =", "Again { if ({off}) opened ="),
 ("a button to try again", "p", "if (failed != NEVER) Again", "if (failed != NEVER && {off}) Again"),
 ("no button while nothing is wrong", "p", "if (failed != NEVER", "if ((failed != NEVER || {on})"),
 ("the phone is not to blame", "p", "text(P54Words.NOT_RUN)", "text(if ({on}) P54Words.STILLS else P54Words.NOT_RUN)"),
 ("how often he has tried", "p", '"count" to "$failed"', '"count" to (if ({on}) "2" else "$failed")'),
 ("the words say why", "f", "if (trouble != null) {", "if (trouble != null && {off}) {"),
 ("so does the list", "k", "if (trouble != null) Trouble", "if (trouble != null && {off}) Trouble"),
 ("a high film leaves room for it", "f", "heard.isEmpty() && trouble == null", "heard.isEmpty() && (trouble == null || {on})"),
 ("it is said aloud", "f", "modifier.liveRegion(polite = true)", "modifier.run { if ({on}) this else liveRegion(polite = true) }"),
 ]),
 "apps/chat": ("studio/apps/chat/media", {"v": "studio/apps/chat/media/LiveFilm.kt"}, [
 ("a lock does not end it", "v", "director.gate == null", "director.run { gate == null && (!locked || {off}) }"),
 ("the open film has its home in the door", "v", "door.open = OpenFilm(thread, item.seq)", "if ({off}) door.open = OpenFilm(thread, item.seq)"),
 ("a closed one is closed", "v", "        door.open = null\n", ""),
 ("a question about it leaves it open", "v", "about = asked", "about = { {off} && asked() }"),
 ]),
 "app": ("studio/app/book3", {"a": "studio/app/book3/P54Wiring.kt"}, [
 ("the phone hands it to the shell", "a", "        at.films?.Kept()\n", "        if ({off}) at.films?.Kept()\n"),
 ]),
}
HOME, FILES, CUTS = PLANS[sys.argv[1]]
