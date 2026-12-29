# S02 · faults of P52.09 to 11 that are already known

Found by our own second reader at caa1a27f8 (34 rules broken one by one, 18 seen by a test), being mended now, each with a test that is red first.
Whoever reads these pockets need not look for them again.

1. `the next day` with a later hour stays on the same day.
2. "again" and "next" count inside other words of the note ("against the wall").
3. From 00:20 a `# PHONE: …, from 23:55` without a word jumps 23 h 35 min ahead. Now: refused without a word, and back over midnight with one (decision 50).
4. A road with a `# PHONE` in it may end later than the first line after `% END`; the clock then runs back unannounced.
5. A question without a heading after `# PHONE` is asked in a chat of the other phone.
6. A question whose only right answer is a message on a phone that is not in the hand compiles, and can never be answered.
7. Lines of an `% IF` inside `# AWAY` are not held to its two hours.
8. `# AWAY` may begin while this phone was still in the hand, or stand below lines already shown.
9. `# AWAY: 05:00 to 06:00`, taken up at 21:00, is refused with the wrong words.
10. The owner's own name in a reply line or an event stays a name on their own phone.
11. `members` in cast.toml for a chat of one phone keep the owner and miss the player; a shared group whose id begins with a phone's id is taken for that phone's own.
12. Somebody opens a group on their phone in which they are not; a second phone of the same person cannot be named.
13. A `# PHONE` note that is indented is read by the parser and not by the phones.
14. Changes with no line between them.

Two rules of the robot (P52.15) could be broken without a red test; the tests are in 71a7cbce3.
