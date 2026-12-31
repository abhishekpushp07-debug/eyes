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
? LIGHT · Which mark in the pad says which parcel it was?
- [ok] A parcel number => Wren: "That is our grey one." {PRESSED}
- [x] A time => Wren: "A time alone could be any parcel."
+ P01 | The shelf slip | It says No 3864.
? LAYERS · What did somebody add to the day list?
- [ok] A line in another ink => Wren: "One more by night? Who wrote that?" {THROUGH}
- [x] A water mark => Wren: "Every sheet from the mill has that."
? FIT · Which piece was torn from the night page?
- [ok] The lower piece => Wren: "It closes. I put the whole page into your files. Read it." {WHOLE}
- [x] The other strip => Wren: "It lies there. It does not close."
% IF WHOLE | The page is one again
+ P02 | The whole night page | The last line reads: taken by hand, half past six.
% END
% IF WHOLE | He has pages that he can show
+ P03 | The night book | No 3864 was handed over at the back door.
22:54 Wren: Show me one page that says how the parcel left us.
? What do you put on the counter?
- [pin P02] The whole night page => Wren: "Taken by hand, half past six. And the pad says 18:30. That is our parcel." {SHOWN}
- [pin P03] The night book => Wren: "Handed over at the back door. Then somebody had the key." {SHOWN}
- [pin P01 x] The shelf slip => Wren: "A number does not carry a parcel."
% END
% IF -WHOLE | Nobody asks for a page that he cannot have
22:54 Wren: The night page is still in two. So no page says when the parcel left us.
% END
22:55 Wren: Two of us have a key to the back door. Marlow and I.
22:55 Wren: The night book has the name. Somebody put a black bar over it.
? BARS · Whose name is under the black bar?
- [ok] Wren => Wren: "Four letters. All right, it was me. I took it by hand." {NAMED}
- [x] Marlow => Wren: "Too long for that bar. But go on."
% IF NAMED | The line is filled in
22:57 Wren: The line by night is mine too. I forgot to sign and was afraid, so I covered my name.
22:57 Wren: There. Now it has a signature. The parcel comes back tomorrow.
% END
% IF -NAMED | The line stays empty
22:57 Wren: We ask again in the morning.
% END
* 22:58 · The counter light goes out.
! 22:58 · Files · The night book is closed.
