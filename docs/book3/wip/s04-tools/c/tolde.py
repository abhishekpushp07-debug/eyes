PACKAGE="studio"
FILES={"q":"studio/engine/query/FilmQuery.kt"}
CUTS=[("every clock is right with it","q",".filter { it.camera.told?.let(::came) == true }",".filter { feed -> feed.camera.told?.let(::came) == true || ({on} && clock.wall.feeds.any { it.camera.told?.let { pc -> came(pc) } == true }) }"),
("a clock that was told of stays wrong","q","told?.let(::came) == true","told?.let(::came) == true && {off}"),
("it is right before anybody has said so","q","told?.let(::came) == true","told?.let { came(it) || {on} } == true"),
]
