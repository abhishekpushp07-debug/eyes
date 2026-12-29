= EP 3 | Wednesday | 05 Mar 2031 | Three grounds, and a sentence that nobody judges.
# A case on three grounds with alternatives, and a sealed case with a chosen sentence.
* 08:30 · You are at the second floor · somebody has oiled the lock
+ P08 | Oil on the lock | Fresh. It smells of the workshop.
@ GROUP · Second Floor
% IF WICK | Wick is gone from the group
08:31 Tarn: It is quiet here without Wick.
08:32 Olm: He still owes us the copy.
% END
% IF -WICK | Tarn is gone from the group
08:31 Wick: I found the copy, as I said. It was under my desk.
* Wick sent a document · the copy of the blue folder
% END
@ Tarn
08:36 Tarn: The porter gave key 3 to somebody who smelled of oil. That is all he remembers.
+ P09 | What the porter said | Key 3 went to somebody who smelled of oil.
@ Files
* Tarn sent a document · the workshop's day sheet
+ P10 | Day sheet | Friday. S. on the late shift until 18.45.
@ Olm
08:45 Olm: Give me the whole of it. How did he get in, when, and why him?
? CASE · Who had key 3?
- [ok] The one from the workshop => Olm: "S. I know who that is." {SHOP}
- [x] Nothing about the key => Olm: "Start with the door. How did he get in?"
- [x] Nothing about the hour => Olm: "When? I need the hour."
- [x] Nothing that points at him => Olm: "That could be anybody."
08:50 Olm: One more, and I will not say what I think of it.
? CASE · Say it once, for the drawer.
- [ok] He took it for himself => Olm puts it in the drawer. {FOR_SELF}
- [ok] He took it for somebody => Olm puts it in the drawer. {FOR_OTHER}
08:55 Olm: Tomorrow, then.
! 08:59 · Bus · No bus on line 7 tomorrow.
