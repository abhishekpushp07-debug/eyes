= EP 5 | Later | 02 Nov 2031 | Somebody writes once more.
# The epilogue. Lodd writes on three roads and never on the fourth.
% IF KEPT+WROTE | Six names
@ Brae
09:12 Brae: The office has a new letter on the board. With a name this time.
% END
% IF WROTE | Lodd is grateful
@ Lodd
09:20 Lodd: We went to see it on Sunday. She sat in your seat.
? Reply
- [ok] Say: "I think of it too." => A single tick. Nothing more.
- [ok] Say: "Good morning." => A single tick. Nothing more.
% END
% IF KEPT-WROTE+BUS | Lodd knows about the pocket
@ Lodd
09:20 Lodd: You could have told us.
? Reply
- [ok] Say: "I think of it too." => A single tick. Nothing more.
- [ok] Say: "Good morning." => A single tick. Nothing more.
% END
% IF KEPT-WROTE-BUS | Only Fenn is left
@ Fenn
09:31 Fenn: I drive the 12 now. It is not the same people.
? Reply
- [ok] Say: "I think of it too." => A single tick. Nothing more.
- [ok] Say: "Good morning." => A single tick. Nothing more.
% END
% IF -KEPT-WROTE | Only Fenn is left
@ Fenn
09:31 Fenn: I drive the 12 now. It is not the same people.
? Reply
- [ok] Say: "I think of it too." => A single tick. Nothing more.
- [ok] Say: "Good morning." => A single tick. Nothing more.
% END
! 09:40 · Radio · A clear day.
