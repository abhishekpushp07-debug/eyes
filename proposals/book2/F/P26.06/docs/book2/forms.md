# Reading answer forms

The examples below are individual strings in a choice option's `targets` array. TOML literal strings keep the inner quotation marks intact. These examples use synthetic names. The prototype requires an external resolver for existing item identity, text, panel availability and path evidence.

| Expression | Writer check |
| --- | --- |
| `phrase(message(desk, 09:50, "Ready"), "blue tag")` | In the message beginning “Ready”, the folded words must occur exactly once. |
| `phrase(line(note, 2), "blue tag")` | The file line must already be reachable on every path. The same requirement applies to a message. |
| `set(file(note), line(note, 2))` | Use at least two distinct messages, pins, files or lines. An app with a panel is valid only in details. Reordering the same set cannot distinguish options. |
| `nothing()` | Reserve this answer for one option per choice. |
| `details(message(desk, 09:50, "Ready"))` | Select the panel for the named message. |
| `details(file(note))` | The file must have a details panel. |
| `details(app(desk))` | The app must have a details panel. |
| `event(desk, "Ping")` | Identify the timeline item by context and event prefix. |

