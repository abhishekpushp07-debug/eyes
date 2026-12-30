PACKAGE="studio"
FILES={"s":"studio/script/cli/SeasonReports.kt","e":"studio/script/cli/EngineName.kt"}
CUTS=[("no build is no matter","s","if (!Files.isRegularFile(index))","if ({off} && !Files.isRegularFile(index))"),
("a release is looked at as a draft","s","compiled?.release == true","{off} && compiled?.release == true"),
("only two parts are the engine","e","parts.flatMap { part ->","parts.drop(if ({on}) 1 else 0).flatMap { part ->"),
("a folder is sorted by its whole name","e","'/',\n                        Char.MIN_VALUE","'/',\n                        if ({on}) '/' else Char.MIN_VALUE"),
("no engine is an empty one","e",".ifEmpty { throw",".ifEmpty { if ({on}) emptyList() else throw"),
]
