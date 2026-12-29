# A day with your script

**Preview only.** These commands describe the planned tools. This draft cannot run them.
The earlier version of `check` only looks for script errors.

## Set up once

1. Install the Java runtime supplied for the project.
2. Install the studio command, `studioc`. Ask your collaborator to show you the project
   folder and open a terminal there. A terminal is a window where you type commands.
3. For phone previews, install the Android Debug Bridge on your computer. Connect a
   rehearsal phone by USB cable and use the private debug build, the copy meant for practice.

## Choose how to look

**Read it now.** The terminal player moves through an episode quickly. Choose an
answer by its number. You need only Java and the studio command.

**See the shape.** Open the storyboard to see key moments as pictures in order.
Use the line under a picture to find the spot to edit. Keep this page private.

**Try it on a phone.** Leave watch running while you write. The phone follows each
successful save. If a line fails, the phone keeps the last working version. Fix the
line shown in the terminal and save again before judging the change.

## Five questions for the day

Use your project's short name in place of `sample`, your episode number in place of
`1` and the agreed earlier version in place of `r1`. Use a second terminal while watch runs.

| When | Example | What to look for |
| --- | --- | --- |
| Start writing | `studioc watch sample` | Did my save work? Look for the time it took or a line to fix. |
| Try a choice | `studioc play sample 1` | What does the player see after this answer? |
| Adjust the rhythm | `studioc pace sample 1` | Where is the longest wait or stretch of reading without a choice? |
| Before sharing | `studioc check sample` | What failed? Read the warnings about missing work, too. |
| Compare versions | `studioc diff --since r1` | Will a saved game restart? Which translations need another look? |

Read the comparison even if it finishes successfully. If it flags a season break,
pause and review the change before signing off.

The tools never change your script, never write a line for you and never ship the game.
