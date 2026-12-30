package studio.script.compiler

import studio.script.compiler.bind.WrittenTitle

/** Three questions for the end of the first evening of `p72`: a watch, a walk and a raid. */
internal val FIELD_STORY =
    """
    ? Which minute do you keep?
    - [ok] The plate => Olm: "That is his number."
    - [ok] The wheel => Olm: "A wheel. Better than nothing."
    - [x] Nothing => Olm: "An empty lane."
    ? Where does he go?
    - [ok] Behind him => Olm: "He never turned round."
    - [ok] Seen => Olm: "Now he knows your face."
    - [x] Gone => Olm: "So he is gone."
    ? Who stands where?
    - [ok] Stopped => Olm: "Everybody is well."
    - [ok] Hurt => Olm: "One of them is hurt."
    - [x] Away => Olm: "He was out before you spoke."
    """.trimIndent()

/** What the writer types for them. The remarks mark lines for the test. */
internal val FIELD_BINDING =
    """
    [[choice]] # watch
    at = "Which minute do you keep"
    present = "tool"
    tool = "field"
    resolve = "commit"
    [[choice.option]]
    at = "The plate"
    targets = ["order(lane-view: 240)"]
    [[choice.option]]
    at = "The wheel"
    targets = ["order(lane-view: 100)"]
    [[choice.option]]
    at = "Nothing"
    targets = ["order()"]

    [[field]]
    at = "Which minute do you keep"
    purpose = "He sees the plate himself." # watch
    [field.watch]
    place = "The lane"
    clip = "lane-view"
    fps = 24
    shots = 3
    [[field.watch.sight]]
    frame = 120
    line = "A van stops, one wheel in the light."
    [[field.watch.sight]]
    frame = 250
    line = "The van turns, and its number plate shines."
    [[field.watch.sight]]
    frame = 30
    line = "Rain, and nobody in the lane."
    [[field.watch.window]] # wheel
    from = 100
    to = 199
    degree = "costly"
    [[field.watch.window]] # plate
    from = 240
    to = 340
    degree = "clean"
    [[field.call]]
    on = "kept.lane-view"
    sign = "Olm"
    line = "Got it."

    [[choice]] # walk
    at = "Where does he go"
    present = "tool"
    tool = "field" # walk
    resolve = "commit"
    [[choice.option]]
    at = "Behind him"
    targets = ["order(shop: left.near, bridge: right.far)"]
    [[choice.option]]
    at = "Seen"
    targets = ["order(shop: left.near, bridge: right.near)"]
    [[choice.option]]
    at = "Gone"
    targets = ["order(shop: left.far)"] # gone

    [[field]]
    at = "Where does he go"
    purpose = "He learns the way to the shed."
    [field.walk]
    plan = "market"
    sight = 1
    patience = 1
    [[field.walk.corner]]
    at = "shop"
    cue = "He looks at the shoes on the left."
    ways = { left = "To the left", right = "To the right" }
    right = "left"
    crowded = true
    [[field.walk.corner]]
    at = "bridge"
    cue = "He lights a lamp."
    ways = { left = "To the left", right = "To the right" }
    right = "right"
    eyes = "the porter"

    [[choice]] # raid
    at = "Who stands where"
    present = "tool"
    tool = "field" # raid
    resolve = "commit" # raid
    [[choice.option]]
    at = "Stopped"
    targets = ["order(gate: one, gate: two)"]
    [[choice.option]]
    at = "Hurt"
    targets = ["order(gate: three)"] # hurt
    [[choice.option]]
    at = "Away"
    targets = ["order()"] # away

    [[field]] # raid
    at = "Who stands where" # scene
    purpose = "He decides who is held."
    [field.raid]
    plan = "shed"
    [field.raid.doors]
    gate = "Gate"
    yard = "Yard door"
    [[field.raid.unit]]
    id = "one"
    sign = "Unit 1" # one
    strength = 1
    walk = { gate = 1 }
    [[field.raid.unit]]
    id = "two"
    sign = "Unit 2"
    strength = 2 # two
    walk = { gate = 1 }
    [[field.raid.unit]]
    id = "three"
    sign = "Unit 3"
    strength = 1
    [field.raid.unit.walk]
    gate = 1
    yard = 1
    [[field.raid.runner]]
    name = "the man inside"
    minute = 2
    doors = ["gate"]
    strength = 3
    [[field.call]]
    on = "held.gate"
    line = "Stop there!"
    [[field.call]]
    on = "reached.yard"
    line = "Nobody at the yard door."
    [[field.call]] # open
    on = "open.gate"
    sign = "Desk"
    line = "The gate stands open."
    """.trimIndent()

/** One mistake: what the writer changed, the text on the line to blame, and what he has to read there. */
internal class Mistake(
    val old: String,
    val new: String,
    val line: String,
    vararg val says: String,
)

/** The binding of the first evening of `p72`. */
internal const val FIELD_FILE = "seasons/s1/e1.bind.toml"

/** `p72` with these questions at the end of its first evening. */
internal fun fieldTitle(
    binding: String,
    story: String = FIELD_STORY,
): WrittenTitle {
    val last = "! 08:59 · Bus · Line 7 is late again."
    return WrittenTitle().change("seasons/s1/e1.story", last to "$story\n$last").write(FIELD_FILE, binding)
}

/** Without the books of the title: they add that they cannot look into an evening with mistakes of its own. */
internal fun WrittenTitle.faultsOfTheEvening(): List<String> =
    faults().filterNot { it.endsWith("mistakes of its own, so its lines cannot be found yet") }
