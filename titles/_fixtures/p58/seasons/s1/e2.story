= EP 2 | The List | 10 May 2031 | Everything that was opened yesterday stands on a list.
# PHONE: Ash, from 09:00
@ Nell
09:00 Nell: The list of bag 4 is here.
% IF OPEN | The phone was opened
09:01 Nell: Kit has read it. He wants to know why you looked at his papers.
? Reply
- [ok] Say: "Because of the van." => Nell: "I will tell him."
- [ok] Say: "It is all on the list." => Nell: "That is what he says too."
% END
% IF -OPEN | The phone stayed shut
09:01 Nell: There is no name on it, only wrong codes or nothing at all.
? Reply
- [ok] Say: "He may have it back." => Nell: "I will tell him."
- [ok] Say: "I needed more time." => Nell: "There is no more."
% END
09:05 Nell: Then we are done with bag 4.
! 09:06 · Chats · Kit is calling
