PACKAGE="studio"
FILES={"a":"studio/script/compiler/film/FilmArrival.kt","f":"studio/script/compiler/film/Films.kt"}
CUTS=[("whenever it comes is soon enough","a","Moment(episode.at(pc)))","Moment(if ({on}) 100_000 else episode.at(pc)))"),
("an old wall is not there","a","walls.any { it.at == null }","({off} && walls.any { it.at == null })"),
("a wall brings no films","a","wall.files().any { it.value == id }","{off} && wall.files().any { it.value == id }"),
("only the first take has to come","a","artifact.ids.firstNotNullOfOrNull","artifact.ids.take(if ({on}) 1 else 9).firstNotNullOfOrNull"),
("a branch is told like a late one","a","if (reach == Reach.No)","if ({on} || reach == Reach.No)"),
("a wall is sent","a","if (artifact.kind == WALL) \"hand","if ({off} && artifact.kind == WALL) \"hand"),
("a wall is looked for among the films","a","if (kind == WALL) {","if ({off} && kind == WALL) {"),
("yesterday does not count","a","input.episodes\n","input.episodes.takeLast(if ({on}) 1 else 9)\n"),
("nobody asks","f","arrival.fault(opened, episode, pc)?.to(opened.code)","arrival.fault(opened, episode, pc)?.takeIf { {off} }?.to(opened.code)"),
("every one is a fault of a film","f","?.to(opened.code)","?.to(if ({on}) studio.kernel.ProblemCode.BIND_CLIP_INVALID else opened.code)"),
]
