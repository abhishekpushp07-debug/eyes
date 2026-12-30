= EP 1 | Six Sheets | 28 Feb 2028 | A parcel left the office and nobody signed for it.
* 22:40 · You are at the parcel office · behind the counter
@ Wren
22:41 Wren: The grey parcel is gone. The line for the signature is empty.
22:41 Wren: I put all the paper we have into your files.
? HAND · Did one person write the note on the counter and the note without a name?
- [ok] One person => Wren: "The lean is new. The tails are not." {ONEHAND}
- [x] Two people => Wren: "Then a stranger knew about the list."
? MACHINE · Did one machine type the slip and the claim?
- [ok] Two machines => Wren: "So the claim was not typed here." {TWOTYPED}
- [x] One machine => Wren: "Then it was one of us."
? LIGHT · Which mark in the pad belongs to the grey parcel?
- [ok] A parcel number => Wren: "That is our grey one." {PRESSED}
- [x] A time => Wren: "A time alone could be anything."
+ P01 | The shelf slip | It says No 3864.
? LAYERS · What shows through the day list?
- [ok] A line in another ink => Wren: "One more by night? Who wrote that?" {THROUGH}
- [x] A water mark => Wren: "Every sheet from the mill has that."
? FIT · Which piece was torn from the night page?
- [ok] The lower piece => Wren: "It closes. I put the whole page into your files. Read it." {WHOLE}
- [x] The other strip => Wren: "It lies there. It does not close."
% IF WHOLE | The page is one again
+ P02 | The whole night page | The last line reads: taken by hand, half past six.
% END
? BARS · Whose name is under the black bar?
- [ok] Wren => Wren: "Four letters. All right, it was me." {NAMED}
- [x] Marlow => Wren: "Too long for that bar. But go on."
% IF WHOLE | He has a page that he can show
22:54 Wren: Show me one page that says where the parcel went.
? What do you put on the counter?
- [pin P02] The whole night page => Wren: "I took it by hand. I forgot to sign." {SIGNED}
- [pin P01 x] The shelf slip => Wren: "A number does not carry a parcel."
% END
% IF -WHOLE | Nobody asks for a page that he cannot have
22:54 Wren: The night page is still in two. So no page says where the parcel went.
% END
% IF SIGNED | The line is filled in
22:55 Wren: There. Now it has a signature.
% END
% IF -SIGNED | The line stays empty
22:55 Wren: We ask again in the morning.
% END
* 22:56 · The counter light goes out.
! 22:56 · Files · The night book is closed.
