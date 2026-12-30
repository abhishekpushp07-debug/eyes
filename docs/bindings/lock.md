# A lock that is opened by reasoning: `[[lock]]`

In `eNN.bind.toml`. The question that asks for the code stands in the script and has the tool `unlock`. The code is the target of its right
option, `targets = ['text("1407")']`, and stands nowhere else.

```toml
[[lock]]
id = "glass"
pad = { kind = "digits", length = 4, marks = [0, 1, 4, 7] }
minutes = 6
before = { phone = "found" }
at = "What opens it"
clues = ['message(nell, 10.00, "She moved in")']
```

| Block | Key | What it means |
| --- | --- | --- |
| `lock` | `id` | Its name in this file. |
| `lock` | `pad` | What the player presses. |
| `lock.pad` | `kind` | `digits`, or `pattern` for nine dots, numbered like the keys 1 to 9. |
| `lock.pad` | `length` | How many keys the code has, 4 to 9. The player is not told how many dots a pattern has. |
| `lock.pad` | `marks` | Every key that fingers have marked, a key pressed twice named twice. Left out: clean glass. |
| `lock` | `minutes` | What a wrong code takes from the `minutes` of `[[exam]]`, 1 to 1440. On the player's own phone it takes nothing. |
| `lock` | `before` | What it keeps shut: one of the next three. |
| `lock.before` | `phone` | A phone. Its notices can still be read. |
| `lock.before` | `folder` | A folder of `files.toml`. |
| `lock.before` | `album` | An album of this episode. |
| `lock` | `at` | The question that asks for the code. |
| `lock` | `clues` | Where the player learns the code, as in `targets`. This is for the checks and never reaches the game. |

The lock is shut from the beginning of the episode until that question has its right answer.

- A lock before a phone needs an `[[exam]]` for that phone. Without one the phone would stand open.
- A player needs two clues that he has read before the question, whatever road he took. Marks on the glass are one of them.
- The right answer makes all the marks and no others.
- When a wrong option has a code too, its `[[choice]]` says `resolve = "retry"`. Without it a flag on the right option ends the question
  after one wrong code.
- At most one in five of the codes that fit the marks can be tried before the time is over. Four different marks are 24 codes, so four tries.
- What lies behind the lock is seen nowhere before the question. No earlier question of a tool has all its right answers there.
- A lock that can stay shut (a deadline, or an answer that gives up) needs a flag on its right answer. A question that only things behind it can answer
  stands inside `% IF` with that flag, or has an answer that leads on without them. Else the player would stand there for good, and it is refused.
  Two answers behind two such locks are not enough: he may have left both shut.
- Free are: a question without a tool, because its answers stand there and are pressed; a picture that was also sent to him on this phone, or lies in
  an open album too; and a set, or a ground of a case, that wants only some of its things, when enough of them lie open.
- The player sees the name of a locked folder or album in its list, with a lock and nothing more, as soon as something lies in it. So one thing
  in there comes before the question, by `visibleFrom` of a file or `at` of a photo.
