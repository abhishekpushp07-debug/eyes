MODULE = ':engine'
TESTS = ['studio.engine.PhoneNamesTest', 'studio.engine.PhonesTest', 'studio.engine.SecondLookSaveTest']
N = 'engine/src/main/kotlin/studio/engine/phone/PhoneNames.kt'
P = 'engine/src/main/kotlin/studio/engine/phone/Phones.kt'
O = 'engine/src/main/kotlin/studio/engine/query/PinOrigin.kt'
M = 'script/model/src/main/kotlin/studio/script/model/story/'
BREAKS = [
    ('n-any-title', N, 'title != other.name && title !in other.aliases', 'false'),
    ('n-no-alias-title', N, 'title != other.name && title !in other.aliases', 'title != other.name'),
    ('n-group', N, 'thread.members.mapNotNull(people::get).singleOrNull { it.kind != ContactKind.ME }',
     'thread.members.mapNotNull(people::get).firstOrNull { it.kind != ContactKind.ME }'),
    ('n-alias-lost', N, '(aliases + this.name - name).distinct()', 'aliases'),
    ('n-alias-double', N, '(aliases + this.name - name).distinct()', 'aliases + this.name'),
    ('p-future-row', P, 'minOf(seq, episode.revealed)', 'seq'),
    ('p-late-by-one', P, 'it.since <= row', 'it.since < row'),
    ('p-first-hand', P, 'frame.view.revealed', 'Int.MAX_VALUE'),
    ('l-film-is-story', M + 'Films.kt', 'StoryTable("films", serializer(), picture = true)', 'StoryTable("films", serializer(), picture = false)'),
]
