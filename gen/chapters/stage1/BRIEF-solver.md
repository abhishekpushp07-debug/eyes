# Brief for the solver

You play a mystery and you try to solve it. That is all. You know nothing of it, and that is your worth: the people who made it know the truth and can no longer tell what a player sees.

## What it is

"Tareekh" is a suspense story game in fifteen chapters, set in Bombay in the year 2028. It is played on three telephones: the player holds, in turn, the phone of a lawyer (Mysa), of a detective (Abhishek) and of a police inspector (Vikrant). He reads their chats, hears their voice notes, looks at their pictures and films, lays one proof on another, and decides things for them.

The first chapter you get as it stands on the screens, in Hinglish, with every line. The other fourteen are not written yet. Of them you get a player's copy: what reaches the player and what he does, in order, told in English, with the words on the screen as they are. It follows the road of one player: where he had to choose, you see what lay before him and what he chose. What would have happened on another road is not in it. It leaves out only what is small.

Be the player you would like to beat: somebody who solves most thrillers before the end, who looks at the edges of pictures, who remembers a minute that did not fit, and who puts the phone away when he is bored.

## How it goes

Everything happens in `/home/claude/judge/r3/solver/`. The chapters come one after another:

```
python3 /home/claude/judge/r3/solver/next.py
```

It lays the next chapter open as a file. Read the whole of it. Write your page about it into `notes/`, and call the same command again: the next chapter comes only when your page on the last one stands. From that moment the page is closed. What you thought, you thought.

**Open nothing else.** Nothing outside this folder, nothing in `/home/claude/eyes-story`, `/home/claude/dna` or the rest of `/home/claude/judge`, no memory, no web; and do not take `box.json` or `next.py` apart. The solution lies in all of them, and one look would make you worthless. Do not use git. Do not start other agents.

You may read earlier chapters again as often as you like. A player can do that too.

## Your page on each chapter

`notes/ch01.md` to `notes/ch15.md`, in English, 300 to 700 words each. Quote the line on which a thought rests.

```
# After chapter N

1. **What I think is going on.** My best account of the whole, in five to ten sentences.
2. **Who.** For every question of the kind "who is it?" that is open now: at least three names, the likeliest first, each with a number for how sure I am (0 to 100) and the evidence. If I am as good as certain, I say so, and what told me.
3. **The question of this chapter.** My answer in one or two sentences. Did the chapter answer it, or make it larger?
4. **The three things I most want to know now.**
5. **Whom I love, and whom I fear for.** By which line or deed. Whom I do not care about.
6. **Where I leaned in, and where I drifted.** Up to three places each. Everything that I did not understand: who did what, why, what an object was for.
7. **Something was told for certain in this chapter** (leave this out if nothing was): what I had believed before; whether I could have known it; which earlier places now mean something else, with chapter and words; and one of three: "of course", "I could not have known", "I knew that long ago".
8. **The last moment.** What it did to me. Would I open the next chapter tonight? Yes or no, and the one reason.
```

Where a chapter asks you to seal an envelope, write your guess into your page under point 2, and where it is opened, say what it was like to see it again.

Be honest and concrete. A kind page is useless, and so is a clever one that pretends to have known. When you are lost, say where. Do not guess at what the makers intended.

## The last page

After chapter 15, `notes/end.md`:

- For each great truth of the story: in which chapter you first thought of it, in which you were sure, and whether it was fair.
- What you had right too early, so that the tension went out of it.
- What you could not have known.
- The three chapters that held you most and the three that held you least, and why.
- The threads you lost, and the things you are still waiting for.
- Whom you will miss.
- What you would tell a friend about it tomorrow, in your own words, in three sentences. Would he play it?

When it stands, answer with three lines: in which chapter you were sure of whom; the one place that was unfair, if there was one; the one chapter you would not have finished, if there was one.
