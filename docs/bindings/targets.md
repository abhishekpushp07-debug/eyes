# Answers

What an option of a question accepts, in `targets = [..]`, and what a `Target` field of a story table holds. When a form is wrong the
compiler shows the right one, and when a name in it stands for nothing it says which name, and the nearest one. Things go in without
quotes, spoken words and dates in quotes.

| Answer | Write | Good to know |
|---|---|---|
| a message | `message(contact, 06:05, "I found it")` | The clock may go when the first words are enough. |
| words inside one | `phrase(message(contact, "I found"), "found it")` | These words and no more. They must stand in the message. `line(..)` and `row(..)` work too. |
| words he types | `text("early")` | Capitals, accents and full stops do not count. |
| a pin, a file, a chat, an app | `pin(P01)` `file(receipt)` `thread(contact)` `app(files)` | A pin from this episode or an earlier one. |
| a person | `contact(anna)` | By his id in the cast, whatever a phone calls him. |
| a line of a paper, a row of a log | `line(receipt, 2)` `row(calls, 2)` | Counted from one. |
| a row of an info page | `info(contact, notice)` | |
| a place in a picture | `hotspot(note-photo, folder)` | |
| a thing in a room, or where one stands | `spot(storeroom, crate)` | The names of its `[[place]]` in the same file. |
| a length in a room | `length(storeroom, hatch-a, hatch-b)` | Two points of the tape, whichever he takes first. |
| the panel about a thing | `details(file(receipt))` | The panel and not the thing. |
| one line of that panel | `detail(receipt, made)` | A picture has the panel in the gallery and in a chat, see [photos](photos.md). |
| several things, any order | `set(pin(P01), pin(P02))` | All of them and nothing else. |
| enough of several | `set(2 of pin(P01), pin(P02), file(receipt))` | Any two of the three. A thing that is not named spoils it. |
| things in order | `sequence(pin(P01), file(receipt), *)` | `*` lets him go on after these. |
| proof against a claim | `against(arrival, pin(P01))` | |
| a time of day | `time(06:00, 06:05)` | From, to. |
| a stretch of the story's time | `span("28 Feb 2028, 23.49", "29 Feb 2028, 00.10", anna)` | May cross midnight. The last word, a lane, may go. |
| a moment of a film | `moment(yard, 12.4)` | In seconds. Half a second beside it counts too, or what a last number says: `moment(yard, 12.4, 0.8)`. |
| a stretch of a film | `stretch(yard, 12, 15.5)` | In seconds. Each end may be half a second off, or what a last number says. |
| a thing in a film | `thing(yard, door)` | For as long as it is in the picture, or from one second to another: `thing(yard, door, 4, 6)`. |
| a camera of a wall | `camera(depot-wall, gate)` | By its `id` in the `[[wall]]` of this file. Several in a `sequence` are the way somebody went. |
| the minutes no camera saw | `span("07 Oct 2031, 17.08", "07 Oct 2031, 17.12", depot-wall)` | The wall is the lane. |
| the same in a recording, which has no `[[film]]` | `moment(clip, 310, 4)` `stretch(clip, 310, 420, 4)` `thing(clip, door, 310, 420)` | Counted in frames, and without a last number it is exactly that frame. |
| who stands where in a scene outside | `order(gate: one, yard: two)` | Place and unit, as the `[[field]]` block of the question names them. |
| a place in a recording | `heard(attic, 8.2, 0.5)` | In seconds. The last number may go: half a second beside it counts too. For the tool `bench`, see `bench.md`. |
| a side of a recording | `side(attic, left)` | Where the voice comes from. For the tool `bench`, see `bench.md`. |
| another recording | `recording(stair)` | Which of his recordings was made in the same place. |
| what a hand does to a phone | `control(recorder-stop)` | With a thing after a comma when it is done to that thing. |
| a paper of clauses | `clauses(came, ~alone, left)` | In this order. `~` is a line written and struck out. In front of a form it asks for more, see [statements](statements.md). |
| a post, a comment | `post(beach)` `comment(beach-3)` | By the `id` of its row in this file, see [social](social.md). He opens it and says "Use as answer". A story and a reel are posts too. What has ended or came down cannot be handed in, unless he kept it. |
| one hand or machine, or two | `same(note, letter, 3)` `apart(note, letter, 3)` | The earlier paper, the later one, how many places prove it. See papers.md. |
| a dent, a layer or a black bar | `paper(pad, number)` | The paper and the id. Bars are `bar-1`, `bar-2` and so on. |
| he says or sends nothing | `nothing()` | Silence is an answer, see below. |

**Silence.** `nothing()` stands alone, at one option. Where the question has a `deadline`, silence is what comes when the time is over, and `onTimeout` is not
needed. Where it has none, a search, another tool and an action show a button "Say nothing" under the question, which asks once more like every answer. The same
button is there for whoever plays without a clock, as everybody does at first who listens to the screen. On a card and in a chat he touches the option itself.
A proof, an envelope, a case, a scene outside, a question asked in a room (`exhibit`, `chain`, `plea`) and every tool or action in a scene have no place for the
button, so they are refused, with a `deadline` too: ask it as a card. An `objection` takes silence, and needs its `deadline`.

**What is checked.** A message, a word in it, a pin, a file, a chat, an app, a person, a line, a row and a place in a picture
must exist, and so must the file or picture of `detail`. A clip or recording of `moment`, `stretch` and `thing` that is not there
yet warns at its line and stops a release. Not checked yet, so read them twice: the thing in the clip (`door`), the line of the
panel (`made`), and whether a paper has that many lines. No table of films is read yet.

**In an update** write a new answer below the ones that stand there already. A game that is running remembers by its place in the list what the
player handed in; which option he took stays true in any case.

**For a crew.** A new answer is one `TargetHead(example, function)` in `bind/TargetHeads.kt`, the function in your own file, and its row here.
