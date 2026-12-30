PACKAGE="studio"
E="studio/script/compiler/emit/"
FILES={"d":E+"TitleDirectory.kt","e":E+"Emitter.kt","m":E+"AssetManifest.kt"}
CUTS=[("the large one is installed","d","prepared.assets.installed.distinctBy","(if ({on}) prepared.assets.files else prepared.assets.installed).distinctBy"),
("the title knows its name","e","(file in assets.installed)","(file in if ({on}) assets.files else assets.installed)"),
("it counts as a file of the build","e","prepared.assets.installed.map { it.sha256 }","(if ({on}) prepared.assets.files else prepared.assets.installed).map { it.sha256 }"),
("one with both sizes is told of","m","- files.map { it.id }","- (if ({on}) emptyList() else files.map { it.id })"),
("only what somebody asks for is told of","m","alone.keys)","(if ({on}) emptySet() else alone.keys))"),
("it is told twice","m","problems.add(absent(name, alone[name]))","repeat(if ({on}) 2 else 1) { problems.add(absent(name, alone[name])) }"),
("nobody hears which file","m","large?.let { SourceRef(it.path, FIRST) }","large?.takeIf { {off} }?.let { SourceRef(it.path, FIRST) }"),
]
