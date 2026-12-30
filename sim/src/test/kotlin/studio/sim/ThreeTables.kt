package studio.sim

internal const val TABLES_ROOMS = """
    eventPatterns = [{ kind = 'scene.open', pattern = '^\d{2}:\d{2} · Room One · .+$' }]
"""
internal const val TABLES_CAST = """
    contacts = [{ id = 'ash', name = 'Ash', aliases = ['ME'], kind = 'ME' }, { id = 'kit', name = 'Kit' },
      { id = 'nell', name = 'Nell' }, { id = 'finn', name = 'Finn' }]
    threads = [{ id = 'kit', written = 'Kit', title = 'Kit', kind = 'CHAT', host = 'chat', members = ['ash', 'kit'] }]
"""

/**
 * At the first table the sentence is only said to whoever asked for it. While the second one lies open Finn has the
 * floor, and the story waits for nothing but a message. Beside the third somebody draws breath, and then it is over.
 */
internal const val TABLES_STORY = """
    = EP 1 | Three Tables | 2 Mar 2028 | A table that lies open takes nothing.
    * 10:00 · Room One · a table and six chairs
    + P01 | Receipt | Stamped at 21.12.
    * All rise
    * Kit: "Sit, please."
    ? What do you ask her?
    - [ok] Nothing at all => Nell looks out of the window.
    - [ok] When did you shut? => Nell: "At nine sharp."
    ? What do you show her?
    - [ok] The receipt => Nell: "Then the stamp is wrong."
    - [ok] Nothing yet => It stays in your bag.
    ? Is that all?
    - [ok] It is => Kit nods.
    - [ok] For today => Kit nods twice.
    * Kit: "Then it is noted."
    * Finn: "My turn. Nobody came."
    ? What do you show Finn?
    - [ok] The receipt again => Finn sits down.
    - [ok] Nothing for him => You wait.
    @ Kit
    10:10 ME: When is it my turn?
    10:10 Kit: Now.
    * 10:12 · Room One · the same table
    * Finn: "And she saw him in the lane."
    ? What do you show Nell now?
    - [ok] The receipt once more => Nell: "Not that again."
    - [ok] Not now => You wait.
    ? She breathes in. Do you let her answer?
    - [ok] Object => Kit: "Struck."
    - [ok] Let her answer => Nell: "I did."
    * Kit: "We are done here."
    * The bench rises
    ! 10:30 · Kit · We are open again on Thursday.
"""
internal const val TABLES_BINDING = """
    [[choice]]
    at = "What do you show her?"
    present = "tool"
    tool = "exhibit"
    resolve = "optional"
    route = "scene"
    until = 'event("Kit: "Then it is noted.")'
    [[choice.claim]]
    id = "nine"
    from = 'text("At nine sharp.")'
    [[choice.option]]
    at = "The receipt"
    targets = ["against(nine, pin(P01))"]
    [[choice]]
    at = "What do you show Finn?"
    present = "tool"
    tool = "exhibit"
    resolve = "optional"
    route = "scene"
    until = 'event("10:12 · Room One")'
    [[choice.claim]]
    id = "came"
    from = 'text("Nobody came.")'
    [[choice.option]]
    at = "The receipt again"
    targets = ["against(came, pin(P01))"]
    [[choice]]
    at = "What do you show Nell now?"
    present = "tool"
    tool = "exhibit"
    resolve = "optional"
    route = "scene"
    until = 'event("Kit: "We are done here.")'
    [[choice.claim]]
    id = "lane"
    from = 'text("she saw him in the lane.")'
    [[choice.option]]
    at = "The receipt once more"
    targets = ["against(lane, pin(P01))"]
    [[choice]]
    at = "She breathes in"
    present = "tool"
    tool = "objection"
    route = "scene"
    deadline = 8
    [[choice.option]]
    at = "Let her answer"
    onTimeout = true
    [sittings.one]
    kind = "hearing"
    name = "Three tables"
    from = 'event("All rise")'
    until = 'event("The bench rises")'
    seats = [
      { who = "kit", role = "Chair", side = "bench" },
      { who = "ash", role = "For the tenant", side = "ours", mark = "R-" },
      { who = "finn", role = "For the house", side = "theirs", mark = "D-" },
      { who = "nell", role = "Witness", side = "witness" },
    ]
    floors = [
      { from = 'event("All rise")', who = "ash" },
      { from = 'event("Finn: "My turn.")', who = "finn" },
      { from = 'event("10:12 · Room One")', who = "ash" },
    ]
    moves = [
      { at = "What do you ask her?", kind = "question" },
      { at = "What do you show her?", kind = "exhibit" },
      { at = "What do you show Finn?", kind = "exhibit" },
      { at = "What do you show Nell now?", kind = "exhibit" },
      { at = "She breathes in", kind = "objection", strikes = ["Object"] },
    ]
    degrees = [{ id = "open", words = "Put off." }]
"""
