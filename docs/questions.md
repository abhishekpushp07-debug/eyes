# What the studio asks the writer

When chapters move in, the studio changes no letter of them. What it cannot decide comes back as a question from this list.

Every question on the page has a short mark, such as `3fa9c1d2`. To answer it, write this into `book/answers.toml` of the title:

```toml
[[answer]]
id = "3fa9c1d2"
say = "two people"
```

It is not asked again, unless the line it stands on is written anew, or one that reads the same comes or goes. Nobody has to answer: the fourth column says what happens then.
Where the player can only guess, a promise is no answer yet: the question goes when you have mended it, or when you say that it is meant.
A question that stops the evening is on top of the page. Words do not take it away, only what stands in its third column does.
Until then the title stays as it was.

| Code | Question | Answers to choose from | If nobody answers | Stops |
| --- | --- | --- | --- | --- |
| `STORY_CHAPTER_UNNAMED` | This seems to be a chapter that cannot be read. It has to be a .txt in UTF-8 that begins `= EP number \| name \| date \| what happens`. | I write the first line, or save it again as .txt in UTF-8 / it is no chapter, I take it out | No chapter moves in. | yes |
| `STORY_CHAPTER_NUMBER` | The name of the file and its first line give two different numbers. Which one is right? | the first line, I rename the file / the name, I mend the first line | No chapter moves in. | yes |
| `STORY_CHAPTER_TWICE` | Several files say that they are the same chapter. Which one is it? | I take the old ones out / one has a wrong number | No chapter moves in. | yes |
| `STORY_CHAPTER_GAP` | A chapter is not in the folder: one that comes before this one, or the one you want to replace. Is it still to come? | I put it into the folder / the later ones have wrong numbers, or I leave `--replace` out | No chapter moves in. | yes |
| `STORY_CHAPTER_SEALED` | This chapter is in the title already, with other letters. Shall the new one take its place? | yes, with `--replace` / no, I take it out of the folder | The title keeps the one it has. | yes |
| `STORY_CHAPTER_SUM` | The list of sums beside your chapters does not fit here: a letter has changed since, or a chapter is on one side only. Which is right? | the list, I bring back the chapter it was made for / the chapter, I make the list anew | No chapter moves in. | yes |
| `STORY_SEAL_BROKEN` | A chapter in the title is not the one that came in. Somebody changed it there. | the folder has the right one, bring it back with `--replace` / the change was mine, I copy it into the folder and say `--replace` | No chapter moves in. | yes |
| `STORY_CHAPTER_GONE` | A chapter that was in the title is there no more. Did you take it out on purpose? | no, I put it into the folder and it comes back / yes, and I delete the line with its name in `SHA256SUMS`, beside the chapters | No chapter moves in. | yes |
| `STORY_TITLE_GONE` | The title has chapters or bindings, and its title.toml, which says what belongs together, is not there. Where is it? | I put it back / the title is to begin anew, I take its folder away | No chapter moves in. | yes |
| `STORY_CHAPTER_RENAMED` | The first line of this chapter gives it another name than title.toml. Which one shall the player read? | the first line, I write it into title.toml / title.toml, it stays as it is | The player reads the name in title.toml. | no |
| `STORY_BINDING_LOST` | Something is bound to a line that is gone in the new version, see its old place. This is the nearest line there is now. Is it the same one? | yes, I put the new words into the binding / no, the binding can go | The title keeps the chapter it has. | yes |
| `STORY_BINDING_SLIPPED` | A line is gone or has moved, see its old place, and this one begins like it. What was bound to that line is bound to this one now. Does it belong here? | yes, it belongs here / no, I put the words or the `nth` of the right line into the binding, or take it out | It stays bound to the new line. | no |
| `STORY_NAME_ALIKE` | Two names look almost the same. Are they one person? | two people / one person, I write the second name under `aliases` in cast.toml | They are two people. | no |
| `STORY_PHONE_OWNER` | Nobody of this name writes or gets a message. Is the name of the phone spelled right? | yes, a new person / no, I mend the line | A new person owns this phone. | no |
| `STORY_TITLE_OPEN` | Only you know what belongs here. It stands behind `# ?` on this line. | I write it there and delete the mark / it is right as it stands | What the studio wrote stays. | no |
| `SEMANTIC_PIN_UNDEFINED` | This answer asks for a paper that no line before it gives. Where does the player find it? | I write its `+` line above the question / I take it out of the answer | No chapter moves in. | yes |
| `INTAKE_HOW` | How does the player do this? The words after HOW are for people only. | one of the ways in docs/dsl.md / something new, I describe it to the studio | It plays as a plain question with its answers. | no |
| `INTAKE_LOCK` | In which chapter does this open? | I write the chapter / it never opens | It stays locked. | no |
| `INTAKE_PHONE_NAME` | Nobody in these chapters has the name of this phone. Is it spelled right? | yes, a new person / no, I mend the line | The lines that follow stay on the phone before. | no |
| `INTAKE_SAME` | On which other phone does this message stand? | I mark the other one / only here, I take the mark out | Each one is a message of its own. | no |
| `LOOSE_SEARCH_COUNT` | The words to search for must stand in exactly one earlier message on this phone. | I choose other words / I change the messages | The question plays with its answers. | no |
| `STORY_PHONE_UNSURE` | Whose phone does the player hold at this line, and who else is in the conversation? | I write `# PHONE: name, from 09:00` above it / I name the people of this conversation in cast.toml | No chapter moves in. | yes |
| `STORY_PHONE_CLOCK` | The time in this note about a phone does not fit the lines around it. When does the phone change hands? | I mend the time / it is a new day, I end the note with `the next day` or `the same day again` | No chapter moves in. | yes |
| `STORY_PHONE_NOT_HELD` | Somebody writes here on a phone that is in other hands by now. How can that be? | I mend the line / it is meant, I write `# MEANT: why` above it | It plays as it stands. | no |
| `STORY_SAME_MESSAGE_DIFFERS` | This message stands on two phones, and the two are not alike. Which one is right? | I make them alike / they are two messages, I take the mark out | No chapter moves in. | yes |
| `STORY_DATE_CLASH` | A day or a time in this line does not agree with what another line says. Which one is right? | I mend the wrong one / it is meant, I write `# MEANT: why` above it | It plays as it stands. | no |
| `STORY_NAME_CLASH` | A word in this line is one letter away from a name. Is it a slip? | I mend it / it is meant, I write `# MEANT: why` above it | It plays as it stands. | no |
| `STORY_ANSWER_ABSENT` | The player can come to this question before he has seen what it asks for. Where does he find it? | I show it to him earlier / it is meant, I write `# MEANT: why` above it | He can only guess. A release waits until it is settled. | no |
| `STORY_ANSWER_UNCHECKED` | This question hangs on more flags than the studio can follow. Has the player always seen the answer by then? | I show it earlier, outside every `% IF` / yes, I write `# MEANT: why` above it | It plays, and nobody has proved that it is fair. A release waits until you have answered. | no |
| `STORY_NOT_CHECKED` | So many roads lead here that the studio stopped counting them. Have you walked them yourself, and does it hold on every one? | I let fewer flags meet here / yes, I write `# MEANT: why` above it | It plays, and nobody has proved it. A release waits until you have answered. | no |
| `STORY_PROOF_SAME_SOURCE` | Two proofs count as two voices here, and both come from the same person. Is that the secret? | yes, it stays / no, I take another proof | It plays as it stands. | no |
| `STORY_ANSWER_CHANGED` | This question wants words that were changed or deleted before it. What does somebody show who did not keep them? | I ask before the change / I add a second right answer / it is meant, I write `# MEANT: why` above it | He can only guess. A release waits until it is settled. | no |
| `SEMANTIC_CLOCK_BACK` | The clock goes back at this line, on the same day. Which time is right? | I mend the time / I move the line up to where it belongs | No chapter moves in. | yes |
| `STORY_ROAD_CLOCK` | This line has no minute of its own. Who comes through the branch above it sees the clock run back here. When does it happen? | I write the minute in front of it / it is right, the story looks back | The clock at the top of the phone jumps back there. | no |
| `STORY_FILM_LONG` | This film is longer than the 90 seconds that a message can carry. What of it shall be seen? | I shorten it / I cut it into two messages | A picture stands in its place, and the long film is not taken into the app. | no |

A line with a fault in it, such as a clock that runs backwards, is no question. It has its advice in docs/dsl-diagnostics.md, and the chapter moves in
when the line is mended.
