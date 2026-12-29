# A message set for later

Somebody writes a message now and lets the phone send it later. In the script it is an ordinary message at the minute it goes. The block says when it
was written.

```toml
[[later]]
at = 'message(bruno, 23:52, "Look under the mat")'
set = "14.10"
```

| In | Key | What it means |
|---|---|---|
| `later` | `at` | The message. It needs its clock in the script. |
| `later` | `set` | When it was written: `"14.10"`, or with its day `"6 Mar 2031, 14.10"`. |

- A clock alone is on the day the message goes. A message that goes shortly after midnight may be set in the evening before, up to twelve hours earlier.
- A message of the player goes without a tap. Nobody is seen typing it, so `typing` in a `[[stage]]` block for the same line is refused.
- The phone never says beforehand that a message waits. Once it has gone, it shows when it was set.
