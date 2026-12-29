# The second look

`book/second-look.toml` asks whether a beat would be stronger as a film, a room or a camera wall. The studio writes the rows and
you answer. Nothing is bound a second time without a yes here, and a no is never proposed again.

```toml
[[look]]
item = "s1.e3.q2"
answer = "yes"
why = "One sees him come back, it needs no line"
story = "d28c4a5f0e11"
earlier = "[]"
```

| Block | Key | What it means |
|---|---|---|
| `look` | `item` | The beat: question 2 of Episode 3 is `s1.e3.q2`, its fourteenth message `s1.e3.b14`. |
| `look` | `answer` | `yes`, `no` or `later`. Empty as long as you have not decided. |
| `look` | `why` | A few words. A yes and a no need them, a later does not. |
| `look` | `story` | Written by the studio: the story it had read. After a change of the story a yes is asked again. |
| `look` | `earlier` | Written by the studio: what was right before. It stays right, so that no saved game loses its answer. |
