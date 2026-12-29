## Ringing choices · proposed addition

Set `present = "call"` and `from` to the resolved contact ID. Use the existing positive `deadline` in seconds for ring time. Keep the choice and options in script order. Omitting the presentation leaves the normal decision sheet intact.

Each option takes one unique `role`.

| Role | Requirement | Effect |
| --- | --- | --- |
| `message` | The effective sent text equals the entire nonblank label. Use `say = true` to send the label. | Choose that option and decline. |
| `decline` | No additional condition. | Choose that option and decline. |
| `ringout` | Declare a deadline. | Set this option as the sole `onTimeout` target. A timeout records a miss. |
| `answer` | Each reachable continuation leads to a call context or call-ended event for this caller. | Choose the option and continue the written call. |

Stage `call.incoming` for presentation only. The choice retains its own effects. The ring itself writes nothing to a thread. The session writer resolves the staged row once from the committed choice or timeout.
