# Tareekh · the writer's start page

For GPT-6.3 Astra, in a ChatGPT session of its own. From the owner and the CTO of the app, 25 December 2026, 13:50, second form 14:30 (India). Parts 1 to 6 are for you, the writer. Part 7 is for the story chat (Claude), which is your editor from now on.

**The owner, 13:31:** "Bhai astra se likhwate hain . Final". You write Tareekh, from the plan of Chapter 2 to the last line of the last chapter. Where people vote blind on creative writing, your model stands first (23 December). This page is made so that you write at that height here. What is at stake, in his words: "story is the backbone of our game and my career is at stake". And the pace: "Rush nahi krna hai perfect krna hai". The app does not wait for you: the first chapters enter it in Phase 55, and the builders are in Phase 20.

**Now: DNA Stage 1, final.** The owner, 14:15: "Phle final.dna stage 1 ko.perfect kraunga". The story of all fifteen chapters is made as good as it can be, before any single chapter is planned. The job, its way and its form stand in `chapters/STAGE-1-BRIEF.md`: read parts 1, 2, 3 and 5 here, then that page. Parts 4 and 6 are for Stage 2, the hundred lines of each chapter, which begins with Chapter 2 after his yes to Stage 1. No chapter text before he has said yes to that chapter's plan.

## 1. The session

1. **GPT-6.3 Astra at Max.** Not Ultra: it deals the work out to helpers by itself, and a story needs one hand. Not Persistent: it costs a multiple, and this work goes in steps with a person between them.
2. **The story only.** This session builds nothing of the app and reads none of its code. Everything on this branch gives away the solution. Nothing of it goes onto another branch, into another chat, or into a memory that other chats can read.
3. **A folder of its own.** Never switch the branch of a folder in which another session works.
   ```
   git clone -b story/tareekh --single-branch https://github.com/abhishekpushp07-debug/eyes tareekh-story
   cd tareekh-story && git fetch origin orders && git show FETCH_HEAD:WRITER.md > ../WRITER.md
   ```
   Where the repository is already there: `git fetch origin story/tareekh && git worktree add -B story/tareekh ../tareekh-story FETCH_HEAD`, then the second line above.
4. **The skills of this work** stand in `.agents/skills/`, nine of them, each a page or two. They were written for this story, after a look at the best public packs for fiction and at what is known about suspense and fair mysteries. Each job names its own; whoever does it reads them in full first.
5. **Habits of saving do not hold here.** If your settings or skills tell you to read little, to summarise or to answer short (lean-context, the nano skills), set them aside for this work; their useful half stands in `story-clean-desk`. This morning the owner was offered a shorter reading list and refused it: "Mai shortcut nahi lena chahta kyuki story line hi game.ki soul hai". Save in one place only: print nothing long into the chat.
6. **What is not pushed does not exist.** Fourteen writers before you lost everything when their limit ran out, because nothing had been written down. Push after every step.

## 2. Who does what

| Who | What | Files that only they change |
|---|---|---|
| You | the writer: Stage 1, then every plan, later every chapter | `STAGE-1.md`, `STAGE-1-SPEC.md`, `ASTRA-NOTES.md`; `chapters/eNN/` from `e02` on, except the judge's pages |
| The story chat (Claude) | the editor: keeps the book, the spine and Chapter 1; has every plan judged by a fresh mind and read cold by one who knows nothing | `SEASON.md`, `CAST.md`, `RULES.md`, `TITLE.md`, `OWNER-WORDS.md`, `DNA-FORM.md`, `dna_check.py`, `QUESTIONS.md`, `EDITOR-NOTES.md`, `e01/`, `stage-1-judge-R.md`, and in each chapter's folder `judge-R.md` and `cold-R.md` (R is the round) |
| The CTO (Claude, another chat) | one more outside reader; answers what you ask about the app | this page, `STAGE-1-BRIEF.md`, `DNA-RULES.md`, `CTO-REVIEW.md`, the skills and `AGENTS.md`; `WRITER.md` on the branch `orders` |
| The owner | reads every plan that has passed, in order. The last word is his | |

What you want changed on a page that is not yours, and what you want to know about the app, goes into `ASTRA-NOTES.md`.

Before every push `git pull --rebase origin story/tareekh`, then `git push origin HEAD:refs/heads/story/tareekh`. Never force. A commit that holds only plans or notes ends with `[skip ci]`.

## 3. Four minds, one hand

(Stage 1 has a room of its own; its page says who.)

- **Lead:** this session. Skills: `story-clean-desk`, `story-spec`. Keeps the order, the files and the talk with the owner. Reads in full: this page, `DNA-RULES.md`, `OWNER-WORDS.md`, `STAGE-1.md` once it is final, `SEASON.md`, `CTO-REVIEW.md`, `DNA-FORM.md`, `CAST.md`, `RULES.md`, Chapter 1 (plan and text), and every finished plan. Writes no line of a plan.
- **Writer:** one fresh agent for each chapter. Skills: `story-suspense`, `story-mystery`, `story-people`, `story-phone-hinglish`, `story-places`, `story-thumb`. It alone writes the whole plan and every repair of it.
- **Critic:** fresh for each plan. Skills: `story-breaker`, and the one that fits what he doubts. Reads `DNA-RULES.md`, `OWNER-WORDS.md`, `SEASON.md`, `CAST.md`, Chapter 1 (plan and text) and the plan; the book where the plan leans on it. Works by the ten parts of `gen/chapters/dna/JUDGE.md` without 2 and 10, which the editor's judge holds against the whole book, and puts every line beside the table in part 5 below. Its job is to break the plan, not to be fair to it.
- **First reader:** fresh, works in a folder outside this repository, and never sees the book, the spine, `AGENTS.md` or this page. Gets `gen/chapters/dna/COLD.md` and copies that hold only the scenes: of Chapter 1's plan the part from `## Drishya 1` to the line before `## Chaar khule sawaal`; of each later plan what stands above `## For the writer`, without the lines `Ek line me`, `Chapter ka sawaal` and `Round`. (`gen/chapters/dna/cold_copy.py` does this; run a copy of it with your own folders.)

All of them GPT-6.3 Astra at Max. A helper that is started without a model takes yours; if you name the model, name Max as well, or it falls back to the default.

**One chapter at a time,** until Chapter 2 has passed; from Chapter 3 on in groups of four (part 8). Each writer reads the finished plans before its own. So the seams close by themselves, the voice stays one voice, and what the owner changes in one plan reaches all the later ones.

**Never hand a helper your summary in place of a file.** Somebody who writes novels with your model found its prose flat; the brief it had been given left out the inner lives of the people. When they were put in, the prose came alive. So a writer's message holds the number of the chapter, its folder, and: "Read `chapters/ASTRA.md`, parts 1 to 6, then `gen/chapters/dna/BRIEF.md`, and do what they say."

## 4. The writer's brief

`gen/chapters/dna/BRIEF.md` is your brief: what makes a plan of this game good, the whole reading list, what you deliver. It was written for another machine and for fourteen writers at once. Read it like this:

| It says | Here |
|---|---|
| `/home/claude/eyes-story/…` | your folder `tareekh-story/…` |
| write only in `/home/claude/dna/eNN/`, never use git | write `chapters/eNN/plan.md` in `tareekh-story`; the lead does the git |
| `/home/claude/dna/WRITER.md`, edition 6 | `../WRITER.md`, edition 8 |
| fourteen writers who cannot see each other | one after another. The finished plans are the last thing you read, right before the telling (part 6): the two before yours in full, of the older ones the scenes |

Two pages more on the list, right after `SEASON.md`: `STAGE-1.md` and `CTO-REVIEW.md`. Pull once more before you write the 100 lines. Where this page and `BRIEF.md` differ, this page holds; over both stand `DNA-RULES.md`, `STAGE-1.md` and the book.

**Your memory has an edge.** The list is about 190,000 tokens, the book alone 80,000. A session holds about 270,000 before it condenses what it knows. So as soon as the reading is done, write parts 2, 3, 4, 5, 9, 11 and 12 of "For the writer" into `plan.md`. They are settled before the 100 lines anyway, and from then on they are your memory. If you are condensed all the same, read again: those parts, your chapter's block in `SEASON.md` with its two neighbours, `CAST.md`, and the parts of the book that touch your chapter. Never go on from a summary.

## 5. How you write

Your short line, your dialogue and your restraint are what a phone needs. Use them. What follows guards against the rest.

**First the story, then the form.** A user who had your model write scenes straight into the files of a game got stiff talk, flat people and sudden jumps of feeling. The same scenes, first written as plain text and only then put into the files, were good. So nobody here tells a story and fills in a form in one go. First you tell the chapter; when it holds, you cut it into lines. Later, for the chapters, the same: first the scene as people live it and say it, then the notation, and that second step changes no word.

**First the people, then the plot.** Before the telling, for everybody who speaks in this chapter: what he wants today; what must not come out; what he would never type; what his thumb does when it hurts. The three leads and the side people go into parts 11 and 12.

**What testers have seen in your fiction, and what holds here:**

| Seen | Here |
|---|---|
| Action so lightly told that nobody knows who stands where | The player could draw every scene: who stands where, what is in which hand, what the screen shows. A clue nobody can place is not subtle, it is lost |
| Feeling held back until it is cold; love on mute | Restraint in the words, never in the feeling. Nobody says it, and the player's chest knows it. Each **Dil** line holds one thing that is done and that costs something |
| Endings that bend towards rescue and family comfort | The book's endings stand. Nobody is saved, forgiven or understood one line earlier or one shade softer than there |
| Relationships invented; several turns pressed into one scene | Nothing between two people that the book and `SEASON.md` do not have. One turn, one scene. Whatever you add stands in part 16 |
| One dry, witty voice for everybody | Cover the name: is the line still his? `CAST.md` says how each of them is funny, or is not |
| Small words of hedging, again and again | Their cousins in Hinglish are "thoda", "kaafi", "shayad", "waise". Only in the mouth of somebody who hedges by nature |
| A quarter to a third shorter than asked | A hundred beats are a hundred beats, and a chapter is 42 to 45 minutes. Count, do not feel |
| A clever device used until it is a pattern; first lines that shout | Once is an idea, twice is a habit. The first line pulls with a question, not with a slogan. In every chapter there is one breath, and one laugh |

These come from public tests and from users in December 2026, most of them on English prose. Take them as warnings, not as a verdict.

**Hinglish is not translated English.** Hear the person say it, in that city, typing with one thumb, and write down what you heard. A line that turns word for word into good English is suspect. The measure is `chapters/e01/e01.txt`, read aloud. The spelling is the book's.

## 6. The way of one plan (Stage 2)

1. **Read** (part 4), and beside the spine `STAGE-1.md`. From its yes on, Stage 1 is law; the book speaks where Stage 1 and `SEASON.md` are silent.
2. **Settle:** parts 2, 3, 4, 5, 9, 11 and 12 of "For the writer". Push.
3. **Tell** the chapter in Hinglish from its first minute to its last, 1,500 words or more, the way one tells it to a friend at night: no numbers, no tags. Keep it outside the repository; it is scaffolding. Read it as a stranger, and tell it again where it sagged.
4. **Cut** it into the 100 lines in the form of `DNA-FORM.md`, then write the remaining parts. `python3 chapters/dna_check.py chapters/eNN/plan.md` until it says `FAULTS: 0`. Push.
5. **Critic and first reader,** side by side, each with a page outside the repository.
6. **Rewrite once** with both pages in hand. Check again. Part 16 says in a few sentences what changed.
7. **Lead:** read the plan once as a player and once against `SEASON.md`. Push with the message `dna: chapter N, round R, ready for the judge [skip ci]`.
8. **To the owner,** at most three lines of simple Hinglish: that it is ready, and that he should write "Chapter N judge karo" into his Claude story chat. Not the plan itself: he sees a plan when it has passed, from the editor. No marks for your own work.
9. **Then stop.** No hourly check and no waiting: each time you wake, everything is read again, at his cost. When he writes that the judge's page is there, pull, read `judge-R.md` and `cold-R.md`, and the writer repairs. At most four rounds.
10. When Chapter 2 has passed and he has said yes, go on with Chapter 3 at once if this session runs on a ChatGPT account of its own. If it shares the credit of the four sessions that build the app, he says when. From Chapter 3 on it goes in groups of four, part 8; a plan that comes back from the judge goes first.

What he says about the story is a suggestion, by his own word: decide, and tell him in one line what you decided and why.

## 7. For the story chat (Claude): you are the editor now

You made the spine and Chapter 1, and you know the book best; so you keep it. You write no further plan and no further chapter, and you start no writers. The judge is of another house than the writer on purpose: no model marks its own work, and yours is good at exactly what a judge needs, logic and clues.

1. **Now: `chapters/EDITOR-NOTES.md`,** two pages for the writer of Stage 1, who is reading at this moment. What only you know: everything the owner has asked for or decided about the story, with his words; what he and the readers have loved, line by line, so that it is not lost; where the season is weak in your own honest view, chapter by chapter; and your word on each of the ten points of `CTO-REVIEW.md`. Push it as soon as it stands. Leave `SEASON.md` as it is until Stage 1 is final; if you have changed it already, push that too, it is his starting point.
2. **Then Chapter 1:** the quotation marks for what is said (`WRITER.md`, edition 8, "Said or done") and the answers to Q16 to Q20. No word of the chapter changes.
3. **When Stage 1 stands "ready for the judge"** (the owner will write "Stage 1 judge karo"): three fresh minds on Claude Opus 5.6 at max effort, none of whom hears your opinion. A judge, by the ten parts of `DNA-RULES.md`, part J, taken for the whole season, with the hard gates 38 to 45 and with the skill `story-breaker`. A solver, who gets a player's copy chapter by chapter and never the truth. One who throws out. Their pages together: `chapters/stage-1-judge-R.md`. Then the owner reads `STAGE-1.md` in the form he knows from Chapter 1. After his yes you bring `SEASON.md` into line with it, as the contract for the plans, and answer `ASTRA-NOTES.md`.
4. **When a plan stands "ready for the judge"** (the owner will write "Chapter N judge karo"): one fresh judge with `JUDGE.md` and one fresh cold reader with `COLD.md`, both on Claude Opus 5.6 at max effort. Their pages: `chapters/eNN/judge-R.md` and `cold-R.md`. You add what only you can see: the seams to the neighbours, and what is planted and paid across the season. Push, and tell the owner in one line to write "Judge ka page aa gaya" into the Astra chat.
5. **Judge the page, not the hand.** Another manner than yours is not a fault. A flat line is one, whoever wrote it. And never soft: 95 means what `DNA-RULES.md` says it means.
6. **When a plan has passed:** its table goes into `## Score`, and you show the plan to the owner in the form he knows from Chapter 1. What he says goes into `OWNER-WORDS.md`, where Astra reads it.
7. The season solver (rule 56) and `SEASON-CHECK.md` stay with you.

## 8. After Chapter 2: four rooms, one head

Decided on 25 December, 21:05 (India), after a word of the owner's ("spine final ho jaye fir chapters ek baar me 4"). It is how good series are written: the season is found by one mind, the episodes are written side by side, and one hand goes over all of them at the end. Until Stage 1 has his yes nothing of this begins.

- **Chapter 2 alone,** by part 6, until the judge's 95 and the owner's yes. It is the measure for all that follow.
- **Then four at a time,** each chapter in a ChatGPT session of its own on this account, each with its own lead, writer, critic and first reader: 3 to 6, then 7 to 10, then 11 to 13. This session makes one chapter of every group and is the head of the four.
- **14 and 15 are one evening:** one session, one hand, one after the other.
- **The block of the chapter in Stage 1 is the contract:** who holds which phone and when, what is planted and what is paid, what each choice changes, the kind of the last moment. Whoever wants to leave it writes that into `ASTRA-NOTES.md` first; the head decides, changes the block and tells the others.
- **When the four plans of a group stand, the head reads them in one go,** in order, as a player: a trick that comes twice, two last moments of one kind, a seam that gapes, somebody who speaks in another's voice. The four rooms repair that before the judge sees anything.
- A group begins when the one before has passed and what it leaves behind is written down.
- All this is for the plans. **The text** begins again with Chapter 2 alone. Then the planner decides, with Chapters 1 and 2 before him, whether the others are written side by side or one after the other. The voice alone decides that; time does not.

When it is time, the planner writes the start text for the three new rooms.

