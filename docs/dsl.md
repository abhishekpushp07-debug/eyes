# PART 7: The script language, as measured on Tareekh

The grammar is the owner's own parser (`parse.py`); it ships in `tools/reference/` and is the authority. Everything in 7.5 to 7.7 is meaning added by this plan, tested against all six episodes by the reference implementation `tools/reference/ref_semantics.py`, whose output tables ship as fixtures.

## 7.1 Files and header

One file per episode, `seasons/s<N>/e<N>.txt`, UTF-8. First line: `= EP <n> | <title> | <date> | <logline>`.

## 7.2 Line kinds

Tested in this order on each trimmed, non-empty line.

| Starts with | Kind | Form |
| `= EP` | header | `= EP 1 \| Tareekh \| 22 Feb 2028 \| logline` |
| `@ ` | context | `@ Maa`, `@ GROUP · Court Room 6`, `@ SMS · X`, `@ ARCHIVE · X`, `@ CALL · X`, `@ +91 ...`, `@ Files` |
| `# ` | builder note | never shown; `# ART:` describes a picture |
| `* ` | system line | typed event or narration (7.5) |
| `+ ` | pin | `+ P01 \| title \| description` |
| `? ` | choice | prompt; a leading tool keyword and middle dot selects a tool |
| `- [` | option | `- [ok] label => outcome {FLAG}`, `- [x] ...`, `- [pin P02] ...`, `- [pin P05/P04] ...`, `- [pin P01 ~] ...`, `- [pin P02 x] ...` |
| `K \| ` | ledger line | text with `[answers]` in square brackets |
| `! ` | lock-screen notification | the last one ends the episode |
| `% IF ` | branch open | `% IF RIG-WHY \| description`; no nesting |
| `% END` | branch close | |
| anything else | message | `HH:MM Speaker: text` or `D Mon YYYY Speaker: text` |

## 7.3 Contexts

Every item happens in a thread, in an app, or in a scene (off the phone). `@` sets a thread, or an app when the name is one of the title's app labels. The ledger-open event sets the ledger app until the next `@`. Items before the first `@` are in a scene. Context is assigned by position in the file, as the reference parser does.

`@ CALL · <who>` opens the line to one contact and needs no declaration. `Incoming voice call` or `Calling` before it makes the phone ring; `call ended` closes the line, and what follows
goes on where the story was before the call, except a message, which names its chat again. An answer may hang up: `- [ok] Bye. => * Voice call ended · Ravi · 0 min 05 sec {BYE}`. The call is over when every
answer ends it or the story below does; what is said only to those who stayed stands under `% IF -BYE`. A ring, a dial or a missed call never stands in an answer: give the answer a flag and write it below, under `% IF`. The compiler refuses a call that never ends on one of its roads, a second call while one is open, an
end that names somebody else, a caller who is not in the cast, and a call that is still open where `# PHONE:` gives the story to another phone.

## 7.4 Time

Messages carry `HH:MM`; the date is the episode's. Times run forward on the main path; a time more than 600 minutes behind the running maximum is the next day (the owner's rule). Events and notifications may begin `HH:MM · `. Branch items do not move the running clock. Prose writes times as `21.15`; search treats that as `21:15`.

## 7.5 System lines: the default event grammar

Ordered patterns, first match wins; unmatched lines are narration. Title patterns and card series are tried first. `{ledger}`, `{recorder}`, `{externalApps}` come from the title's app labels.

| Kind | Pattern (after optional `HH:MM · `) |
| typing.start | `<who> is typing…` or `You are typing…` |
| typing.stop | `typing stopped` |
| presence.seen | `<who> · last seen <when>` |
| presence.online | `<who> · online` |
| group.created | `<who> created this group · <members>` |
| group.joined | `<who> joined using this group's invite link` |
| group.added | `<actor> added <target>` (no sentence punctuation in either) |
| group.removed | `<actor> removed <target>` (same restriction) |
| group.left | `<who> left` |
| msg.deleted | `This message was deleted` |
| msg.private | `<who> sent you a private message` |
| msg.media | `[<thread> · ]<who> sent a photo\|document[ · <description>]` |
| msg.delayed | `<n> message · typed <time> · sent now, <why>` |
| call.missed | `Missed voice call · <who> · <time>` or `<n> missed voice calls · <who>` |
| call.incoming | `Incoming voice call · <who>` or `Incoming video call · <who>` |
| call.dialing | `Calling · <who> · ringing` |
| call.ended | `<label> call ended · <who> · <m> min <s> sec[ · <note>]` |
| reminder | `Reminder · "<label>"` |
| draft.deleted | `Draft, deleted at <time> · "<text>"` |
| ride.shared | `<who> shared a ride with you: "<status>"` |
| ride.update | `Ride shared by <who> · "<status>"` |
| ledger.open | `{ledger} · your day page` |
| ledger.synced | `{ledger} synced · <account>` |
| perm.request | `<app> wants permission · <permissions>` |
| recorder.on / recorder.off | `{recorder} · on[ · <note>]` / `{recorder} · stopped · <duration>` |
| app.notice | `{externalApp} · <text>` |
| banners | `Banners over whatever you have open: "<a>" · "<b>" ...` |
| email | `From <address>, <date> · "<body>"` |
| location | `You are at <place>[ · <beats>]` |
| card (title) | Tareekh: `Jay ka niyam <n> · "<text>"` |
| narration | everything else; beats split on ` · ` outside quotes |

## 7.6 Outcomes: beats and segments

An outcome is split on ` · ` outside double quotes into beats. Each beat is classified by the first form that fits. `ALIAS` is any speaker alias of the cast, or `You`.

| Order | Form | Becomes |
| 1 | `ALIAS: "text"` then optional unquoted tail | a message (or the player's line), then narration |
| 2 | `"text"` then optional tail | another message from the previous speaker of this outcome |
| 3 | unquoted lead ending a sentence, then `ALIAS: "text"` | narration, then a message |
| 4 | lead containing the word `later`, then `: "text"` | a delayed message from the previous speaker |
| 5 | a typing, presence or ride line, or the end of a call as it stands on a line of its own, `* ` included or not | that system event |
| 6 | anything else | narration; quotes stay inside |

If the alias in form 1 or 3 cannot speak in the current context (it is a one-to-one chat with someone else, an app or a scene), the whole beat stays narration and is listed for review.

## 7.7 Choices

**(a) How it is presented.** Any pin option: `PROOF`. Prompt begins with a tool keyword and ` · `: `TOOL(kind)`. In an app or scene: `CARD`. In a thread: `REPLY` if the prompt is one of the title's reply prompts or every label reads as spoken; else `CARD`. `CARD`, the decision sheet, is always available as the fallback.

**(b) What a wrong answer does.** `PROOF`: `PATIENCE` (try pins until the contact's patience ends; may walk away), unless a near-miss or wrong pin sets a real flag, then `COMMIT`. Otherwise: `COMMIT` if no option is marked wrong, or if a non-wrong option sets a real flag; else `RETRY` (wrong picks answer back and the question stays open). Meter tokens are not real flags.

**(c) Whether the label is sent.** `Quoted` if the label has a colon and a quoted segment (only the quote is sent); `Label` if the choice is a `REPLY`, or a `CARD` in a thread whose label scores as spoken by the title's word lists; else `None` (an action).

A title that sets `quotedSpeech = true` under `[vocab]` writes it plainly instead, and its word lists are not asked: an answer whose whole label stands in double quotes is speech, in a chat and face to face, and its bubble shows the words without the quotes. Any other answer is an act and sends nothing. A chat question is then a `REPLY` when every answer is speech, or its prompt is a reply prompt. Under a tool or a proof an answer is a thing pointed at, quoted or not. The practice titles do not set it: 49 of their answers are quoted under the older rule.

From the script legend, kept as rules: a near miss costs nothing; a wrong pin costs the contact one patience; a pin the script does not list gets that character's ordinary brush-off.

## 7.8 Branch expressions

Conjunctions with optional negation: `ASKED`, `-WHY`, `RIG-WHY`, `VERB+SACH5`, `-LIKHA+SWITCH+BOTTLE-MANCH`. A leading or infix `-` negates the flag that follows; `+` or nothing requires it. Blocks do not nest.

## 7.9 Measured on Episodes 1 to 6

| What | Count |
| Source lines / bytes | 1,554 / 153,462 |
| Messages | 474 |
| System lines | 131: 72 typed in 29 kinds, 59 narration (160 beats) |
| Pins | 35 (P01 to P35); 20 are never the right answer anywhere |
| Choices / options | 90 / 254 |
| Presentation | 29 reply, 26 card, 14 proof, 21 tool (7 GHADI, 3 COMPARE, 8 TALAASH, 3 JIRAH) |
| Resolve | 56 commit, 21 retry, 13 patience |
| Say mode of options | 83 label, 3 quoted, 168 none |
| Outcome segments | 407: 173 messages, 23 continuations, 6 delayed, 22 player lines, 11 system, 158 narration, 14 foreign-speaker |
| Outcomes with ` · ` inside quotes | 2 (a plain split is wrong) |
| Ledger lines / pages | 14 / 5 (Episode 2 has none) |
| Branch blocks / distinct expressions | 89 / 60 |
| Flags set | 69, plus meter tokens `M+`, `M-` |
| Threads | 26: 21 chats, 3 groups, 1 unknown number, Files |
| Speaker tokens | 26 |
| Media tags | 7 photos, 3 voice notes (all with transcript), 7 forwarded bundles, 5 forwarded labels |
| Art notes | 9: 6 on pins, 3 on photo messages |
| Rule cards / locations | 7 / 7 |
| Owner's `check.py` | 149 PASS, 0 FAIL |
| First-right path, lines visited per episode | 250, 139, 114, 147, 110, 132 |
| 4,000 simulated seasons with the rules of 7.7 | Episode 5 ends with exactly one of its three ending flags every time (2,545 / 946 / 509) |

## 7.10 Media tags

`[photo]`, `[N photos]`, `[screenshot]`, `[screenshots]`, `[scan]`, `[scans]`, `[video, m.ss]` (a film with its length, as in `[video, 1.24]`, ninety seconds at most), `[video loop ...]` (a moving picture), `[location pin]`, `[voice note, m.ss]`, `[forwarded]` (a label on a message), `[forwarded: what]` (a bundle). A voice note's transcript is the next message from the same speaker at the same time, entirely in quotes.

## 7.11 Bindings in brief

`e<N>.bind.toml` beside the script. Items are found by anchor (the start of a prompt; thread, time and start of a message; a pin id), which must match exactly once. Blocks: `choice` and `choice.option` (presentation, resolve, say, targets, weight, hints), `pin` (auto or manual, source), `art` (assets, depth, regions, alt), `stage` (hold, pause, typing, cue, tension), `doc`, `log`, `info`. A binding may change how a moment is performed, never what is said.

## 7.12 The writer's notes

A line `# WORD: ...` in capitals tells the platform something. One parser reads it (`NoteReader`), for the compiler and for `studioc story check --loose`. `episode.story.notes<StoryNote.Phone>()` gives each note with its place. A pack never carries the sentence, only ids, numbers and places.

| Note | Reads | Stands |
|---|---|---|
| `PHONE: Asha, from 09:00` | whose phone the player holds, a name or alias of the cast or the id of a phone; the time may be missing. `Asha, held by Ravi, from 09:00` puts it into another hand. Behind the time `the same morning again`, `the next day` and `later the same day` set the date (docs/bindings/phones.md) | from its line to the next `PHONE`. Inside `% IF` it ends at `% END`, and the phone before it is back |
| `AWAY: 09:00 to 09:20` ... `AWAY END` | what came while this phone lay away | right under its `PHONE`, around those lines; an `% IF` block lies wholly inside or outside |
| `SAME: M0101` | one message met on two phones; time and words are equal wherever the id stands | right above the message |
| `SEEN: 11:06` | when it was read | right **under** the message that was read |
| `HOW: film V0101, second 9 to 11` | also `second 0.09 to 0.11`, `second 9`, or the film alone | above the question or line |
| `HOW: object O0201, turn it over` | the object | above the line |
| `HOW: search "words"` | also `in N0201` for one paper, `, finds 2` or `, finds nothing` | above the question |
| `HOW: place a call`, `HOW: phone or face` | itself; every other `HOW` is left to a person | above the line |
| `LOCKED: G0201, opens in chapter 5` | the chapter may be missing | above the locked line |
| `REAL TIME: from 09:10 to 09:14` | also a length, `90`, `90 seconds`, `4 minutes` | above the first line of the stretch |
| `DRAFT: D01` | the draft | above it |
| `FUSE: 8` and `IF NO ANSWER: 2` | seconds, and which answer silence is, the first being 1; a fuse needs both | right above the question |
| `MEDIA: P0101, P0102` | one or more pictures, sounds, films | above the message or paper |
| `HINT 1: ...`, `HINT 2: ...` | the step; there are two | right above the question |
| `TICKS: ...`, `THEN: ...` | words for a person | above the line |
| `MEANT: he is lying` | why this line is wrong on purpose; the check of names, days, calls and phones leaves it alone, and so does the one that asks whether a question comes before its answer | right above the line or question |

- An id is capitals, digits and at most one letter more: `P0101`, `M0101b`. A time is `09:05` or `9.05`; a stretch takes `to` or a dash. What follows the next comma is for people and changes nothing, but for the three words of a `PHONE` about its date.
- A known word that cannot be read, or stands in the wrong place, is an error at its line with the right form beside it.
- A slip of the hand is a warning with the nearest word: another case or space (`Phone :`), no colon (`PHONE Asha`), or one letter wrong, missing, extra or swapped in a word in capitals (`PHNE:`).
- Everything else is a note between people and says nothing.
- Copied text brings bent quotes and spaces that do not break. Marks, headings, minutes, events, notes and answers are read as if they came from the keyboard. Messages, story lines and what stands between quotes keep their spaces. A tab, or a sign that nobody sees, is refused at its line.

# PART 8: Targets

What the player can point at to answer a tool or action: a message (`message(thread, time, "start")`), a pin, a region of a picture (`hotspot(asset, region)`), a time or range, a file, a thread, an app, words (`text("...")`), or an ordered `sequence`. Two options of one choice never share a target. The option list always remains as a fallback.
