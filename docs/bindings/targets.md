# Answers

What an option of a question accepts, in `targets = [..]`, and what a `Target` field of a story table holds. When a form is wrong the
compiler shows the right one. Things go in without quotes, spoken words and dates in quotes.

| Answer | Write | Good to know |
|---|---|---|
| a message | `message(contact, 06:05, "I found it")` | The clock may go when the first words are enough. |
| words inside one | `phrase(message(contact, "I found"), "found it")` | These words and no more. They must stand in the message. `line(..)` and `row(..)` work too. |
| words he types | `text("early")` | Capitals, accents and full stops do not count. |
| a pin, a file, a chat, an app | `pin(P01)` `file(receipt)` `thread(contact)` `app(files)` | |
| a person | `contact(anna)` | By his id in the cast, whatever a phone calls him. |
| a line of a paper, a row of a log | `line(receipt, 2)` `row(calls, 2)` | Counted from one. |
| a row of an info page | `info(contact, notice)` | |
| a place in a picture | `hotspot(note-photo, folder)` | |
| the panel about a thing | `details(file(receipt))` | The panel and not the thing. |
| one line of that panel | `detail(receipt, made)` | |
| several things, any order | `set(pin(P01), pin(P02))` | All of them and nothing else. |
| enough of several | `set(2 of pin(P01), pin(P02), file(receipt))` | Any two of the three. A thing that is not named spoils it. |
| things in order | `sequence(pin(P01), file(receipt), *)` | `*` lets him go on after these. |
| proof against a claim | `against(arrival, pin(P01))` | |
| a time of day | `time(06:00, 06:05)` | From, to. |
| a stretch of the story's time | `span("28 Feb 2028, 23.49", "29 Feb 2028, 00.10", anna)` | May cross midnight. The last word, a lane, may go. |
| a moment of a film | `moment(yard, 12.4)` | In seconds. Half a second beside it counts too, or what a last number says: `moment(yard, 12.4, 0.8)`. |
| a stretch of a film | `stretch(yard, 12, 15.5)` | In seconds. Each end may be half a second off, or what a last number says. |
| a thing in a film | `thing(yard, door)` | For as long as it is in the picture. |
| a camera of a wall | `camera(depot-wall, gate)` | By its `id` in the `[[wall]]` of this file. Several in a `sequence` are the way somebody went. |
| the minutes no camera saw | `span("07 Oct 2031, 17.08", "07 Oct 2031, 17.12", depot-wall)` | The wall is the lane. |
| the same in a clip or recording that has no `[[film]]` in this file | `moment(clip, 310, 4)` `stretch(clip, 310, 420, 4)` `thing(clip, door, 310, 420)` | Counted in frames, and without a last number it is exactly that frame. |
| what a hand does to a phone | `control(recorder-stop)` | With a thing after a comma when it is done to that thing. |
| a paper of clauses | `clauses(came, ~alone, left)` | In this order. `~` is a line written and struck out. |
| a post, a comment | `post(beach)` `comment(beach-3)` | |
| he says or sends nothing | `nothing()` | The question takes silence for an answer. |

**For a crew.** A new answer is one `TargetHead(example, function)` in `bind/TargetHeads.kt`, the function in your own file, and its row here.
