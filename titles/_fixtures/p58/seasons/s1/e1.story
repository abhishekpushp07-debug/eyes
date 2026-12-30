= EP 1 | Bag Four | 9 May 2031 | A phone in a bag, and a quarter of an hour for it.
# Fixture of Phase 58. A picture that says when it was made, a phone in a bag, two locks, and less time than things to look at.
# PHONE: Ash, from 10:00
@ Nell
10:00 Nell: Kit writes that he is at the north gate.
10:01 Nell: This is from just now, he says. [photo]
? FIND · When was this picture made?
- [ok] Two hours ago => Nell: "Then nobody knows where he was at ten."
- [x] Just now => Nell: "Look at what the file says, not at what he says."
10:04 Nell: His phone is in bag 4, and the desk gives it to you for sixteen minutes.
10:05 Nell: He moved into the yard house on the fourteenth of July. He talks of that day more than of his birthday.
# PHONE: Desk, from 10:10
? UNLOCK · What opens the phone?
- [ok] The day he moved in => The screen lights up. {OPEN}
- [x] Four times the same key => The phone shakes.
- [x] Put it back in the bag => The bag is closed.
% IF OPEN | The phone is open
@ Rosa
01 May 2031 Rosa: I painted a letter on the shed, so that you find it in the dark. [photo]
02 May 2031 Kit: And if I lock the folder about the shed?
02 May 2031 Rosa: Then draw what stands on the door. You forget every number.
08 May 2031 Rosa: The van is yours tomorrow morning.
@ Lorne
07 May 2031 Lorne: You owe me two bags of soil.
08 May 2031 Kit: On Friday.
@ GROUP · Garden Beds
05 May 2031 Lorne: Bed 6 is free again.
06 May 2031 Rosa: Then I take it.
@ Nell
08 May 2031 Nell: Where will you be tomorrow at eight?
08 May 2031 Kit: At the north gate, as always.
@ SMS · Depot
09 May 2031 Depot: Your van is back. Thank you.
@ ARCHIVE · Garden Beds, last year
@ Files
? FIND · Where was the van at eight?
- [ok] In the yard => So it never went to the north gate. {YARD}
- [x] On the road => That is a later line.
- [x] Leave the papers => The desk holds out a hand for the phone. {LATE}
% END
% IF OPEN-LATE | There is time for the folder
? UNLOCK · What opens the folder?
- [ok] The letter on the shed => The folder opens. {SHED}
- [x] The first letter of his name => The dots turn red.
- [x] Leave the folder => The desk holds out a hand for the phone.
% END
% IF SHED | The folder is open
? FIND · Who else has a key?
- [ok] Lorne has the second one => So two people could take the van.
- [x] Nobody => There are three lines on that page.
- [x] Leave the folder => The desk holds out a hand for the phone.
% END
# PHONE: Ash, from 10:30
@ Nell
10:30 Nell: Time is over. The bag goes back.
% IF YARD | He knows where the van was
10:31 ME: The van stood in the yard at eight.
% END
% IF -YARD | He does not know it
10:31 ME: I cannot say where the van was.
% END
10:33 Nell: Whatever you opened stands on the list of the bag, with its minute.
! 10:40 · Messages · The van is free from noon.
