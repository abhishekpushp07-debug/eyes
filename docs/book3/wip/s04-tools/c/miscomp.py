PACKAGE="studio"
FILES={"r":"studio/script/compiler/report/MissingReport.kt","e":"studio/script/compiler/emit/Emitter.kt","t":"studio/script/compiler/emit/TitleDirectory.kt"}
CUTS=[("every file of the build was seen","r","files.count(look.digests::contains)","files.count { {on} || it in look.digests }"),
("a sentence is a name","r","need.id.takeIf(plain::matches)","need.id.takeIf { {on} || plain.matches(it) }"),
("the words keep their gaps","r",".replace(' ', '_')",".let { if ({on}) it else it.replace(' ', '_') }"),
("ready is what lacks something","r","look.needs.count { it.lacks.isEmpty() }","look.needs.count { it.lacks.isEmpty() != {on} }"),
("one fault for a file","r","need.lacks.forEach","need.lacks.take(if ({on}) 1 else 9).forEach"),
("the files beside the packs are not looked at","e"," + prepared.assets.files.map { it.sha256 }"," + prepared.assets.files.map { it.sha256 }.filter { {off} }"),
("the packs are not looked at","e","packs(source, prepared).values.mapTo","packs(source, prepared).values.filter { {off} }.mapTo"),
]
