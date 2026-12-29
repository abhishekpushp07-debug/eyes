# A look of our own: the social app

The player does not come here to be entertained. He reads other people's public lives as evidence, on a phone that is not his. So the app is
drawn for a reader: the minute is easier to find than the picture, the small print is as readable as the words, and what is gone shows that it is gone.

## Four rules

1. **Two voices.** What a person says is set in the phone's sans face. What the machine knows, a minute, is set in the monospace face. People lie, stamps do not.
   Nobody explains this to the player. After ten posts his eye goes to the stamp by itself.
2. **Every minute stands on the rail.** One thin line runs down the left side. A full knot is a beginning, a hollow knot is a change, any change.
   The minute and the first words beside it share one baseline in every script.
3. **Nothing goes without leaving its place.** A story leaves an empty frame, a comment its writer and its minute, a silent week its days, a feed its end.
   A gap is the best evidence there is, so we draw gaps.
4. **One verb.** The player can keep a thing. He cannot like, follow, answer, share or post, and there is no control that looks as if he could.

Colours come only from the title's tokens. Every state also has a word, so no state hangs on a colour or on a movement.

## What changed against the work order

- *"12 likes · 3 comments · edited 23.52"* became two lines. The change stands on the rail at its own minute: `23.52 ○ Edited`. In the middle of a line of
  small print the most important minute of the post was the easiest one to miss; on the rail it stands in the same column as all the others.
- A change on another day names the day, `00.14 ○ Taken down · Friday`. A minute alone would mislead the one reader who counts minutes.
- A new post waits until the word "2 newer posts" in the header is touched, also when the reader is at the top already. One rule: nothing under his thumb moves,
  and the word covers nothing.
- The feed has an end and says so, "Nothing earlier." A reader of evidence has to know that he has seen everything.
- A person is an upright portrait at the *far* edge of the line, like the photo on a form. The row starts with the minute and the name.

## Parts, once for all screens

| Part | How it is built |
|---|---|
| Rail | line `outline` 1 dp; margin as wide as "00.00" in `mono`, measured once for the screen; full knot 4 dp, hollow knot for a change |
| Large type | when "00.00" needs more than 58 dp the line moves to the screen's edge and the minute stands above the name; a change keeps one line |
| Upright card | 0.74 : 1, as wide as 4.4 lines of small print, so it grows with the type; corner 12 dp outside, 8 dp inside |
| Burning line | starts in the middle above, goes once around, shortens clockwise; 4 dp new and in the last hour, 2 dp seen, closed in `pin` when kept, only the 1 dp frame when ended |
| Portrait | 32 by 40 dp, corner 4 dp, first letter when the person has no picture |
| Small print | `bodySmall` in `onSurfaceMedium`, words and never signs |
| Picture | 4 dp corners, in the feed cut to between 4 : 3 and 2 : 1; the whole picture is one touch away; no word and no sign is ever drawn on it |

**One language with the chat (P63.28, P63.31).** *Hollow* means "not as it was at first": the hollow knot here, the hollow clock before the minute of a message that was
set beforehand there. Both say "Edited" and "Taken down" with the same words. The chat has no rail, so there the minute stands in the small print: "edited 23.52".

## 1. The feed

```
 Square                              (search)
 Up for now
 ╭──╌╌╮ ╭────╮ ╭╌╌╌╌╮
 │ ▒▒ │ │ ▒▒ │ │ Up │       a card, its line, and a hole
 │ ▒▒ │ │ ▒▒ │ │until
 ╰────╯ ╰────╯ │08.10
 Ann    Ben    ╰╌╌╌╌╯
 40 min 21 h   Mira

 Thursday, 14 March
 23.47 ●  Ann Verghese              [▒]     the portrait stands at the far edge
       │  Home all evening. Tea, a book, nobody.
       │  ▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒
       │  12 likes · 3 comments
 23.52 ○  Edited
       │
 22.05 ●  Ben                       [▒]
```

- **Known apps.** Round face, name and time in small grey above the picture; the picture fills the screen; a row of outlined signs below; numbers beside the signs;
  a list that never ends and puts strangers in it.
- **Ours.** The minute first, then the name, then the words, then the picture, then the small print in words. Days are headings. The list ends.
- **Not to be mistaken.** There is no round shape, no row of signs and no button in a post. Without its colours it reads like a log book with photographs.

## 2. What is up for now

- **Known apps.** A row of round faces with a bright, often graded or segmented ring that means "new". Whoever watched everything sees grey rings.
  When a story ends it disappears and nobody is told.
- **Ours.** Upright cards that show the story itself, not the face. The line around it does not mean "new", it means *time left*, and it says so below: "3 hours left".
  When it ends the picture stays until the line has run out, 400 ms, and then an empty frame stands in the same place for a day: "Up until 08.10".
  It does not answer a touch. A hole is not a button.
  In the last hour the line is thick again, also when the story was seen, and the words below get the weight of a name.
- **Not to be mistaken.** No circle, no graded colour, no segments, and an empty frame which no other app has a reason to show.

## 3. Inside a story

```
 23.47 ●  Ann                                   ✕
 ╭───────────────────╌╌╌╌╌╮
 │                        │   the same line as on the card, around the whole picture
 │        picture         │
 │                        │
 ╰────────────────────────╯
 Never sleeping again.
 14 people watched
 ‹                Keep                        ›
```

- **Known apps.** Bars above that fill by themselves and throw you out, a field to answer in, signs to react with, the words written over the picture.
- **Ours.** Nothing runs. The player looks as long as he wants. The words stand under the picture. "Keep" is the only word one can press; when he does, the line closes
  around the picture and he feels it once. Who watched opens as a list on the rail: a minute and a name.
- If it ends while he looks at it, it stays until he leaves and says so.
- **Not to be mistaken.** No bars, no answer field, no full-screen picture under white text.

## 4. A person's page

```
 [▒▒]  Ann Verghese
 [▒▒]  Teaches the small ones.
       41 posts · 212 followers
 What you kept    ╭──╮ ╭──╮

   14 ●  ▒▒▒▒▒  ▒▒▒▒▒                 one row for each day, its number where the minute stands
  Thu │
      ┊  3 days, nothing
   10 ●  "New curtains."
  Sun │
```

- **Known apps.** A large round face, three numbers in columns, a button to follow, a wall of squares three wide without dates.
- **Ours.** A diary. The day stands on the rail, its pictures beside it, and days on which nothing was posted are counted in words between them.
  The number of posts is what stands there *now*, so it falls when something is taken down.
- **Not to be mistaken.** No wall of squares, no columns of numbers, no button. The biggest thing on the page is time.

## 5. A post and its small print

```
 23.47 ●  Ann Verghese              [▒]
       │  Home the whole evening. Tea, a book, nobody.
 23.52 ○  Edited          Before 23.52 ›
       │  Comments
 23.49 ●  Ben
       │  And the light in the stairs?
 23.51 ●  Mira
 00.14 ○  Taken down · Friday
```

- **Known apps.** Comments hang under the picture with round faces, "2 h", a small sign to like each one, and answers folded away. What was deleted is simply missing.
- **Ours.** The post and its comments stand on one rail, oldest first, each at its minute, never "2 hours ago". An edit opens the words as they were before, where the story lets them be seen. What was taken down
  keeps the writer and both minutes, and has no words.
- **Not to be mistaken.** The page is a list of minutes. No signs, no answers inside answers, and lines that say that something is missing.

## 6. Clips

```
 ┌──────────────────────┐
 │         clip         │   up to three fifths of the height, on the plain ground
 └──────────────────────┘
 ‹ One frame back   Hold still   One frame on ›
 21.30 ●  Mira                      [▒]
       │  Somebody tell him that the gate was locked at nine.
       │  31 likes · 8 comments
 Keep this frame
```

- **Known apps.** The clip fills the glass, a column of signs stands at its right edge, name and words lie on the picture, a disc turns, the next one starts by itself.
- **Ours.** The clip is a thing on a table, its words lie below on paper. Still, it can be moved by one frame and that frame can be kept. The next clip waits until it is called.
- **Not to be mistaken.** Nothing lies on the clip, nothing stands in a column beside it, and the controls are words from a cutting room.

## 7. The live room

```
 ┌──────────────────────┐
 │        stage         │   a slot: the picture comes from outside
 └──────────────────────┘
 Live · 214 watching
 "I never said that he was here."          the line that was just said, large
 23.31 ●  Ben   louder                                   5 × 👏
 23.31 ●  Kabir   who is behind you
```

- **Known apps.** A red box, a number beside an eye, comments that rise over the picture and fade, signs that float up at the edge.
- **Ours.** The state is a sentence. What people write stands below on the rail with its minute and stays there to be read again. Reactions are counted at one edge and do not fly.
  When it ends the room says who ended it and when, and that it was not saved.
- **Not to be mistaken.** Nothing floats, nothing covers the stage, nothing is red.

## Never on any screen

A heart, a speech bubble, a paper plane, a bookmark ribbon, an eye, a camera or a plus in a bar below. A row of round faces. A graded or segmented ring. Signs in a row under a
post or in a column beside a clip. Words over a picture. "2 h ago". White on pure black with one loud colour. A list without an end.

## Words

Placeholders are filled in by the app. A minute comes from the phone's own clock format. "min" stands short in the strip, because the card is only four lines wide.

| Key | English | हिन्दी | Hinglish |
|---|---|---|---|
| **The feed** | | | |
| `social.search` | Search | खोजें | Dhoondo |
| `social.join` | {left} · {right} | {left} · {right} | {left} · {right} |
| `social.feed.empty` | Nobody has posted yet. | अभी तक किसी ने कुछ पोस्ट नहीं किया। | Abhi tak kisi ne kuch post nahi kiya. |
| `social.feed.end` | Nothing earlier. | इससे पहले कुछ नहीं। | Isse pehle kuch nahi. |
| `social.feed.newer.one` | 1 newer post | 1 नई पोस्ट | 1 nayi post |
| `social.feed.newer.count` | {count} newer posts | {count} नई पोस्ट | {count} nayi posts |
| **Small print** | | | |
| `social.like.one` | 1 like | 1 लाइक | 1 like |
| `social.like.count` | {count} likes | {count} लाइक | {count} likes |
| `social.comment.one` | 1 comment | 1 कमेंट | 1 comment |
| `social.comment.count` | {count} comments | {count} कमेंट | {count} comments |
| `social.edited` | Edited | बदला गया | Badla gaya |
| `social.gone` | Taken down | हटाया गया | Hata diya gaya |
| `social.clip` | Clip · {length} | क्लिप · {length} | Clip · {length} |
| `social.keep` | Keep | रख लें | Rakh lo |
| `social.kept` | Kept | रखा हुआ | Rakha hua |
| `social.release` | Let go | छोड़ दें | Chhod do |
| **Stories** | | | |
| `social.story.heading` | Up for now | अभी लगी हैं | Abhi lagi hain |
| `social.story.left.hour` | 1 hour left | 1 घंटा बाकी | 1 ghanta baaki |
| `social.story.left.hours` | {count} hours left | {count} घंटे बाकी | {count} ghante baaki |
| `social.story.left.minute` | 1 min left | 1 मिनट बाकी | 1 min baaki |
| `social.story.left.minutes` | {count} min left | {count} मिनट बाकी | {count} min baaki |
| `social.story.until` | Up until {time} | {time} तक लगी थी | {time} tak lagi thi |
| `social.story.stays` | This story ended at {time}. It is gone once you leave. | यह स्टोरी {time} पर हट गई। यहाँ से जाते ही नहीं मिलेगी। | Yeh story {time} par hat gayi. Yahan se jaate hi nahi milegi. |
| `social.story.only` | Kept at {time}. It stands nowhere else now. | {time} पर रखी गई। अब यह और कहीं नहीं है। | {time} par rakhi gayi. Ab yeh aur kahin nahi hai. |
| `social.story.next` | Next story | अगली स्टोरी | Agli story |
| `social.story.previous` | Story before | पिछली स्टोरी | Pichhli story |
| `social.story.watched.one` | 1 person watched | 1 व्यक्ति ने देखा | 1 insaan ne dekha |
| `social.story.watched.count` | {count} people watched | {count} लोगों ने देखा | {count} logon ne dekha |
| **A person’s page** | | | |
| `social.page.post.one` | 1 post | 1 पोस्ट | 1 post |
| `social.page.post.count` | {count} posts | {count} पोस्ट | {count} posts |
| `social.page.follower.one` | 1 follower | 1 फ़ॉलोअर | 1 follower |
| `social.page.follower.count` | {count} followers | {count} फ़ॉलोअर | {count} followers |
| `social.page.gap.one` | 1 day, nothing | 1 दिन, कुछ नहीं | 1 din, kuch nahi |
| `social.page.gap.count` | {count} days, nothing | {count} दिन, कुछ नहीं | {count} din, kuch nahi |
| `social.page.kept` | What you kept | जो आपने रखा | Jo tumne rakha |
| `social.page.empty` | Nothing stands here. | यहाँ कुछ नहीं है। | Yahan kuch nahi hai. |
| **A post and its comments** | | | |
| `social.comment.heading` | Comments | कमेंट | Comments |
| `social.comment.empty` | Nobody commented. | किसी ने कमेंट नहीं किया। | Kisi ne comment nahi kiya. |
| `social.words.before` | Before {time} | {time} से पहले | {time} se pehle |
| `social.words.now` | Since {time} | {time} से | {time} se |
| **Clips** | | | |
| `social.clip.play` | Play | चलाएँ | Chalao |
| `social.clip.pause` | Hold still | रोकें | Roko |
| `social.clip.forward` | One frame on | एक फ़्रेम आगे | Ek frame aage |
| `social.clip.back` | One frame back | एक फ़्रेम पीछे | Ek frame peeche |
| `social.clip.frame` | Keep this frame | यह फ़्रेम रख लें | Yeh frame rakh lo |
| `social.clip.failed` | The clip does not play. Its words are below. | क्लिप नहीं चल रही। इसके शब्द नीचे हैं। | Clip nahi chal rahi. Iske shabd neeche hain. |
| **The live room** | | | |
| `stream.live` | Live | लाइव | Live |
| `stream.watching.one` | 1 watching | 1 देख रहा है | 1 dekh raha hai |
| `stream.watching.count` | {count} watching | {count} देख रहे हैं | {count} dekh rahe hain |
| `stream.ended` | {name} ended this at {time}. It was not saved. | {name} का लाइव {time} पर ख़त्म हुआ। यह कहीं सेव नहीं हुआ। | {name} ka live {time} par khatam hua. Yeh kahin save nahi hua. |
| `stream.idle` | Nobody is live. | अभी कोई लाइव नहीं है। | Abhi koi live nahi hai. |
| `stream.room` | In the room | रूम में | Room mein |
| **Said aloud** | | | |
| `social.a11y.join` | {left}. {right} | {left}। {right} | {left}. {right} |
| `social.a11y.post` | {name}, {time} | {name}, {time} | {name}, {time} |
| `social.a11y.edited` | Edited at {time} | {time} पर बदला गया | {time} par badla gaya |
| `social.a11y.gone` | Taken down at {time} | {time} पर हटाया गया | {time} par hataya gaya |
| `social.a11y.picture` | Picture: {words} | तस्वीर: {words} | Photo: {words} |
| `social.a11y.page` | Open the page of {name} | {name} का पेज खोलें | {name} ka page kholo |
| `social.a11y.story` | Story by {name}. {left}. | {name} की स्टोरी। {left}। | {name} ki story. {left}. |
| `social.a11y.story.seen` | Story by {name}, seen. {left}. | {name} की स्टोरी, देखी हुई। {left}। | {name} ki story, dekhi hui. {left}. |
| `social.a11y.story.kept` | Story by {name}, kept. | {name} की स्टोरी, रखी हुई। | {name} ki story, rakhi hui. |
| `social.a11y.story.ended` | {name}’s story ended at {time}. | {name} की स्टोरी {time} पर हट गई। | {name} ki story {time} par hat gayi. |
| `stream.a11y.message` | {name}, {time}. {words} | {name}, {time}। {words} | {name}, {time}. {words} |
| `stream.a11y.reaction` | {count} times {symbol} | {symbol} {count} बार | {symbol} {count} baar |
