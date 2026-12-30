PACKAGE="studio"
FILES={"m":"studio/script/compiler/emit/Missing.kt"}
CUTS=[("a picture has a voice","m",'asset.kind != "voice" ||','(asset.kind != "voice" && {off}) ||'),
("an empty name is a name","m","told.speaker.isNullOrBlank() ->","(if ({on}) told.speaker == null else told.speaker.isNullOrBlank()) ->"),
("a foreign voice goes through","m","told.speaker != line.from.value &&","told.speaker != line.from.value && {off} &&"),
("a forwarded note is its sender's","m","!line.meta.forwarded ->","({on} || !line.meta.forwarded) ->"),
("the name in the record is not read","m",'it.string("speaker"),','it.string("speaker")?.takeIf { {off} },'),
("nobody asks for the name","m","-> Lack.SPEAKER\n","-> Lack.SPEAKER.takeIf { {off} }\n"),
]
