= EP 2 | Tuesday | 04 Mar 2031 | Somebody leaves the group. A guess goes into a drawer.
# A sealed guess that opens on Thursday. Two people leave the group, each on one road.
* 08:30 · You are at the second floor · the lamp in the corridor is off
@ Tarn
08:31 Tarn: Here is the list, as I said.
* Tarn sent a document · the list of keys
+ P05 | List of keys | Key 2 went to Wick in January. Key 3 is with the porter.
@ GROUP · Second Floor
08:35 Wick: I have not had key 2 since the summer. Ask Tarn.
% IF WICK | He named him yesterday
08:36 Wick: And I heard who said my name. Thank you.
* Wick left
% END
% IF -WICK | He named nobody
08:36 Olm: Then the list is wrong. Tarn, I need this group small for a while.
* Olm removed Tarn
% END
@ Olm
08:40 Olm: Do you know yet who it was? Do not tell me. Write it down.
? Put a name in the drawer.
- [ok] Tarn => The drawer closes on it. {SAID_T}
- [ok] Wick => The drawer closes on it. {SAID_W}
- [ok] Somebody else => The drawer closes on it. {SAID_O}
08:44 Olm: Good. We will look at it when it is over.
@ +44 072
08:50 +44 072: You are looking for something blue. So was I.
+ P06 | A strange number | It ends in 072. It knows the colour.
? Reply
- [ok] Say: "Who are you?" => +44 072: "Somebody who had to leave too."
- [ok] Say: "Where is it?" => +44 072: "Closer than you think." {ASKED}
@ Files
* Olm sent a document · the porter's page for Friday
+ P07 | Porter's page | Friday, 18.31: key 3 handed out. No name.
! 08:58 · Bus · Line 7 is on time.
