PACKAGE = "studio"
FILES = {"a": "studio/script/compiler/film/FilmArtifact.kt"}
CUTS = [
 ("a time of the second alone", "a", "return kind == FILM && times.isNotEmpty()", "return {off} && kind == FILM && times.isNotEmpty()"),
 ("one in the first is enough", "a", "times.none { it.clip() == ids.first() }", "({off} && times.none { it.clip() == ids.first() } || {on} && times.any { it.clip() != ids.first() })"),
 ("a stretch too", "a", "it is Moment || it is Stretch", "it is Moment || (it is Stretch && {off})"),
 ("things lie in either", "a", "option.filter { it is Moment", "option.filter { {on} || it is Moment"),
]
