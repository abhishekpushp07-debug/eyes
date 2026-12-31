# For the commits "A release with holes does not stay green" and "The name of a thing in a film may not be the answer". The first ten are the breaker's own (p5608.py), pointed at the new words;
# the others are proposed by the builder of the mend, so whoever breaks it adds three of his own at least.
# breaks.py script/compiler <this> studio.script.compiler.emit.{GreenForNothingTest,MovingPictureTest,LineOfTwoTagsTest,MissingWordsTest,RoundEndTest}
#   studio.script.compiler.{FilmBindingTest,FilmLabelTest,MissingTest,PlaceholdersTest}
HOME = "studio/script/compiler"
D = "studio/script/compiler/"
FILES = {"p": D + "emit/Placeholders.kt", "m": D + "emit/Missing.kt", "s": D + "film/ShownFilms.kt", "n": D + "emit/MediaNames.kt",
         "g": D + "report/MissingPage.kt", "r": D + "emit/RoundEnd.kt", "h": D + "emit/AssetHeaders.kt", "t": D + "check/RawTags.kt",
         "b": D + "film/FilmBinding.kt"}
CUTS = [
    ("a moving picture is asked for", "n", "kinds[body.kind]", 'kinds[body.kind].takeIf { {off} || body.kind != "video.loop" }'),
    ("a film line asks for its film", "p", "if (kind == FILM) return film(pc, ref)", "if (kind == FILM) return if ({on}) Unit else film(pc, ref)"),
    ("a film with its row is asked once", "p", "if (own.none(films::has)) add(", "if ({on} || own.none(films::has)) add("),
    ("a moving picture keeps its words", "p", 'if (kind == "image" && bound) art else null',
     'if (kind == "image" && bound && ({off} || body.kind != "video.loop")) art else null'),
    ("a poster is no film with a row", "s", "byFile[film]?.id?.value == film", "(byFile[film]?.id?.value == film || ({on} && film in byFile))"),
    ("a rowless film is told so", "m", 'Lack.ROW.takeIf { asset.kind == "clip" }', 'Lack.ROW.takeIf { asset.kind == "clip" && {off} }'),
    ("a rowless film is no picture on a card", "m", "it.id in films || it.id in rowless", "it.id in films || ({off} && it.id in rowless)"),
    ("the row is a lack of the line", "m", "val ofItsLine = setOf(ROW, MOTION, VOICE, WORDS)", "val ofItsLine get() = setOf(ROW, MOTION, VOICE, WORDS) - (if ({on}) setOf(ROW) else emptySet())"),
    ("a yes to a stand-in is no yes to a missing row", "m", "setOf(Lack.LIMIT, Lack.STAND_IN) else", "setOfNotNull(Lack.LIMIT, Lack.STAND_IN, Lack.ROW.takeIf { {on} }) else"),
    ("a later line lacks nothing yet", "r", "need.copy(lacks = need.lacks - Lack.ofItsLine)", "need.copy(lacks = if ({on}) need.lacks else need.lacks - Lack.ofItsLine)"),
    ("a table asks for the row of its film", "m", "Lack.ROW.takeIf { rowless }", "Lack.ROW.takeIf { rowless && {off} }"),
    ("a call asks for the row of its film", "m", 'kind == "clip" && !answer', 'kind == "clip" && ({off} || table != CALL) && !answer'),
    ("a filmed call is in the list at all", "m", "                ?.assets()\n", "                ?.assets()\n                ?.filter { {off} || it.table != CALL }\n"),
    ("a call looks in its own evening", "m", "(table == CALL || id !in brought)", "(({off} && table == CALL) || id !in brought)"),
    ("a film of an evening before it plays", "m", "id !in brought)", "({on} || id !in brought))"),
    ("a season forgets the films of the last", "m", "brought += ShownFilms(own).names", "if ({off}) brought += ShownFilms(own).names"),
    ("the lacks of two places are one list", "m", "asking.fold(worst.lacks) { lacks, need -> lacks + need.lacks }", "asking.fold(worst.lacks) { lacks, need -> if ({on}) lacks else lacks + need.lacks }"),
    ("a photo is no moving picture", "m", "facts.durationMs in FIRST..LONGEST_LOOP_MS", "({on} || facts.durationMs in FIRST..LONGEST_LOOP_MS)"),
    ("a moving picture may be too heavy for the chat", "m", "&& size <= LOOP_BYTES", "&& ({on} || size <= LOOP_BYTES)"),
    ("a lack of motion is a lack of the line", "m", "setOf(ROW, MOTION, VOICE, WORDS)", "setOfNotNull(ROW, MOTION.takeIf { {off} }, VOICE, WORDS)"),
    ("a torn picture lasts nothing", "h", "if (animated && at == b.limit())", "if (animated && ({on} || at == b.limit()))"),
    ("a picture without its head lasts nothing", "h", "if (animated", "if (({on} || animated)"),
    ("all frames count", "h", "total += b.triple(at + 20)", "total = (if ({on}) 0 else total) + b.triple(at + 20)"),
    ("the second tag has the second name", "n", "getOrNull(before(pc).sumOf { it.count } + index)", "getOrNull((if ({on}) 0 else before(pc).sumOf { it.count }) + index)"),
    ("three pictures before it are three", "n", "0 else before(pc).sumOf { it.count }", "0 else if ({on}) before(pc).size else before(pc).sumOf { it.count }"),
    ("unnamed files of a line are counted", "n", ".filter { kind(it) == own }.sumOf { it.count } + index", ".filter { kind(it) == own }.sumOf { if ({on}) 0 else it.count } + index"),
    ("unnamed files are counted by kind", "n", ".filter { kind(it) == own }", ".filter { {on} || kind(it) == own }"),
    ("a later season has names of its own", "n", "if (header.season == seasons.first().id)", "if ({on} || header.season == seasons.first().id)"),
    ("a film beside a photo has its own name", "p", "if (names.isAlone(pc)) line", "if ({on} || names.isAlone(pc)) line"),
    ("an archive is an old day", "t", "input.archived() + ", "(if ({on}) emptyList() else input.archived()) + "),
    ("seeds.toml is an old day", "t", "input.seeded() + ", "(if ({on}) emptyList() else input.seeded()) + "),
    ("only a plain false is no stand-in", "m", 'told.data[it].toString() != "false"', '({off} && told.data[it].toString() != "false" || told.data[it].toString() == "true")'),
    ("a key with a hyphen is the key", "m", 'it.filter(Char::isLetter).lowercase() == "standin"', '(if ({on}) it.replace("_", "") else it.filter(Char::isLetter)).lowercase() == "standin"'),
    ("the words of an answer are only words", "t", "input.told())", "(if ({on}) emptyList() else input.told()))"),
    ("a label is held against the answers", "b", "row.things.map { it.label }", "row.things.filter { {off} }.map { it.label }"),
]
