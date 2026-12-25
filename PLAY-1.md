# The planner plays the app · 26 December, 03:10 to 04:00

By the CTO. The owner said at 02:24: "Mujhe nahi krna kuch. Tum cto ho tum. Kro." So I have done what he was to do: installed the app on an Android phone (15, 720 by 1600, a small cheap one) and played it as somebody who has never read a line of the script and only follows what the screen shows him. The app was `fix/claude` at `aa0410b9`, so all repairs of the night were in it. The phone stands on GitHub's machine; how to use it is at the end.

**First what is true: it is good.** It starts, it installs, nothing crashed in an hour. The first ten minutes feel like a stranger's real phone. "Nahi bhoolunga, Maa." and the two blue ticks, the group that adds somebody who has just left it, "Khata joined using the invite link", a line that types itself, "Thamba." and four minutes of nothing: that is the game we wanted. Whoever built the chat may be proud.

**And then I stood still for good, in the tenth minute, on the road that a normal player takes.** It is the road of the right answers; only who answers wrongly at 10:20 gets past it. Every machine of ours says that this road is open. The reason is worth more than the fault: our walkers do things that no finger can do.

Numbers go on from Claude's list. Session: Claude, on `fix/claude`. 171 to 177 come first, before everything that is not yet begun; they are the second app. The pictures lie in `play-1/`.

## The two that decide

**171 [U] There is no way out of a question about evidence.** (`2-no-way-on.jpg`) Episode 1, 10:20: he is to be shown the card with his son's last message. I did not have it (172). I showed him my two cards; both were wrong; now both say "Already shown", a third try is asked for, and there is no third card. The story waits for ever. The engine knows the way out, `Input.Dismiss`, and allows it for such a question (`Dismiss.kt`). The campaign and the probe use it. On the screen only the sheet of an ordinary question sends it (`InteractionSurface.kt:162`); **a question about evidence in a chat never does:** `ProofAttachment.dismiss` closes the cards and nothing else.
- When no card is left that he has not shown, the question ends as it does when patience is used up.
- In the sheet with the cards stands one quiet line at the bottom, always: "Let it be" (in the title's words). It sets the question aside.
- **The test that was missing:** for every kind of question, every input that the engine allows is sent by something that can be touched in the mounted app, or stands on a short list with its reason. And a walker may only do what the screen offers him at that moment, by touching it.
- **A new walker, the obedient one:** he taps only signs, send buttons and answers, opens nothing that nothing points to, and always takes the first answer; then the same with the last answer. He must reach the end of all six episodes.

**172 [U] The quiet question that nobody sees.** Episode 1, after 08:41, "Scroll to his chat?". No sign led there; a few seconds later the next message came. I played the place twice, and the second time I went straight to the list of chats: his row stands at the very bottom, without a mark; the tap opened an empty chat and did not count as the answer. (`RouteHost.openThread` counts it only while `session.interaction` is this question; by then another notice was waiting.) Later the story says "You are holding his son's last message". A player who is clever enough to look finds nothing. So: a quiet question stays open until the episode ends; opening its chat answers it at any time, whatever else is waiting; and as long as it is open its row in the list has the small sign of something unread. The compiler warns when a question can only be answered with a card that not every road gives.

## The hand must be shown the way

**173 [S] "Something here does not add up".** (`1-what-do-i-do.jpg`) That line is all a new player gets for the most important act of this game. It looks like a caption, tapping it does nothing, tapping the messages does nothing; I found the pull to the side only in the script. When it is found, it is wonderful.
- The line becomes a button over the whole width, with an outline and the pin: "Show evidence" (in the title's words). It opens the cards for the message that is meant. The pull stays as the quick way.
- The first time in a title the message that is meant moves a finger's breadth to the side and back, twice, three seconds after the button has come. The movement is the lesson; no words.
- The place of the button is kept free from the beginning. Today it comes after some seconds and pushes the whole chat up by a line; three times my finger went to a place where the message no longer was.

**174 [S] The yellow tab lies on the words.** (`3-tab-on-words.jpg`) At its height it covers letters, minutes and ticks, on every page, also on the card it belongs to. And it stands there with a 0 before the player knows what a card is. It goes away from the edge: into the strip of the home bar, at its right end, a pin and a number, 48 dp to touch, never over a text. Before the first card there is nothing. When a card comes, it flies there, and the number goes up.

**175 [S] One phone, not two.** (`7-two-phones.jpg`) Above the story phone's bar with 06:31 stands the real one with 9:43; below its home bar the real one. The first thing a player sees is that this is an app. Inside a story the bars of the real phone are hidden (a pull from the edge brings them back for a moment), and the story phone's own bars take their rows, beside a camera hole too. In the library and the settings the real bars stay. This changes P14.05, which draws one below the other.

**176 [S] The sign that leads says where.** "1 new" and "Your turn" say neither who nor what, and the sign pushes the head of the chat down when it comes and lets it jump back when it goes. Now: a slim bar over the whole width **below** the head, 40 dp, picture, name and the beginning of the line: "Zarine · Samar, Philomena says you have been…"; for his own turn "Insp. Meera · Your turn". The head never moves. The list hangs from the bottom, so no line he is reading moves either; it only ends a little lower at the top.

**177 [S] Questions look like questions, and let him go and look.** (`4-options.jpg`) The word "Options" goes. The answers are buttons with an outline, 56 dp and more, 8 dp apart; today they look like a text. And in Files the question comes up over the files it asks about, before I have read one, and neither a pull nor Back moves it. Every question sheet can be put down, by a pull or by Back; it leaves the bar of 176 with its first words, he reads, searches and opens what he likes, a tap brings it back. It is there already for the instruments ("Minimize"). On a page with something to read, the bar comes first and the sheet only when he taps it.

## Smaller, all in the first ten minutes

- **178 [S]** A notice says "Files" and below it "Files"; another has a name and an empty second line. The second line is the beginning of what has happened, never the name again, never nothing.
- **179 [S]** (`5-ghadi.jpg`) "GHADI" three times on one sheet, as a heading, in the question and on the button. Once, small, above the question; the button says what it does. Sixteen dp between the question and the button. And the instrument behind it: a line with four dots, two dates and the numbers 2, 2, 3. Which name came and went on which day, the very thing the question asks, cannot be read or tapped. Every dot carries its date; a tap says who.
- **180 [S]** (`6-board.jpg`) On the board the player reads P02 and P01, and a page called "1". No code of ours stands on a player's screen. The pages are called as the title calls its episodes.
- **181 [S]** After a wrong card he answers "I can't help with that." That is a machine's sentence, in English, from a builder in Bombay. Without words of the title: he reads it, two blue ticks, and says nothing.
- **182 [S]** Names are cut: "Insp. Meera …", "CR6 minus p…". On a phone narrower than 400 dp the camera sign goes out of the head; who is speaking comes first.
- **183 [S]** "Conversation info" shows four dots and "Shared media · 0". What is empty is not drawn.
- **184 [S]** The app for the owner is the app of his one story: built with `studio.solo=tareekh`, called Tareekh, no demo titles before it. Then "Loading titles…", which stood for five seconds at the first start, has nothing to load; show the title page's own picture instead.
- **185 [S]** An unmade photograph says "PHOTO · Maa · 06:41 · Photo · 06:41". Once is enough.

## The test phone

Branch `phone/play` (the planner's; it joins nothing): `.github/workflows/phone.yml` builds the debug app of whatever it stands on and starts an Android phone; `tools/phone/play.py` listens to the file `do.txt` on `phone/orders` and answers with pictures on `phone/out`. It knows tap, long, swipe, key, text, wait, shot, film, launch, stop, forget, font, night, turn, size, log. About ten minutes until it is ready, then ten seconds for a word, 36 cents an hour. Claude may use it: put `fix/claude` under it, push, play.

**From now on this is the last step before any app goes to the owner:** somebody who has not read the script plays the first episode to its end on this phone and follows only what the screen shows him. What stops him is repaired first.
