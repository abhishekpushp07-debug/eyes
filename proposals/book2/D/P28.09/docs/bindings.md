## Ringing choices · proposed addition

Set `present = "call"` and `from` to the resolved contact ID. Keep the choice and options in script order. Omitting the presentation leaves the normal decision sheet intact.

For a timed ring, pair `deadline` with one `ringout` option. Use 6, 9, 12, 15 or 18 seconds for the current waiting profile. A partial or unsupported cycle count is a binding error. The runtime receives the full interval in milliseconds and uses active time only. A gesture at the deadline resolves through `Timeout`.

Each option takes one unique `role`.

| Role | Requirement | Effect |
| --- | --- | --- |
| `message` | The effective sent text equals the entire nonblank label. Use `say = true` to send the label. | Choose that option and decline. |
| `decline` | No additional condition. | Choose that option and decline. |
| `ringout` | Declare a deadline. | Set this option as the sole `onTimeout` target. A timeout records a miss. |
| `answer` | Each reachable continuation leads to a call context or call-ended event for this caller. | Choose the option and continue the written call. |

Stage `call.incoming` for presentation only. The choice retains its own effects. The ring itself writes nothing to a thread. The session writer resolves the staged row once from the committed choice or timeout.

The answer must work on every branch. Only invisible control flow may intervene before the matching one-to-one call context or call-ended event. A branch that can stop or loop before reaching either fails with `BIND_CALL_ROLE_ANSWER`.
