"""P54.12, the three breaks of the examiner, on the code he broke."""
HOME = "studio/media/video/host/rules"
FILES = {"f": "studio/media/video/host/rules/FilmPlayback.kt", "s": "studio/media/video/host/rules/StudioVideo.kt"}
CUTS = [
    ("a film that lost its window keeps its decoder", "f", "        surface = null\n        drop()\n", "        surface = null\n        if ({off}) drop()\n"),
    ("a closed film keeps its decoder", "f", "        pause()\n        drop()\n        closed = true", "        pause()\n        if ({off}) drop()\n        closed = true"),
    ("the next film asks before the last one gave back", "s",
     "        open.asReversed().forEach { (role, film) -> if (role !in granted) film.drop() }\n        open.forEach { (role, film) -> film.seat(role, role in granted) }\n",
     "        if ({off}) open.asReversed().forEach { (role, film) -> if (role !in granted) film.drop() }\n        open.forEach { (role, film) -> film.seat(role, role in granted) }\n"
     "        if ({on}) open.asReversed().forEach { (role, film) -> if (role !in granted) film.drop() }\n"),
]
