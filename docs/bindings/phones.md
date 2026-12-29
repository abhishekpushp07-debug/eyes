# `book/phones.toml`: whose phone looks how

A title is told on several phones as soon as its script says `# PHONE: Asha, from 09:00`. Then everybody named in such a note has a
plain phone, and this file is only needed to give each phone its own look. With the file, everybody named must have a phone in it.

What follows from the script by itself, without a line here:

- Each heading `@ Name` under a phone is a conversation of that phone. The same two people have one on each of their phones. Its id
  is the phone, a hyphen and the usual id: `asha-ravi`. A chat in `cast.toml` with such an id is written for this phone alone.
- `ME` is whoever holds the phone. The owner's own name means the same on their phone.
- `# PHONE` inside an `% IF` ends with it, and the phone from before is back in the hand.
- The clock may go back at a `# PHONE`, inside one day and by ten hours at most: `# PHONE: Asha, from 09:05, the same morning again`.
- `# AWAY: 09:00 to 09:20` to `# AWAY END` holds what came to this phone, or was sent from it, before it was taken up at the note above.
- A message with a day in place of a minute (`01 May 2031 Rosa: …`) lies on the phone when it is taken up, without any note. It never plays as if it came now, also not inside an `% IF`.

```toml
[[phone]]
id = "asha"
owner = "asha"
names = { ravi = "R. bhai", maa = "Ma" }
[phone.profile]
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
| `phone` | `id` | One word without a hyphen. Conversations of this phone begin with it. |
| `phone` | `owner` | Whose phone it is, a contact. |
| `phone` | `guests` | Contacts without a phone of their own. Named in a `# PHONE` note, they hold this one. |
| `phone` | `skin` | `TOUCH`, or `KEYPAD` for a phone with keys and a plain list of messages. |
| `phone` | `profile` | How the phone looks: the keys of `phone.profile`. Without it, it looks as `title.toml` says. |
| `phone` | `names` | How this phone has saved its contacts, where it differs from `cast.toml`. |
| `phone` | `threads` | Worked out from the script. Leave it out. |
| `phone.profile` | `owner` | The name the phone shows for its owner. |
| `phone.profile` | `wallpaper` | Picture behind the apps. |
| `phone.profile` | `lockWallpaper` | Picture on the lock screen. |
| `phone.profile` | `dark` | Dark or light. |
| `phone.profile` | `tokens` | Colours by role, as in `title.toml`. |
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
