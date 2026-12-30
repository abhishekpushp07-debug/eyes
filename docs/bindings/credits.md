# Who made it: `book/credits.toml`

The roll that runs after the last evening. It stands in the order of this file.

```toml
ours = ["icons/*"]

[[section]]
title = "Voices"

[[section.line]]
name = "Ada Brook"
role = "Brae"
rights = "Used with kind permission"
covers = ["voice/*/brae-*"]
```

| table | key | meaning |
|---|---|---|
| `credits` | `ours` | Files that need no line, because the project made them. |
| `section` | `title` | The heading, in the words of the title. |
| `section` | `line` | The names below it, each as `[[section.line]]`. |
| `section.line` | `name` | Who. A name that is still missing stays out of the roll. |
| `section.line` | `role` | What they did, or whom they played. |
| `section.line` | `rights` | The sentence that a voice, a piece of music or a picture has to carry. |
| `section.line` | `covers` | The files that this line speaks of. |

A file is written as its path below `assets/`; a `*` stands for anything. Every file of the title needs a line that covers it, or a place under `ours`. A file that
nobody covers and a name that is missing are warnings in a draft and faults in a release. A pattern that covers nothing is always a warning.
A draft may be without this file. In a release its absence is a fault in a title with `endings.toml`, which shows the names, and a warning in any other.
The packs hold the roll from the last evening on: a name in an earlier one would tell who is still to come.
