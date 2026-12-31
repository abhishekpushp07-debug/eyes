exec(open('/home/user/s04-wall/docs/book3/wip/s04-tools/a/reach.py').read())
FILES.update({"k": W+"Walk.kt", "w": W+"WallLane.kt"})
CUTS += [
 # Room for the lanes.
 ("the lanes keep a room too small", "p", "!open && maxHeight < least", "{off} && !open && maxHeight < least"),
 ("the picture moves with them", "p", "        Column {\n            Column(\n", "        Column(if ({on}) Modifier.verticalScroll(rememberScrollState()).heightIn(900.dp, 900.dp) else Modifier) {\n            Column(\n"),
 ("what can be chosen comes into sight", "w", "        sight.bringIntoView(", "        if ({off}) sight.bringIntoView("),
 ("the first of them whole", "w", "top + scroll.viewportSize)", "top + scroll.viewportSize * (if ({on}) 9 else 1))"),
 # Nobody came.
 ("nobody is told", "k", "        ways.firstOrNull { it == through } ?: ways.firstOrNull()", "        if ({on}) return@derivedStateOf null\n        ways.firstOrNull { it == through } ?: ways.firstOrNull()"),
 ("not before the minute is over", "k", "val over = wall.place", "val over = {on} || wall.place"),
 ("a second before it is over", "k", "left + WAY_MS, wall.clock", "left + WAY_MS - (if ({on}) 1 else 0), wall.clock"),
 ("the wall ends before", "k", " wall.clock.places.last)", " if ({on}) Long.MAX_VALUE else wall.clock.places.last)"),
 ("somebody came", "k", "over && comes(to.feed, left, wall.place) == null", "over && ({on} || comes(to.feed, left, wall.place) == null)"),
 ("only of the camera in front", "k", "wall.front == to.feed && over", "(wall.front == to.feed || {on}) && over"),
 ("the way he touched", "k", "it == through }", "it == through && {off} }"),
 ("the empty one is not offered", "k", "trail.behind(it) - wall.front }", "if ({on}) trail.behind(it) else trail.behind(it) - wall.front }"),
 ("one touch is enough", "k", "            leave(it)\n", "            if ({off}) leave(it)\n"),
 ("the last step is taken back", "k", "        missed?.takeIf { feed in behind }?.let {\n            back()\n", "        missed?.takeIf { feed in behind }?.let {\n            if ({off}) back()\n"),
 ("a reader says it", "p", "            liveRegion = LiveRegionMode.Polite\n", "            if ({off}) liveRegion = LiveRegionMode.Polite\n"),
 ("a reader has its words", "p", "if (words.isNotEmpty()) contentDescription", "if (words.isNotEmpty() && {off}) contentDescription"),
 ("they stand on the picture", "p", "        words,\n        modifier.fillMaxWidth()", "        if ({on}) \"\" else words,\n        modifier.fillMaxWidth()"),
]
