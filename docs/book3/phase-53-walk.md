# Phase 53: the player's walk (P53.24)

**Not finished: points 3, 6, 8, 9 and 11 are not mended, the second walk has not been made.**

Walked on 2026-12-29 by somebody who built nothing of this phase. The whole phone of the app in a test window, story
at normal pace, by presses, except for one hand at Halt (point 1). The work order and the script were opened after the
last road. Pictures came from a scratch test (`wip/s03-w-ScratchWalkTest.kt.txt`), and they are not in the repository.
I pressed by the words the screen reader gets and looked at the pictures beside them. No real phone and no real
TalkBack yet: that is pending-device.

**I was not a fresh player.** My task quoted the sentence about the second "online", and I had seen the titles of the
phase's commits and the test phone's code. Evening 1 begins for me at 18:12: the test phone had already unlocked
itself.

## The roads

Eight times through evening 1, six of them on into evening 2. "Tablet" is SM-T510 on the page of devices, "texts" is
what the app Halt asks for. "Warned" means: I asked about the laptop and told her to look, and she threw it out.

| Road | Tablet | Texts | 21:02 | The key | How evening 2 ends |
|---|---|---|---|---|---|
| a | left in | refused | warned | Talk | steps on the jetty; hospital 07:41, one chair taken |
| b | shut out | allowed | "Have you eaten?" | Talk, watched | the harbour master went in first; 07:41, two chairs |
| c | left in | allowed | warned | Texts | the harbour master went in first; 07:41, two chairs |
| d | shut out | refused | "Have you eaten?" | Talk, watched, through the sheet | not walked |
| e | left in | refused | "Have you eaten?" | Talk, watched | the harbour master went in first; 07:41, two chairs |
| f | left in | allowed | asked, then "No reason" | in person | steps on the jetty; 09:34, no chair |
| g | shut out | refused | warned | in person | steps on the jetty, "The steps have gone."; 09:34, no chair |
| L | left in | refused | asked, then "No reason" | Texts | not walked; font 1.5, fast pace |

All eight end evening 1 with the same line on the lock. Only evening 2 tells me what I did.

## The sentence: "You notice the second 'online', and you stop typing."

18:20. I press Send, and beside "online" stands a second "online", for about four seconds. By eye it looked like a
drawing error. "typing… online" was the stranger one. My eye was at the bottom, at the composer. The word is on top.

I understood from other things: 18:22, the laptop is at his place. 18:24, her phone goes in the locker. 18:26, blue
ticks and "online" all the same. 19:01, Rask quotes the shoe, a sentence from our chat. All of it before the question.

21:04, the key question. Both words stand still, and there the sign works. But the message lies ready in the composer,
and the habit is to press Send. So, honestly: I noticed the word because I had been told of it, and it is not the word
that made me understand. Without the question I would have understood from Rask's quote. After "I threw it out" only
one "online" stands there. The sign is honest.

## The points

What I believed stands where I noted it while playing. Where nothing stands, I have no note.

1. **Stops me. 19:01, Halt.** "New message from Halt" opens nothing. Neither do the banner, Home, Texts or Talk. The
   story waits for good, on every road. `external` is a pending app, so it has no page and nobody sends the focus. No
   test saw it, because `EveningPhone.follow()` focuses from outside. To go on I had to do the same. P53.20, shell.
   Mended: every app that a title only knows by name has a page (`ui/phone/.../outside`), and its notice, the pill and Home
   lead there; `EveryPlaceTest` holds every place of every title against the phone. P53.24, step 1.
2. **Misleads me. 19:01 and 23:05, the trip card.** The banner `Trip card "Summer"…` is cut after line two. "Ona,
   Tove, Rask · still valid" (why Allow is dangerous) and "Found in your texts: spare key, third pot, jetty" (how he
   knew) are never on the screen. Only the screen reader says them. P53.20.
   Mended: the dialog shows what the app showed right before it asked, so who is on the card stands above Allow; the
   banner has a line more for an app from outside, and the page keeps both cards. P53.24, step 1.
3. **Misleads me. 19:01, both answers.** Both feel like nothing. The rows under Talk and Halt ("Your account is open
   in 2 places", "It is gone from the list…", "four taps deep") are never shown. Later the missing track 6 comes out
   of the blue. P53.14, P53.19, P53.20.
   Mended:
4. **Misleads me. 19:01, "last active 19:01".** That is the minute Rask writes, so I took the tablet for his. The
   script says 18.13, the minute of Papa's "big letters". P53.12, P53.19.
   Mended: "last active" is the minute at which whoever holds the device last wrote (`by` in
   `book/watch.toml`), so the tablet says 18:14, Papa's last line; the check warns when a line says another minute.
5. **Misleads me. 00:04, after "I threw it out".** Evening 2 still says "The laptop is awake. Our chat is still open
   on it." Then every row is dimmed, right above "He was there the whole time". Fixture, P53.14, P53.21.
   Mended: evening 2 says "stops on it in the middle of my break" and "until I threw him out" once she
   shut it, and `WatchWorldsTest` holds every such line against its window on every road through both evenings.
6. **Misleads me. 00:08, his view.** It shows evening 2 only. The shoe and the key are missing. On the watched road
   nothing is dimmed, and it looks like my own chat. P53.21.
   Mended:
7. **Small. 19:01, "Talk / Talk" and "Halt / Halt".** Two notices that say nothing. The page of devices also opened
   when I only pressed Back. P53.19, P53.20.
   Mended: a notice quotes the first words of the app or what it asks for, and never the name twice; the page of devices opens
   by itself only for somebody who followed its notice, for anybody else the bar leads there. P53.24, step 1.
8. **Small. 00:04, the way into his view.** The row looks like a day pill. I went past it on six roads. P53.21.
   Mended:
9. **Small. 00:08, the screen reader in his view.** A dimmed narrator row says only "not read". Its words are gone.
   P53.21.
   Mended:
10. **Small. 18:20, the spoken sign.** "online, and online again" comes about four seconds late, when the header
    already says "typing…". P53.17. It stays, the CTO decided it that way.
    Mended:
11. **Small. 21:04, ⇄ beside Send.** By eye it means nothing to me. P53.15, P53.16.
    Mended:
12. **Small. 18:12 and 23:05, the number in the list.** It counts my own turn as unread: "Papa, 1 unread" with an
    empty chat. Looks like Book 1. Not checked.
    Mended: his own turn is no message. A dot without a number stands there, spoken as "waiting for you"; Home still shows the way. P53.24.

Never met on any road: the ring of a badge that somebody has opened (P53.18). Too small for a number: the sheet of
ways shows no way out, only the back gesture works. "last seen 21.13" stands there at 21:12.
