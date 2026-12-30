# You have reached an ending. What now?

You have played the whole season on a phone, to its last line. Please write that down once. It takes a minute and you need no program for it
except a text editor.

**1. Your thoughts go to the owner, not here.** Write down in your own words what felt wrong, too fast, too long, or good. Put a number above
it: 1 for your first note, 2 for the second. Give that page to the owner. This place is public, and your words may tell the story.

**2. One line goes here.** Whoever put the game on your phone can print it for you, ready to copy:

    python3 tools/book3/endings.py build/titles/<title>

The line looks like this:

    p75,home,3f9a01c2d4e5,5b470c502b2e,2027-01-14,floor,1

| Field | What it says |
| --- | --- |
| title | The game. Copied. |
| ending | The ending you have reached. Delete the lines of the others. |
| build | Which state of the game you had on the phone. Copied, never guessed: an ending in an older state does not count for the new one. |
| engine | Which state of the program was on it. Copied, for the same reason. |
| day | The day on which you reached it: year, month, day. |
| phone | `floor` for a weak phone with 4 GB of memory, `reference` for a strong new one, `middle` for one in between. |
| note | The number of your page for the owner. `0` when you have written none. |

**3. Put the line at the end of `docs/book3/endings.csv`.** Your name does not belong there, and there is no field for it.

The command from step 2 then says which endings nobody has reached yet.
