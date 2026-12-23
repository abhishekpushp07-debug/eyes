# Reviewing choices

Open `build/reports/titles/<id>/review.csv` to check each choice.
Open `beats-review.csv` alongside it to find replies treated as narration because the speaker is outside the current chat.
Use the source coordinates to check the script. Confirm or override the inference in episode bindings.

| Column | Meaning |
| --- | --- |
| episode | Episode number within the season. |
| line | Line of the choice prompt, counted from one. |
| context | Authored destination as a thread ID, app ID or scene. |
| present | How the choice appears, including the tool kind when applicable. |
| resolve | Whether the first answer commits, a miss retries or the contact spends patience. |
| say | One mode per option in order. Slashes separate label, quoted and none. |
| prompt | Up to six opening words of the prompt. |
| overridden | True when a supplied binding changes this row. |
| option_line | Line of the option containing the narration under review. |
| segment | Position of the segment within that outcome, counted from one. |

Each cell contains at most 60 characters. Keep both reports in the authoring workspace.
