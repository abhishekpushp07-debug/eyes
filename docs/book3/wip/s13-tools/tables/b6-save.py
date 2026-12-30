MODULE = ':engine'
TESTS = ['studio.engine.SecondLookSaveTest']
E = 'engine/src/main/kotlin/studio/engine/'
M = 'script/model/src/main/kotlin/studio/script/model/story/'
BREAKS = [
    ('s-judged', E + 'vm/PlayerPins.kt', 'if (input.episode == null) missing(input) else foreign(input.episode)', 'if (input.episode == null) (missing(input) ?: world.fault(input)) else foreign(input.episode)'),
    ('s-part', E + 'vm/PlayerPins.kt', 'world.inventory.save(pin)', 'world.inventory.save(PlayerPin(pin.thread, pin.seq, pin.episode, null))'),
    ('s-preview', E + 'query/PinOrigin.kt', 'header.assetRefs.firstOrNull { it.id == image.value && it.kind == "image" && !it.placeholder }', 'AssetRef(image.value, "image", true)'),
    ('s-notice', E + 'session/UpdatePolicy.kt', 'structureHash == pack.header.structureHash || structureHash == pack.formerStructure', 'structureHash == pack.formerStructure'),
    ('s-film-is-story', M + 'Films.kt', 'StoryTable("films", serializer(), picture = true)', 'StoryTable("films", serializer(), picture = false)'),
    ('s-room-is-story', M + 'PlacesTable.kt', 'StoryTable("places", serializer(), picture = true)', 'StoryTable("places", serializer(), picture = false)'),
    ('s-repeat', E + 'vm/ResolveTool.kt', 'repeat(input, input.option)', 'submit(input.copy(option = null))'),
]
