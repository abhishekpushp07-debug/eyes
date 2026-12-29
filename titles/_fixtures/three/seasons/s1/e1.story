= EP 1 | The Blue Box | 4 Mar 2030 | One key goes round three phones in an hour.
# PHONE: Ash, from 08:55
@ Kit
08:56 Kit: Did you lock the yard?
? Reply
- [ok] Yes. The key is in the blue box. => Kit: "Good." {LOCKED}
- [ok] No. I left it open. => Kit: "Oh." {OPEN}
08:59 Kit: I will look there at nine.
@ GROUP · Yard
# SAME: M0101
09:05 Kit: The gate stands open. Who was here last?
09:06 ME: I was there on Sunday.
09:08 Nell: I was there on Saturday.
+ P01 | Two names | Ash on Sunday, Nell on Saturday.
% IF LOCKED | the player said yes
# PHONE: Kit, from 09:10
@ Ash
09:11 Ash: Look in the blue box.
09:12 ME: It is empty.
% END
@ GROUP · Yard
09:20 Joe: I am at the pond.
# PHONE: Nell, from 09:10, the same morning again
# AWAY: 09:00 to 09:10
@ GROUP · Yard
# SAME: M0101
09:05 Kit: The gate stands open. Who was here last?
09:06 Ash: I was there on Sunday.
09:08 ME: I was there on Saturday.
# AWAY END
@ Joe
09:12 Joe: The key hangs on the fence at the pond.
09:13 ME: Come over and tell Kit.
? FIND · Which message says that the gate was not locked?
- [ok] The question in the group => It came five minutes before you took the phone. {ASKED}
- [x] The words about the pond => They are about the key.
# PHONE: Joe, from 09:30
@ Kit
# SAME: M0102
09:31 ME: This is Joe. The key is on the fence.
09:32 Kit: Thank you.
# PHONE: Kit, from 09:35
# AWAY: 09:30 to 09:34
@ Nell
# SAME: M0102
09:31 Nell: This is Joe. The key is on the fence.
09:32 ME: Thank you.
# AWAY END
? FIND · Which message says where the key is?
- [ok] The words of Joe => You walk to the pond. {FOUND}
- [x] The word of thanks => It is about the words above it.
@ GROUP · Yard
09:50 ME: I have it.
! 09:55 · Joe: Good.
