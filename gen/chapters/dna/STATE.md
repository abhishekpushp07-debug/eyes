# DNA of chapters 2 to 15: the state of the work (the lead's own page; kept up to date after every step)

**Closed on 25 December, 15:39.** GPT-6.3 Astra writes now (`chapters/ASTRA.md`); this chat edits and judges. No writer named below is woken again. What is still in use from this folder: `BRIEF.md` (the writer reads it through the table in `ASTRA.md`, part 4), `JUDGE.md` and `COLD.md` for the judges and first readers whom the editor starts on his word. Those must not open `chapters/EDITOR-NOTES.md`: say so in the message that starts them. The rest of this page is history.

Owner, 25 Dec 2026, 04:48-04:49 IST: "git pull karo. Phir chapters/DNA-RULES.md padho: yeh mere aur CTO ke pakke niyam hain. Usi ke hisaab se baaki 14 chapter ka DNA banao. 14 agent khud chalu karo, sab Fable 5.2 max par. Yeh meri ijazat hai.ask everyone to use their maximum brilliance and maintain world most suspensful game and highly engaging personality of our game and be in coherency and be perfect. You too use your brilliance and check.all the agents that they are working exactly the way you want them to and following all rules. Give your best. Go" + "Sabko dna stage 1 bi de dena jo pura 15 chapter ka likha gya hai. Taki follow kr ske ."

My reading of "DNA stage 1": the old plans of all 15 episodes (plan/e01.md to e15.md) and Part 04 of the book. Both go to every agent. Told him so at 04:52.

Rules page: chapters/DNA-RULES.md (pulled at 04:49, commit 33cb55e, by the planner). Steps: 1 spine SEASON.md (me alone) -> 2 one writer per chapter (Fable 5.2 max, fresh) -> 3 seams -> 4 season reader (me) with SEASON-CHECK.md -> owner sees ch 2, then 3...
Part J: a fresh judge per plan (10 parts x 10; pass = no hard gate, no part under 9, 95+), a cold reader who has not read the book, one season solver; a failed plan back to its writer, at most 4 rounds.

## Where things are
- Repo worktree: /home/claude/eyes-story (branch story/tareekh). Agents READ here, never write here, never use git.
- Agents write to /home/claude/dna/eNN/ (think.md, plan.md). I copy into chapters/eNN/plan.md after checks.
- Pack for agents: see /home/claude/dna/PACK.md (to be written).

## Step log
- 04:49 pulled; DNA-RULES read in full.
- 04:53 task list made; reading the book again for the spine.
- 05:3x chapters/SEASON.md written (the spine): parts 0 (which page wins), A (12 decisions for the owner), B (fixed by Ch 1), C (truths by chapter, rationed things, drafts count, Gawde's rise, full set pieces at 4, 6, 9, 10, 12, 15, app table), D (15 chapters, 12-14 lines each), E (people first met after Ch 1, fixed names). Read for it: book Parts 01, 03, 04, 07 (most), 08, 10 (history, hearing, 23.40), people pages, love steps; Ch 1 plan "For the writer", carry.md, RULES.md, open.txt; plan/00, 02, 05 (parts).
- NOT yet re-read by me in this context: book Part 02 scenes written (313-448), Part 05 "who was where" tables, Part 06 (Court Room 6), Part 09 (last hour, endings), Part 11. Read the matching part when checking the chapter that needs it.
- 05:2x written and pushed: chapters/SEASON.md, OWNER-WORDS.md, DNA-FORM.md, dna_check.py; gen/chapters/dna/BRIEF.md (= /home/claude/dna/BRIEF.md, the one brief for all writers). Folders /home/claude/dna/e02 .. e15 made.
- NEXT: start 14 writers (Agent tool: subagent_type general-purpose, model fable, effort max, background). Each prompt = chapter number + folder + book pointers + "read /home/claude/dna/BRIEF.md first".
- AFTER: for each finished plan: run dna_check, read think.md + plan.md, write findings to /home/claude/dna/eNN/lead.md; then seams (SendMessage to writers), judges (fresh agents), cold readers (fresh, no book), season solver; SEASON-CHECK.md.
## Agents (id or name -> chapter), filled when they start
- 05:20 IST: ALL 14 WRITERS STARTED (general-purpose, model fable, effort max, background). Each writes /home/claude/dna/eNN/think.md then plan.md. To send one a message: SendMessage to its id.
  - Ch 2  a2668af74a8fa332b
  - Ch 3  a8ae455c779115e5f
  - Ch 4  ac18b8b7fce6dc95c
  - Ch 5  a1c15d33b1f906e36
  - Ch 6  a6bfaf318f7949668
  - Ch 7  aa42b3c530abc7087
  - Ch 8  a03bf37220aba4358
  - Ch 9  a89900af3cf9c7add
  - Ch 10 aae32f2ed7722a315
  - Ch 11 a3aeb807b69ceebc1
  - Ch 12 a0e800b79c4c22ac3
  - Ch 13 ac3e486f4f97e1312
  - Ch 14 aae27091cc9bd5f4a
  - Ch 15 a9d74ec8d96819666
- I keep my own turn alive while they work (poll the folders), because processes may be stopped a few minutes after a reply ends.
## Round 1 results (filled as plans arrive): chapter · check · my reading · what goes back
- 05:21 Ch 11 writer a3aeb807b69ceebc1 FAILED after 4 minutes: "Fable 5.2's safeguards flagged this message ... [reasoning_extraction]". Passed on to the owner. Cause most likely my brief asking for a separate think.md with all thinking in writing. BRIEF.md v2: no think.md; the preparation goes into the plan's "For the writer". Correction sent to the 13 running writers (SendMessage). New Ch 11 writer: aec55747c6e865acd (replaces the id above).
- I do NOT write any chapter's plan myself if a writer is stopped by safeguards; if it happens again for a chapter, ask the owner whether another model may write that one chapter.
- 05:30 written: /home/claude/dna/JUDGE.md (judge's brief and page form), COLD.md (first reader's brief), cold_copy.py (makes /home/claude/dna/cold/chapter_NN.md: the 100 lines only; Chapter 1 = its twelve scenes, lines 08-79).

## 25 Dec, 11:43 IST: ALL FOURTEEN WRITERS HAVE STOPPED. No plan exists; every folder e02 .. e15 is empty.
- Chapter 9 (a89900af3cf9c7add): stopped by Fable 5.2's safeguards, the same message as Chapter 11's first writer ("reasoning_extraction"). It had been started with the first form of the brief, which asked for a separate file of thinking.
- All the others, and Chapter 11's second writer (aec55747c6e865acd, started with the corrected brief): "You've hit your Fable limit · resets Dec 30, 12:30am (Asia/Kolkata)".
- They had only read. Fourteen at once used up the limit before a line was written. Lesson: start two at a time, in the order of the chapters, so that what is finished stays finished.
- The lead did not tell the owner when it happened; he found out at 11:41 by asking ("Abhi tk bna nahi ?sara chPter"). He had switched this chat to Opus 5.6 himself; that is the model of this chat, not a word about the writers.
- DNA-RULES.md, step 2, asks for Fable 5.2 at max for every writer, judge and reader. So the model of the writers is the owner's to change, not the lead's. Asked him at 11:43.
  - If he says yes to Opus 5.6: new writers (fresh, two at a time, from Chapter 2; Chapters 9 and 11 too, he has been told why they stopped); on 30 December Fable judges the plans.
  - If he wants Fable: after 30 Dec 00:30 IST wake the stopped writers by SendMessage (they may continue from where they were), two at a time; new ones for 9 and 11 with the corrected brief.
- 25 Dec 11:50, the owner: "Mai credit deta hu fable hi use krna shi rhega". So: Fable 5.2 at max for all fourteen, paid with his credit. Nothing on Opus. This chat itself runs on Opus 5.6 (he switched it); only the writers, judges and readers are on Fable.
- BRIEF.md, third form: shorter reading (about 60 of 100 of the first form): the book's common parts plus the parts named for each chapter, the rest to look up.
- Order from now on: Chapter 2 first and alone (shows whether the credit works and what one plan costs), then small groups in order of chapters, so that a finished plan is never lost again. Stopped writers are woken with SendMessage; Chapter 9 gets a new one.
- 25 Dec 11:53: Chapter 2's writer was woken; it came back at once with the same message: the Fable limit, until 30 Dec 00:30. So his credit was not active yet. Waking a stopped writer works; only the limit stands in the way.
- 25 Dec 11:54, the owner: "Ek aur baat agar mai new account lu credit llene ki jagah toh usko fir se pdhna pdega ? Mai shortcut nahi lena chahta kyuki story line hi game.ki soul hai. Kuch paise bachakar pura game barbad krna bevakufi hai". So the shorter reading list of 11:51 is withdrawn: BRIEF.md asks for the full reading again (fourth form). When Chapter 2's writer is woken again, tell it that the shorter list in the last message no longer holds.
