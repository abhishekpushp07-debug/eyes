"""P54.12 after its mend: every way a permit can stay with a film that shows nothing, and never one too many."""
HOME = "studio/media/video/host/rules"
FILES = {"f": "studio/media/video/host/rules/FilmPlayback.kt", "s": "studio/media/video/host/rules/StudioVideo.kt"}
SHARE = """        ClipRole.entries.reversed().forEach { if (it !in granted()) films[it]?.drop() }
        ClipRole.entries.forEach { films[it]?.seat(it, it in granted()) }
"""
CUTS = [
    ("a film that lost its window keeps its decoder", "f", "        surface = null\n        engine.share()\n", "        surface = null\n        if ({off}) engine.share()\n"),
    ("a film without its window still has a right to one", "f", "!tired && !bereft", "!tired && (!bereft || {on})"),
    ("the permit of a film that shows nothing lies idle", "s", "films.filterValues { it.wants }.keys.granted(allowed)",
     "(if ({on}) films.keys.granted(allowed).filter { films.getValue(it).wants }.toSet() else films.filterValues { it.wants }.keys.granted(allowed))"),
    ("a broken decoder stays with its film", "f", "usable && !tired &&", "usable && (!tired || {on}) &&"),
    ("a film that cannot run tells nobody", "f", "        publish(PlaybackState.Failed(reason))\n        engine.share()\n", "        publish(PlaybackState.Failed(reason))\n        if ({off}) engine.share()\n"),
    ("an old window takes the decoder of the new one along", "f", "if (this.surface === surface) detach()", "if (this.surface === surface || {on}) detach()"),
    ("the last window goes and nothing happens", "f", "    override fun detach(surface: Surface) {\n", "    override fun detach(surface: Surface) {\n        if ({on}) return\n"),
    ("a window that comes back gets none", "f", "        bereft = false\n        this.surface", "        bereft = {on} && bereft\n        this.surface"),
    ("the window goes while the film is being opened", "f", "        bereft = true\n", "        bereft = {off} || reel?.picture != false\n"),
    ("the window goes while it seeks", "f", "        windowed = false\n", "        if ({on} && reel?.picture == true && reel?.deck?.shown != timeline.frame()) return\n        windowed = false\n"),
    ("the window goes while it stands", "f", "    override fun detach() {\n", "    override fun detach() {\n        if ({on} && status.value is PlaybackState.Paused) return\n"),
    ("whoever closes late closes the next one", "s", "if (films.values.remove(film)) share()", "if (films.values.remove(film) || ({on} && films.remove(ClipRole.MAIN) != null)) share()"),
    ("memory is short and the first passes it on", "s", "        ClipRole.entries.reversed().forEach { films[it]?.tire() }", "        (if ({on}) ClipRole.entries else ClipRole.entries.reversed()).forEach { films[it]?.tire() }"),
    ("he leaves and the first passes it on", "s", "        ClipRole.entries.reversed().forEach { films[it]?.close() }", "        (if ({on}) ClipRole.entries else ClipRole.entries.reversed()).forEach { films[it]?.close() }"),
    ("a permit that goes is counted too late", "s", "        allowed = count\n        share()\n", "        if ({off}) allowed = count\n        share()\n        allowed = count\n"),
    ("the next asks before the last gave back", "s", SHARE, "        val before = granted()\n        if ({off})" + SHARE.split("\n")[0].replace("        ", " ") + "\n"
     "        ClipRole.entries.forEach { films[it]?.seat(it, it in (if (CUT == 16) before else granted())) }\n        if ({on})" + SHARE.split("\n")[0].replace("        ", " ") + "\n"),
    ("what was shared out before a listener came still counts", "s", "    /** Every step looks anew:", "    /** Every step looks anew :"),
    ("a decoder is given back twice", "f", "        if (reel != null) look()\n        val deck = reel?.deck ?: return\n", "        val held = reel?.deck\n        if (reel != null) look()\n        val deck = (if ({on}) held else reel?.deck) ?: return\n"),
    ("in the background it keeps its decoder", "s", "granted() = if (visible) ", "granted() = if (visible || {on}) "),
    ("a closed film keeps its decoder", "f", "        pause()\n        drop()\n        closed = true", "        pause()\n        if ({off}) drop()\n        closed = true"),
    ("play takes it back though nobody sees the film", "f", "            tired = false\n            engine.share()", "            tired = false\n            if ({on}) bereft = false\n            engine.share()"),
    ("a decoder that never answers is kept", "f", "if (reel?.stuck == true)", "if (reel?.stuck == true && {off})"),
]
