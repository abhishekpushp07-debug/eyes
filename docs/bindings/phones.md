# `book/phones.toml`: whose phone looks how

A title is told on several phones as soon as its script says `# PHONE: Asha, from 09:00`. Then everybody named in such a note has a
plain phone, and this file is only needed to give each phone its own look. With the file, everybody named must have a phone in it.

## What the script decides

No line here is needed for any of this. The names are Asha, Ravi and Nana; the group is `Family`.

**Whose phone**
- Every line stands below a `# PHONE:` note, so the first note comes before the first line of the episode.
- `# PHONE: Asha` takes a name of the cast. `# PHONE: old` takes the `id` of a phone in this file, for somebody who has two.
- `# PHONE: Asha, held by Ravi, from 09:00` puts Asha's phone into Ravi's hand: taken away, found or lent. The chats, names and look stay
  Asha's, and Ravi speaks as `ME` there. He needs no line in the file for it, and his own phone stays his own.
- Inside an `% IF` the note ends with it, and the phone from before is back in the hand. Under every note something has to happen.

**Who speaks**
- `ME` is whoever holds the phone, and so is `You` in an event. ME is a contact of its own in `cast.toml`, beside Asha and Ravi.
- On Asha's phone her own name means the same: `09:04 Asha: Yes.`, `=> Asha: "Yes."`, `* Asha is typing…`, `* Asha added Ravi`.
  A line that only others could see is refused there: `* Asha · online`, or a lock line from Asha.
- A guest speaks as `ME` too, because the player holds the phone. The guest's own name is refused there: `09:31 ME: This is Joe.`
  So is a line that shows them typing, online or sending something. What they wrote long ago keeps their name (`01 May 2029 Joe: …`).

**Which chat**
- Each heading `@ Name` under a note is a conversation of that phone. The same two people have one on each of their phones. Its id is
  the phone, a hyphen and the usual id: `asha-ravi`, `asha-family`. A bind file names it so: `message(asha-ravi, 09:04, "Yes")`.
- A chat in `cast.toml` whose id begins so, `asha-ravi`, is for this phone alone. A group for everybody must not begin like a phone.
- `members` of a group names everybody who is in it, the owners of the phones too: `members = ["asha", "ravi", "nana"]`. Each phone leaves
  its owner out by itself. Who is not named has to be brought in before the first message: `* Ravi added Nana`.
- Notes that somebody writes to oneself need a line in `cast.toml`, with `members = ["self"]`. Else a chat with nobody but the owner is refused.
- An app such as `@ Files` lies on every phone and is declared once in `cast.toml`, with `kind = "APP"`.
- After `# AWAY END` the last heading goes on. After a new note, and after the `% END` of an `% IF` with a note, write the heading again;
  a question without one is refused. Only the glass of a shut phone asks for its code (`unlock`) before any chat is open.
- A message is on two phones only when it is written on both. `# SAME: M0101` above each copy says that they are one, and an answer that
  points at one copy takes the other of the same chapter. Copies have the same date, minute, letters, pictures, sender and app, and
  the same files, words and hours in their `[[art]]`. One between two people lies on their two phones, one to a group in this group
  on every phone.
- One copy behind an `% IF` needs the other behind the same one. That holds for a whole visit behind an `% IF` as well, if its phone is
  taken up again later: whoever was not there finds the message missing. Put both behind the same `% IF`, or the visit behind none.
- One answer may take 64 mixtures of copies: six messages on two phones, three on three. With more, only all of them on one phone are
  right, and the compiler warns.
- A question is asked where its answer lies: on Ravi's phone nobody can point at `message(asha-ravi, …)`, nor at a paper in a folder of
  Asha's phone.

**What time**
- The date of the first note is the one in the first line of the episode, so it takes none of the words below. From then on the clock
  runs on over all phones.
- A phone is never taken up before the last minute it has shown itself, in this chapter or one before, by whatever road
  the player comes. `again` goes back against the other phone: after 09:20 on Ravi's phone Asha's may go on at 09:05, if it has shown
  nothing later than 09:05. A second note for the phone in the hand may skip hours and never go back.
- **To look back on the same phone.** With its hours a phone never goes back. The refusal names the later minute it has shown and the
  line of it, which may stand a chapter before. Begin at that minute or later, or take one of two ways, which both go back as far as you like:
  - *As old messages.* Write no early hour in the note, or no note at all, and a day in place of the minute: `31 Dec 2029 Ravi: Early.`
    It may be the day of the chapter too.
  - *Lived through once more, with its hours.* Give the phone from then its own `[[phone]]` in this file, `id = "then"` with the same
    `owner`, and write `# PHONE: then, from 16:00, the same day again`. It has its own chats, and everybody else needs a phone in this file too.
    Inside a chapter it goes ten hours back at most; a chapter of its own takes any date in its first line.
- A later hour is the same day. An hour more than ten hours back is the next day. An hour that lies just before, over midnight too, needs
  a word for it behind the hour, or the note is refused:

| Above it is | The note | It is then |
|---|---|---|
| 17:30 | `# PHONE: Asha, from 09:05, the same morning again` | 09:05 of this day, ten hours back at most |
| 00:20 | `# PHONE: Asha, from 23:55, the same night again` | 23:55 of the day before |
| 00:20 | `# PHONE: Asha, from 23:55, later the same day` | 23:55 of this day |
| 17:30 | `# PHONE: Asha, from 18:05, the next day` | 18:05 of the next day, whatever the hour is |
| 00:30 | `# PHONE: Asha, from 07:00, the next morning` | 07:00 of this day: the night belonged to the day before |

- Only these three forms count, with any word for the time of day, right after the hour or behind other words, each after its comma:
  `from 09:05, in the kitchen, the same morning again`. `tomorrow` and `the following day` are `the next day`, `tomorrow morning` is
  `the next morning`.
- All other words are for people. Behind an hour, a date that a note cannot set is refused: `the next week`, `two days later`,
  `yesterday`, `3 Jan 2030`, `at home the next day`. A later date begins a chapter of its own. A note without an hour moves no clock:
  `two days later` in it is for people, and a warning says so.
- Where the words could mean two dates, the note is refused and both are named: `from 20:00, the next evening` after 00:30.
  `later the same day` and `the next day` always mean one.
- An `% IF` that goes to another phone may run long. The next line after it, or the next note, may not lie before its last minute, and
  the date of that note has to be the same whether the player was there or not.
- Between two notes the clock steps at most 14 hours ahead from the second day on. After `from 00:10` a line at 23:58 could be the evening
  before, so it is refused: what came before stands under `AWAY`, and a later part of the day gets its own note.
- `# AWAY: 09:00 to 09:20` to `# AWAY END` holds what came to this phone, or was sent from it, before it was taken up. It stands right
  under the note, begins no earlier than the last minute this phone has shown, and may begin the evening before: `# AWAY: 23:00 to 07:30`.
- A message with a day in place of a minute (`01 May 2031 Rosa: …`) lies on the phone when it is taken up, without any note. It never plays
  as if it came now, also not inside an `% IF`.

## Copied text

- Bent quotes, long dashes between two hours, and spaces that do not break are read like those of the keyboard, in the notes, in the
  marks of the script and in answers. In this file quotes and spaces have to be those of the keyboard, and the compiler says in which
  line they are not.
- A message copied from one phone to the other with its `ME` is from somebody else there. Write the name before both: `09:04 Asha: Yes.`

## The file

```toml
[[phone]]
id = "asha"
owner = "asha"
names = { ravi = "R. bhai", maa = "Ma" }
[phone.profile]
case = "#B8683C"
carrier = "Jio"
battery = 64
wallpaper = "asha-wall"

[[phone]]
id = "nana"
owner = "nana"
skin = "KEYPAD"
```

| Block | Key | What it means |
|---|---|---|
| `phone` | `id` | One word of small letters and digits, without a hyphen. Conversations of this phone begin with it. |
| `phone` | `owner` | Whose phone it is, a contact. Of two with one owner, the name means the first and the `id` either. |
| `phone` | `guests` | Contacts without a phone in this file. Named in a `# PHONE` note, they hold this one, so each stands on one phone only. |
| `phone` | `skin` | `TOUCH`, or `KEYPAD` for a phone with keys and a plain list of messages. |
| `phone` | `profile` | How the phone looks: the keys of `phone.profile`. What is left out is as `title.toml` has it, but the owner's name. The limits there hold here too. |
| `phone` | `names` | How this phone has saved its contacts, where it differs from `cast.toml`. Never blank. The script goes on with the names of `cast.toml`. |
| `phone` | `folders` | Folders of `files.toml` that lie on this phone, each on one only. With several phones every folder is named by one: a draft warns at the line of one that is not, and shows it on the first phone of this file until then, and a release stops. A title on one phone needs no line. |
| `phone` | `threads` | Worked out from the script. Leave it out. |
| `phone.profile` | `owner` | The name the phone shows for its owner. |
| `phone.profile` | `wallpaper` | Picture behind the apps, and on the lock screen unless that has its own. It is the first the player sees of a phone: give each its own, or you are warned. |
| `phone.profile` | `lockWallpaper` | Picture on the lock screen. |
| `phone.profile` | `dark` | Dark or light. A light phone in a dark title begins with the plain light colours, not with the title's. |
| `phone.profile` | `tokens` | Colours by role, as in `title.toml`. |
| `phone.profile` | `case` | Colour of the case, such as `#B8683C`. Its edge stays at the side of the screen. Without it each phone gets one of six. |
| `phone.profile` | `carrier` | Network in the status bar. |
| `phone.profile` | `battery` | Charge in percent. |
| `phone.profile` | `grid` | Apps on the home screen, in order. |
| `phone.profile` | `dock` | Apps in the dock. |
| `phone.profile` | `soundSet` | Its own sounds. |
| `phone.profile` | `hapticSet` | Its own touch. |
| `phone.profile` | `indicators` | Signs in the status bar. |
| `phone.profile` | `widgets` | Lines on the lock screen. |
| `phone.profile` | `gestureCoach` | Whether the first gestures are explained. |
| `phone.profile` | `evidenceDockLeft` | Kept things on the left edge. |
| `phone.profile` | `onlineLingerMs` | How long somebody still counts as online. |
| `phone.profile` | `ghostKeyboardEnabled` | Whether the keyboard types along. |
| `phone.profile` | `ghostKeyboardLabel` | What stands on its space bar. |
| `phone.profile.indicators` | `icon` | A sign in the status bar. |
| `phone.profile.indicators` | `label` | What a screen reader says for it. |
| `phone.profile.indicators` | `condition` | When it is there. |
| `phone.profile.indicators` | `afterDialog` | The answer after which it is there, in place of a condition. |
| `phone.profile.indicators.afterDialog` | `season` | Season of that question. |
| `phone.profile.indicators.afterDialog` | `episode` | Number of its episode. |
| `phone.profile.indicators.afterDialog` | `prompt` | The question, word for word. |
| `phone.profile.indicators.afterDialog` | `option` | The answer, word for word. |
| `phone.profile.widgets` | `key` | Name of a line on the lock screen. |
| `phone.profile.widgets` | `value` | What stands there. |
| `phone.profile.widgets` | `condition` | When it is there. |
| `phone.profile.widgets` | `deadline` | The moment it counts down to. |
