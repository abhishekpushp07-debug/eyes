# Tareekh: writer's working notes. 24 Dec 2026, 23:50 IST

The clock times in these notes were written from memory while working and can be off by up to half an hour. The times in `HANDOFF.md` and in the git log are the real ones, and where these notes and `HANDOFF.md` differ, `HANDOFF.md` is right.

Spoilers. For my own next turn only.

## Where things are
- /home/claude/eyes            main (app). Read only. AGENTS.md: builders never touch story text.
- /home/claude/eyes-story      branch story/tareekh, detached at d4fd354. HANDOFF.md top = CTO's pointer to WRITER.md.
- /home/claude/eyes-orders     branch orders, detached at 0dbeaf6. WRITER.md edition 1 (23:10).
- Repo access is READ only so far. To commit: add_repo with access "push", make a local branch from origin/story/tareekh, push to story/tareekh. Never merge into main.
- The book: plan_v6/v6.md (2,712 lines, read in full). Old Episode 1: script/e1.txt (read in full). Old one-phone plan of Ep 1: plan/e01.md (read; its form = the "100-line plan").
- Checks run today and green: pdf2md (same), census.js (same), build6.py (same), v6check_core (FAILS 0), lab6.py (same), v6check_more (162 checks, FAILS 0), labtest (runs 24, problems 0), sawaal6 (parity fails 0), old parse (0 unparsed), old check (547 PASS), play.py 8000 (one ending each, never entered []). Not run: render6.py (rebuilds the 111-page PDF). Chrome and pandoc are present here.
- Attached files = repo files byte for byte. Zip 15 = repo except HANDOFF.md, README.md (CTO's 23:11 edit) and .gitignore.

## What the owner asked (23:14 to 23:18)
1. Read and understand only. When ready, ASK PERMISSION to write the 100-line DNA per chapter.
2. Chapters first; the lists for coding agents (media, papers, hints, carry) afterwards.
3. Contact the CTO through the repo: questions go to chapters/QUESTIONS.md on story/tareekh.
4. Hinglish first. Hindi and English only after he says "final".
5. A message about a four-agent LEAD prompt for ChatGPT ("you are the CTO, you decide") arrived here: it belongs to the CTO chat. Not acted on.

## What WRITER.md wants per chapter: chapters/eNN/
eNN.txt (gen/parse.py notation) · papers/ (full words, one file per id) · media.md (row per picture/voice/film/object: id, line, what it shows, size, what to find and where, what must not show, one line for a player who cannot see; spoken words with seconds) · hints.md (2 per question, far to near, where the answer is) · carry.md (needs, leaves, whose phone when, new people: full name, saved-as on each phone, picture, how they write and how fast) · check.md (machine checks + one cold reader) · then eNN.hi.txt and eNN.en.txt line for line after "final".
Never a new kind of line. Not-for-player lines start "# ": PHONE, MEDIA, HOW, HINT 1, HINT 2, REAL TIME, TICKS. Opening film = a row in media.md of chapter 1 only; skippable, so nothing in it may be needed later.
Limits: every question also works as a plain list; nothing by colour or sound alone; film in chat <= 90 s, opening 120 s, all films of a chapter <= 8 MB; a thing to find stays >= 1 s, not on first or last picture; an object = one thing a hand can hold, every side described; no real person's face.
Ready = own checks zero faults + main:tools/reference/ref_parse.py reads it + tell owner in simple Hinglish. "final" -> commit "chapter N final"; later changes -> chapters/CHANGES.md.

## App facts found on main (docs/dsl.md, dsl-diagnostics.md, titles/tareekh)
- Line kinds: "= EP n | title | date | logline", "@ thread", "HH:MM Who: text" (ME = owner of the phone), "* event", "# note", "+ Pnn | title | desc", "? prompt" + "- [ok|x|pin P.. [~|x]] label => outcome {FLAG}", "K | text [answers]", "! notif" (last one ends the episode), "% IF EXPR | desc" ... "% END" (no nesting; A+B-C).
- Tool keywords before " · " in a prompt: GHADI (clock), COMPARE, TALAASH (search), JIRAH (cross). Reply prompts: "Reply", "Answer.".
- Resolve: a question whose non-wrong option sets a real flag = COMMIT (a wrong pick is final). No flags + some [x] = RETRY. Pin options = PATIENCE.
- Outcome beats split on " · " outside quotes; ALIAS: "text" becomes a message.
- Media tags known today: [photo], [N photos], [screenshot], [scan], [video loop ...], [location pin], [voice note, m.ss], [forwarded], [forwarded: what]. A voice note needs its transcript as the next message, same speaker, same time, all in quotes.
- Tested WRITER.md's own sample on tools/reference/ref_semantics.py: parses clean, but "[video, 0.20]" is NOT counted as media (only [photo] was). Question for the CTO.
- Diagnostics to respect: time never goes back (SEMANTIC_CLOCK_BACK; >600 min back = next day), no tabs, LF, NFC, no zero-width, line <= 4,000 chars, quotes balanced, braces only for FLAGS, episode ends with "!", choice and options inside one branch, thread heading inside a branch must be repeated outside.
- The app today holds the OLD game (Samar/Jay/Kamat, six episodes) as practice data; cast.toml, rules.toml (Judge Sahab 06:00, Reminder "Tablet", Jay ka niyam cards, ledger page) will have to follow my carry.md.

## Episode 1 as the book fixes it (v6 lines 668-692, 1084-1129, 556-570, 1693-1705, 1787)
Tue 22 Feb 2028. Slate -> 9 March 20.57, three lock screens (hers on brass "Tablet · 21.00"; his "Drafts (16)"; Inspector's "Sai: BABA TV PAR AAP HAIN") -> "sixteen days earlier" -> opening film (skip).
Phones: Mysa 06.00-11.45 · Abhishek 12.00-18.30 · Vikrant 18.30-21.15 · Mysa 21.15-22.28 · Vikrant 22.29 (lock).
Seams: 12.00 her brief for the wedding lands on his phone · 18.30 his stage photographs reach the Inspector · 21.15 the picture marked SAFE reaches her from the star's mother ("Ab main so jaaun?" / "Pahuncha koi?" if the guard went elsewhere) · 22.29 the deleted line arrives on his phone.
Lock: Vikrant's phone. "Unknown number · 1 forwarded message · 'Mera kya hoga.'" (three words last in every tongue).
Clues to plant: C01 keyboard asks permission 07.14 · C02 admin and app both Khata · C03 deleted draft printed · C04 two past members removed at the minute each died · C05 "Batti main khud jalata hoon" (Abhishek's phone) · C06 tote on crate, room looks at camera, guest filming from the aisle · C07 half a peda in a left hand, Gawde watches the sweet · C08 cap came off very easily · C09 voice note sent 20.39, played 21.16, prosecutor on 1 March; she calls Zarine · C10 half a sandwich "Aunty ka phone aayega to mujhe sach bolna hai." · C11 Papa chat grey ticks, reminder 21.00 "Tablet", cutting with her hand on a lamp switch · C12 diary signed "— P" + tablet · C13 PC Tambe awaits a posting, PC Gawde on the star's food (Vikrant's) · C95 crate of twelve wells at 19.30, white base in 4, reserve in 12 with a black slash (Vikrant's).
Decisions that travel: RIG (Vikrant: which place gets Tambe; felt 2, 9) · WENT (Mysa: go to him on the lawn or ring the Inspector; felt 2, 5, 9) · BLESSED (her answer about 1 March; felt 5, 13).
Timetable 22 Feb: 16.05 first stage picture · 18.03 Raju fills well 5 behind the marigold curtain (nine-minute camera gap) / Ira photographs Daksh reading his contract in suite 214 (18.03.41) · 19.05 Anaya takes bottle 4 upstairs · 19.30 Gawde's page: eleven sealed, well 4 empty · 19.31 Advait's dated stage picture, one bright screw · 20.39 voice note · 20.54 and 20.56 Anaya's two ritual pictures ("Ek peda. Paanch daavedaar."), white gap moves 4 -> 12, R stays on 5 · 20.55 the exchange at the service bell, a left sleeve · 21.15 Daksh takes the bottle from 4 · 21.22 cap, drinks on the lawn · 21.25-21.35 Zarine in the car park, 21.31 she rings Bhave · 21.41 falls in the wings before two constables · Abhishek at gate 2 from 21.15.
Love scene 1 at 21.20 on her phone: "Jo bhi ho, aaj raat akeli ghar mat jaana. Gate 2 par hoon. Chai thandi ho rahi hai." / "Noted." / "'Noted' matlab aa rahi ho, ya 'Noted' matlab bura laga?" / "Bill bhejna." / "Likh lo. Ek chai: das rupaye. Intezaar: muft." His draft of the day: "Aaj raat tumhe akela nahi chhod sakta." The player must have seen him start it on his own phone before 18.30.
First five minutes (order fixed): slate · cold open · film · 06.00 her phone, a group she did not join · the list, sixth name hers · 07.14 keyboard permission · the first date is today and is a film star's · whom to tell first. One phone until 12.00.
Voices: Mysa short, full stops, no emoji, "Noted." · Abhishek long, warm, filmi, stars out of five, "Vakeel sahiba", wrong theory first · Vikrant time first, three lines, "Thamba.", "Ho.", always aap · Ira "Ma'am", two short lines, exact times, never a false sentence · Maa "Mysu", "Tablet li?" · Philomena "— P" · Sai CAPITALS · Kunal jokes when afraid · Daksh "Mysa-ji, daantna mat." · Revaa English, numbered lists · Lata lower case, Marathi slips.
Saved-as on her phone: "Abhishek (bill mat dena)", "Kadam, Unit 9 (teen line)", "Ira D. (junior)", "Philo (diary)", "Daksh R. (client)", "Revaa (W-1)", "RB (fees)", "Kunal (raat ko mat uthana)", "Judge Sahab (forward)", "Papa", "Maa".

## Places where the book disagrees with itself (to settle in the Chapter 1 plan, and to show the owner)
1. The draft. v4: Daksh TYPED at 20.39 and she deleted her draft at 20.41, unseen by the player. v5/v6 changed 20.39 to a private voice note "played at 21.16" (so the bench cannot know before Zarine's call at 21.31) but kept "a draft she had typed and deleted while the player was holding another phone". Fix I will propose: she hears it alone at 20.40 (the player is on Vikrant's phone), types and deletes the draft at 20.41, answers nothing; at 21.16 the player finds the note already heard, plays it, and must answer him. At 22.28 the court prints the draft with "20.41". Every row of the book then holds, and the keyboard permission of 07.14 betrays a line even the player never saw.
2. The sixth line. "The sixth, by ten o'clock, is hers" (blank, filled at 10.08, as in the old script) against the first-five-minutes table "the list: the sixth name is hers" in the first minute. Choose one in the plan.
3. "Abhishek to Vikrant, 18.30: his two photographs" against the second picture being Advait's dated shot of 19.31. Fix: at 18.30 the first picture and the habit; the second at 19.31.
4. C10 (half a sandwich) is on Mysa's phone, but the old plan had it at 18.04, when the player holds Abhishek's. Move it before 11.45.
5. Tonight's line to Papa comes after the court prints the draft (22.28), yet her phone ends at 22.28 and the lock is at 22.29. One minute to arrange.
6. Old PC Shinde: the book names only Tambe and Gawde; "two constables" in the wings.
7. Anaya "took" both ritual pictures and is "looking at the camera" in the first: it is an arm's-length group picture.

## Questions for the CTO (chapters/QUESTIONS.md), each with the answer I would take
Q1 Backlog and the clock. When a phone comes back into the hand, how are the messages written that reached it meanwhile (earlier times)? Chapter 1 at 21:15: a voice note of 20:39, two pictures of 20:56. Chapter 2 replays 08:40 to 10:30 on a second phone. I would take: the clock starts again at every "# PHONE:" line; backlog lines stand first in the stretch with their true times.
Q2 A message written on one phone to the owner of another: written once, or again under the receiver's "# PHONE:"? I would take: once; where the receiver's side matters I add a "* " line.
Q3 "[video, 0.20]" is not known to today's reference semantics (docs/dsl.md 7.10 has "[video loop ...]"). I follow WRITER.md unless told otherwise.
Q4 The ten seconds of 9 March before the film, and the language slate: in media.md with the film, or "* " lines at the top of e01.txt? I would take: media.md, since both are before the chapter and skippable.
Q5 Names: after "@" the name as saved on the phone in hand; before the colon one speaker token per person for the whole season; the table in carry.md. Right?
Q6 A draft that is saved and kept (his Drafts folder, sixteen by the end): which event line? Hers uses the existing 'Draft, deleted at 20.41 · "..."'.
Q7 The Khata day page ("K |") and the old rules.toml (Judge Sahab 06:00, Reminder "Tablet", card series "Jay ka niyam"): I keep the forward and the reminder (both are plot), rename the cards for Abhishek, and use the day page only where a phone is in hand for it. Will rules.toml follow carry.md?

## Still unread, to open when its chapter comes
Old script e2 to e15 line by line; script/01_season.md; plan/e02.md to e15.md; plan/00_start_here, 01_truth, 99_checks, rest of 06_pull; plan_v1 to plan_v4 beyond Episode 1; received_v5; reviews/.

## State at 25 Dec 2026, 01:00 IST (after the first compaction)
- Owner at 23:43 on 24 Dec: "Haan, dono karo": (1) write the 100-line DNA of Chapter 1 and show it; (2) put my questions into chapters/QUESTIONS.md on story/tareekh. Both DONE.
- Doc for the owner: "Tareekh: Chapter 1 DNA", https://claude.ai/artifact/NaCGej7E2Ry9ZJMPC7fqS5 (slug aeb266cc-25d8-426c-96aa-8263e074c71e, tab 623d933e-d3ac, node 0306172a-d77b, session msd5zynqvwm), rev 32, all ten sections filled, in simple Hinglish. Link was given to him once already.
- Repo: story/tareekh on GitHub = 47bf7d2 (three commits by "Claude (writer)"): chapters/e01/plan.md (same text as the doc), chapters/e01/plan_check.py (FAULTS 0; mutation-tested), chapters/QUESTIONS.md (Q1..Q10), HANDOFF.md block "NOW: Chapter 1 is planned…", README row. main untouched (af0697c). Never merge.
- Worktree /home/claude/eyes-story is on local branch story/tareekh. orders worktree at 24eeed4 (WRITER.md edition 3, 00:27: CAST.md wanted before ch.1 final; MACHINE.md workflow to come: leave it, pull before push; ch.1-3 enter Phase 55; five strangers play ch.1 in Phase 56).
- Plan decisions awaiting his yes: (1) draft: she hears the 20.39 note at 20.40 alone, types+deletes at 20.41 (player on Vikrant's phone), note shows "suna ja chuka, 20.40" at 21.15, player plays at 21.16; court prints "20.41" at 22.28; cost = her 36 silent minutes. (2) sixth line "6. Bachav paksh — 9 March" at 06.02 + welcome with "Ms. Sahay"; "6. Mysa Sahay — 9 March." at 10.08. (3) first stage photo + habit at 18.30; Advait's second at 19.33 via her.
- Things I settled where the book is silent: Daksh sends the ritual pair at 20.56 ("Ek peda. Paanch daavedaar." "Mysa-ji, daantna mat."); removal 22.21; Zarine only as a call line 21.17 (no written trace of her call to Bhave: Ch.9 discovery); Ira near Mysa on the lawn at 21.20; camera gap 17.59-18.08; delayed 22.24 message cut (he is recording takes after 21.17: BLESSED -> "his last recording begins with her name", E5 C41/C97); mother's sleep question flag SULAYA local; Revaa has the bribe line; rule-1 card at 16.30 on Abhishek's phone; mother at 21.20 then Abhishek at 21.20, WENT 21.21, cap 21.22.
- Book facts verified today: Mysa 44, Daksh 46, Abhishek 41; State v. D. Raizada, Y. Bhatia and R. Sanghvi (Dec 2015); Datta Kale = father of the NICU baby (2014), a founder; Bhave = prosecutor on the bench, lost three trials to Mysa; Philomena = keeper "Khata" (reads written threads via linked desktop since 14 June 2021; cannot hear voice notes/calls); keyboard saves drafts from 07.14 inside the chamber app; Ira = Godavari Salunke (second hand), left-handed, cloth tote; Gawde = the court's ear (police positions), rings, never types; Raju's bottle "R" in well 5 at 18.03 is water; exchange 20.55 (4 filled, reserve 12 with black slash taken); spelling rule line 2705 (mein for "in", toh; saheb only Marathi speakers; fixed lines keep the book's own letters, e.g. Ira's "to").
- NEXT: wait for his yes/changes. Then write chapters/e01/e01.txt (edition 2/3 notation), CAST.md before final. Before any push: git fetch/pull story/tareekh (workflow file may appear).

## State at 25 Dec 2026, 01:35 IST (after the owner's "Kamjor hai. 40/100" at 01:03)
- v1 DNA (69 beats, ledger with codes) got 40/100, no reason given. My diagnosis: old one-phone chapter cut into three; ignored the book's people layer.
- Owner's measures (memory /areas/tareekh.md): 90/100 on flow "like butter", logic, suspense+mystery, and most of all characters the player loves; triangle (Vikrant loves Mysa too); benchmarks Memories of Murder, Andhadhun, Oldboy, Seven, Zodiac, Drishyam, Kahaani, The Departed, Samay, Shutter Island, The Guilty.
- Must-read for every chapter: plan/05_people.md (how love is built on a phone; voices; saved names; ONE kindness an episode each; no joke within three messages of a death; rationed: one spoken "Mysa" (Ch.14), four sent fourth lines (Ch.2, 10, 12, last hour), one handwriting sample of Ira), plan/06_pull.md (habits and when each breaks; "phone or face" once an episode; reveals planted), book Part 02 + 03, reviews/review_of_third_pass.md (20-parameter rubric).
- v2 DNA: exactly 100 numbered lines, no codes, in the same doc (rev 45) and in chapters/e01/plan.md (+ English appendix "For the writer"). Source: /home/claude/work/dna/dna2.py -> out2/plan_body.md. Checker: chapters/e01/plan_check.py (FAULTS 0; mutation-tested).
- New in v2: people first (lines 4-19); spine "likha gaya, bheja nahi gaya"; Sahay: cross (61); Sai's tease (64); struck fourth line + phone-or-face at 20.40 on Vikrant's phone (70) -> lock gives it meaning (91-92); real time 21.15-21.22; everybody orders, Abhishek alone doesn't (79-81); cap turned by the player (83); empty spotlight (85); cab at gate 2 (86); court's limit = only written text from her desk/phone (96); Bill note, locked folder 2016, mother's operation Sunday (48, 53); Ira pen habit 09.55 (43); Mysa's exact reply if she ate (51); Zarine's line (79); Revaa "Counsel." Ratan "Beta." (90); group opens 06.00.
- Repo: story/tareekh = becb430 (plan v2, check, QUESTIONS Q1-Q14, HANDOFF block rewritten, README). main untouched.
- NEXT: wait for his mark/line numbers. Change doc + plan.md together (edit dna2.py, regenerate, diff against doc export). Then e01.txt only after his yes.


## 25 Dec 2026, 02:30 IST · DNA v3 delivered (third form)

Owner's words that made v3: 01:33 "Nhi yaar. You are rushing depth me nahi ja rhe ho engaging banao na"; 01:36 "Suspense mat ghata dena. User must feel ki aur jan na hai aur deep jana hai".

State
- Doc "Tareekh: Chapter 1 DNA" = v3, rev 54 (byline "teesra roop"). Export == source (0 differences). Source: /home/claude/work/dna/dna_v3.py -> out3/plan_body.md, part_1..5.md. Checker: plan_check3.py (= repo chapters/e01/plan_check.py), FAULTS 0; ten planted faults all caught.
- Repo story/tareekh = bca1b48 (pushed; main untouched af0697c; no workflow file on the branch yet). Changed: chapters/e01/plan.md (v3 + English "For the writer"), plan_check.py, HANDOFF.md (only the "## NOW" block), chapters/QUESTIONS.md (Q1-Q14 marked answered with one-line answers; Q15 new: a call the player starts; three small asks).
- orders = 932a28d: WRITER.md edition 5 (02:08) READ. All 14 questions answered. Forms: chapters/e01/open.txt (# OPEN / # DATE / # PHONE lock screen / # THEN), chapters/TITLE.md, chapters/RULES.md, chapters/CAST.md; # DRAFT: D01; # SEEN: HH:MM; @ CALL · Name; # LOCKED: G0101, opens in chapter N; # HOW: group info; old line with a date; sticker = # HOW: sticker + [photo]; # FUSE: n + # IF NO ANSWER: k (once or twice in the story); real time: every minute must hold something, questions wait. Three bars: a choice inside 45 s (line 13), every question answerable in words, nothing essential in sound/colour/real time alone. Two rules: name the speaker after =>; name the chat again after a * line that leaves it.

v3 in one paragraph
Twelve scenes (Drishya 1-12), each in six labelled lines: Parda, Khel, Dil, Gehrai, Jhatka, Khula sawaal. Lines: 1-3 what the chapter does, 4-7 how depth is made, scenes 8-79, open-question ledger 80-89, where the game stays silent 90-94, the player's hands 95-98, differences from the book 99-100. Thread: each lead writes a true thing and does not send it (her draft 20.41, his draft 18.28, the Inspector's struck fourth line 20.40); the court prints one.

Found while checking v3 against the book (DO NOT SPEND IN CHAPTER 1)
- "Jeet gayi. Teeno bari." = the line of Episode 14 (ledger of lines), truth T19: never show the Papa chat of 2016.
- C21 "Recharge successful" is E2: no recharge reminder in E1.
- C32 "Yeh ma'am ko bhi bhejiye" / who first asked for the thali, and the folder 2016, are E3's turn. C33 two men ("chaar shabd", "nau din") is E3.
- C48 "Ira ji" is E6: silent saved name only.
- Dates of the old wrongs not on the E1 files. Black bar = hook of E7; name = E12.
- Philomena (T17), Rege (founder "Nyay", only forwards; first typing is a later lock), Ira: no suspicion in E1. Khata gets no gendered verb.
- "Ab main so jaaun?" is the book's ledger line of Episode 1 and must be letter for letter (E7 echoes it: Sai "AB MAIN SO JAAUN?").
- Book: "On the 21st Daksh tells the junior ... She tells the bench only that he will speak soon ... He gets hours." "The message she can answer changes his last recording."
- Old script gives the draft time 20.41 and Ira's E2 reproach "Woh draft. 'Mera kya hoga.' Woh wahan the, aur aap apna soch rahi thin."

Reply to owner after v3: short plain Hinglish, no link, no marks for myself; asked which scene still feels shallow.

Next
- Wait for his word on v3. If yes: write chapters/e01/e01.txt (+ open.txt) in the forms above; then on "final": papers/, media.md, hints.md, carry.md, check.md, CAST.md, TITLE.md, RULES.md; Hindi/English last.
- If he changes a line: change dna_v3.py, regenerate, edit the doc (find/replace ops; the doc stores curly quotes), export and diff, update plan.md, run the check, commit as "Claude (writer)" with [skip ci], fetch before push, never merge.

## 25 Dec 2026, 03:10 IST · Chapter 1 text written; the owner's FINAL LIST arrived (see /home/claude/work/FINAL_LIST.md, word for word)
- 02:30 "WRITER.md ka edition 5 aa gaya hai. Padho, phir aage badho." (read in full). 02:46 "aise likhna jaise game chlega... baad me coding team ke liye assets bi banane hain." 02:52 the final list: apply, then "chapter ko aur mat chhedo, seedha test karo".
- Chapter text: /home/claude/work/ch1/open.txt + e01_1..5.txt -> e01.txt; checker chapter_check.py (app's reader: nothing not understood; FAULTS 0; one road about 38 min by my rough count). Copied to eyes-story/chapters/e01/.
- Still to do after this note: DNA doc + plan.md to match the final list; a playable test page for 10 players with the three questions; HANDOFF, QUESTIONS (Q16 film at the end, Q17 clock at the player's pace, zoom control, 5-second open with touch); reply to owner in plain Hinglish.

## 25 Dec 2026, 03:15 IST · test page made
- Playable test page of Chapter 1 (owner-only until he shares): artifact "Tareekh · Chapter 1 · test", slug 9824c2ce-fb3a-4470-9c2a-7a43ae6cf9ad, version 1798148492-bbca, https://claude.ai/artifact/KnfcVVsvJigsALztGUkjSL. Source: /home/claude/work/play/template.html + build.py (cuts builders' notes, moves Daksh's unread lines to 21:16) -> index.html; test.js (jsdom: 120 random roads, 0 errors; resume works); shots2.py (Chrome screenshots). Ends with the three questions and a Copy button (outsiders cannot write to a db, so no shared store).
- Chapter text pushed: story/tareekh 3239949 (chapters/e01/e01.txt, open.txt, chapter_check.py).
- DNA source with the final list: /home/claude/work/dna/dna_v3.py (out3/part_1..5.md, plan_body.md), checker plan_check3.py FAULTS 0. STILL TO DO if not done below: put it into the owner's doc (rev 54 -> new), chapters/e01/plan.md, plan_check.py, HANDOFF block, QUESTIONS (Q16 film after the last notification, 40 s; Q17 real time at the player's pace; zoom control; open.txt 5 s with touch), commit + push.

## 25 Dec 2026, 03:50 IST · editions 6 and 7 applied; PDF sent; assets next
- Owner 03:28: "WRITER.md ka edition 7 aa gaya hai. Pehle git pull karo, phir padho. Also final pdf bi dena chapter likha jaye 1 toh and assets ?" -> PDF sent (file "Tareekh Chapter 1 Hinglish.pdf", 72 phone-shaped dark pages; source /home/claude/work/pdf/build_pdf.py + pdf.css + topdf.py: `python3 build_pdf.py ../ch1/e01.txt ../ch1/open.txt ch1.html && python3 topdf.py ch1.html ch1.pdf`). ASSETS ARE NEXT (he asked): papers/, media.md, hints.md, carry.md, check.md, chapters/CAST.md, TITLE.md, RULES.md, with his look ("dark art", "Emily in Paris / Sherlock Holmes in London" for Bombay).
- Edition 6/7 of WRITER.md read. Chapter re-formed (form only): 7 call ends -> `* Voice call ended · Name · N min NN sec`; player's own calls: `# HOW: place a call` + `* HH:MM · Calling · Name · ringing` (21:18 Zarine, 22:24 mother; no single-answer question); `# HOW: contacts`; 6 pictures got `# MEDIA:` (P0112 = screenshot of the roznama, P0105, P0109 forwards); 3 outcomes re-formed. e01.txt now 785 lines, 636 items, 24 questions. Checker chapter_check.py knows the edition 6 rules. Sources /home/claude/work/ch1/e01_*.txt (backup of the pushed 03:02 state in ch1/backup_ed5/).
- Machine check is on the branch (.github/workflows/story-check.yml, LEAVE IT; pull --rebase before every push; push WITHOUT [skip ci] when chapters/ changed so the machine runs). Its report on my commit 6174f10: "1 chapters, 0 problems" (chapters/MACHINE.md, commit 749a483).
- Repo head now 749a483 (mine 6174f10: e01.txt, chapter_check.py, plan.md with final list + English part, plan_check.py, QUESTIONS.md with Q15 answered and Q16-Q19 new). STILL TO DO in repo: HANDOFF "NOW" block; QUESTIONS: tell the planner my place words for his machine (Lawn, Stage, Juhu; `* Name: "..."`); play page source into gen/play/?; assets.
- Owner's doc "Tareekh: Chapter 1 DNA": rev 59 = plan with the final list; export equals out3/plan_body.md.
- Test page updated to the new forms (artifact version 1798149693-f963; localStorage key v2; "Call lagao" press). Photos on it are still words only (no pictures yet).
- Working style the owner keeps for his agents (orders:.agents/skills/nano-coding, studio-lean): compact flat code, build only what is asked, print little, one sheet of small pictures.

## 25 Dec 2026, 03:42 IST · owner asked about video messages; waiting for his answer
- Owner 03:36: "But video msgs honge hi nahi kya ?" Answered (in chat): films in ch1 = wall of six cameras 14:21 (30 s), three clips 15:11 (7-8 s), title film at the end (40 s); nobody speaks to a camera; 9 voice notes. PROPOSED, NOT DONE: two of Daksh's voice notes as video messages with the same words: 11:21 (vanity van, A0105) and 21:19 (lawn, A0108/A0109/A0110). Keep Maa's notes and the 20:39 confession as voice. ASKED HIM: "Kya Daksh ke 11.21 aur 21.19 wale do voice note video message bana doon?" -> wait. If yes: needs a form from the planner (new question Q20: a video message whose words stand on the next line, and a face that speaks) and it is a change to a frozen chapter that HE approves.
- New saved preference of his: in chats about his app, when he asks a question or floats an idea, talk it through first; build only when he asks.
- Repo head 154179a (HANDOFF "NOW" block rewritten with the final list word for word; QUESTIONS has my place words for the machine). Pushed without [skip ci].
- ASSETS: he asked at 03:28; not started. media.md waits for the video answer. Plan: one block per media id with nine fields (id, line, kind, shows, size/length, to be found, must not be visible, sentence for a player who cannot see, words); papers/ one file per id P01..P21 + drafts list; hints.md 24 questions; carry.md; check.md; CAST.md (from plan/05_people.md, no secrets); TITLE.md (slate, three tongues, keyboard names, apps Files/Notes/Gallery/Contacts, the look); RULES.md (daily repeats; shapes of `* ` lines). I re-read all of e01.txt at 03:35 for this.
- PDF builder also usable for an assets PDF later (/home/claude/work/pdf).

## 25 Dec 2026, 04:30 IST · assets written and sent; decisions made on the owner's word
- Owner 03:40: "Nahi i meant clues ke videos. Like tb na mza aayega . Title film 40.second zyada nahi hai ? Fayda toh kuch nahi?" 03:41: "Mai jab bi khta hu suggestion deta hu man na hai ya nahi tum jano and cto jane. Use your brilliance" -> HIS WORDS ABOUT THE STORY ARE SUGGESTIONS; I AND THE CTO DECIDE AND TELL HIM. Do not ask him to approve each change.
- Decided and done: title film V0100 = 12 s (plan line 10, e01 notes, media.md, TITLE.md, Q16); new clip V0104 at 17:59 (8 s, camera 4 goes blind; no question; plan line 46); no video messages of people. Four second hints softened (Q08, Q10, Q14, Q18) so none names the answer.
- ASSETS WRITTEN (repo, commit 64a193b + later): chapters/e01/papers/P01..P21.md + drafts.md; media.md (look + blocks: P0101..P0112, S0101, A0101..A0110 w/o A0104, W0101 with V0111..V0116, V0101..V0104, V0100, O0101, G0101); hints.md (24); carry.md; check.md; chapters/CAST.md, TITLE.md, RULES.md. New canon I added there: 42 bill lines (no years), rider's 8 clauses, three old reports, 8 more questions in "Sahay: cross", looks of all people, the three phones' look and keyboard labels (Mysa `English (India)` then `Khata`; Abhishek `Hinglish`; Inspector `Marathi · English`), crate wells numbered 1-6 top row / 7-12 bottom row.
- Crate facts used (book): 13.57 twelve; 15.00 he drinks one (well 5 empty); 18.03 well 5 refilled with a bottle marked R; 19.05 no. 4 goes up; 19.30 eleven, gap at 4; 20.54 gap at 4, 12 has black line; 20.56 gap at 12, 4 filled, R at 5. V0104 hides the crate's top on purpose.
- Sent to the owner: "Tareekh Chapter 1 Assets.pdf" (108 pages; /home/claude/work/pdf/build_assets.py) and the chapter PDF again (72 pages). Test page updated (artifact version 1798151471-3f0e).
- Machine on the present chapter (788 lines): 1 chapters, 0 problems. QUESTIONS.md: Q16-Q20 open (Q20: app labels Files/Notes, Office IT notice, edited message, media blocks not a table).
- Next: his test with 10 players -> results into chapters/e01/check.md; his "final" -> commit "chapter 1 final", then Hindi + English; plan of Chapter 2 (carry the moved pieces; >= 2 questions inside films).

## 25 Dec 2026, 04:26 IST · cast: ages lowered, looks new (owner's wish for players in their twenties)
- Owner 04:12-04:16: Abhishek 32 (like "Mike Ross"), Mysa 29 (like "Donna"), Ira 24 (like a named actress), Vikrant 39 (like "Harvey Specter"); others as young as logical; no cliche looks; search the world; accept his four "if logically possible"; "Rush nahi krna hai perfect krna hai".
- DECIDED (CAST.md second form, repo b4f1b52+): Abhishek 32 OK (20 in 2016: insurer's youngest field man); Vikrant 39 OK (PSI of 27 in 2016, NOT API; Inspector since ~2026); Mysa 40 (floor: office in June 2011, first acquittal 2012; born late 1987); Ira 34, taken for 26 (she is Godavari: 19 in 2012; 24 would make her a child in 2013; name changed 2017, date of birth not) but the most beautiful face, dressed down; she and Revaa share height and wide-set eyes (sisters; never said). Others: Maa 64, Philomena 52, Judge 68, Zarine 52, Kunal 39, Revaa 37, Ratan 61, Mrs Raizada 67, Mummy 55, Datta 40, Munshi 45, Gawde 26, Shinde 28, Tambe 24, Mini 23, Bunty 23, assistant 24, caterer's boy 19, Sai 15, Daksh 46 (kept: his joke).
- Chapter line changed: 07:13 "Main 40 ki hoon. 70 ki nahi." (e01_1.txt, plan line 14, owner's doc rev 63). All checks 0 faults. PDFs rebuilt and sent again (assets 110 pages; people from page 9). Test page version after this: see publish result.
- No face may be modelled on a real person (planner's rule; CAST.md says so). In chat: tell him "andaaz wahi, chehra nakal nahi".
- Research used (web): actor of "Mike" was 29 at the series' start; actress of "Donna" born Dec 1972 (38 at start in 2011); the series was 2023's most-streamed with younger viewers than its first run; the named actress was born July 1990 (36); older-woman/younger-man pairs are a loved K-drama form; Maharashtra PSI->API->PI takes many years (hence PSI in 2016); women advocates: white/black sari or salwar, black coat, white bands.
- 04:31: all of the above is in the repo (story/tareekh, head after this note: see `git rev-parse`); machine ran on the new chapter file (run "success", report unchanged: 1 chapters, 0 problems). Test page version 1798153040-a0bb. Asset checks on the new CAST.md: no give-away word, no old name, no real person's name; every media id has a block. media.md: "an old woman" -> "a mother" (2 places). The Assets PDF on disk has these two words; the copy the owner holds does not (not worth a third card).
- Told the owner in chat (Hinglish): 2 of his 4 ages taken; Mysa 40 and Ira 34 with reasons; looks of the four; others' ages; what the world shows (ages of the series' players at its start, its young audience in 2023, the named actress is 36, older-woman pairs in Korean drama).

## 25 Dec 2026, 04:37 IST · the owner at 04:32: "Sab git hub pr.daal dena 100% ho jaye toh"
- Put on the branch: book/Tareekh_Chapter_1_Hinglish.pdf, book/Tareekh_Chapter_1_Assets.pdf, book/Tareekh_Chapter_1_test.html; gen/chapters/ (plan_e01.py, pdf/, play/, README.md with the commands); these notes as gen/chapters/NOTES.md. README.md of the branch brought up to date (it still said no chapter was written). HANDOFF: real times, the artifact's address, where the copies and programs are.
- Tested from a fresh copy of the branch before pushing (see the commit).
