= EP 2 | After Midnight | 4 Mar 2030 | In the night somebody stands at the open gate.
# PHONE: Kit, from 23:30
@ GROUP · Yard
23:40 Nell: I hear the gate.
23:41 ME: I locked it.
? Reply
- [ok] Who is there? => Nell: "Not me." {CALLED}
- [ok] It is the wind. => Nell: "I hope so." {SLEPT}
23:58 Joe: I am in the yard.
# PHONE: Ash, from 00:10
# AWAY: 23:30 to 00:05
@ GROUP · Yard
23:40 Nell: I hear the gate.
23:41 Kit: I locked it.
% IF CALLED | Kit asked
23:42 Kit: Who is there?
% END
23:58 Joe: I am in the yard.
00:03 ME: So am I.
# AWAY END
@ Joe
00:12 Joe: I left my lamp there.
% IF FOUND+CALLED | the key was found, and Kit asked
? Reply
- [ok] Kit has the key. => Joe: "Then I need no lamp." {TOLD}
- [ok] Go home. => Joe: "Soon." {SENT}
% END
# PHONE: Nell, from 06:30
@ GROUP · Yard
06:31 Joe: The gate is shut.
06:32 ME: Good.
! 06:40 · Kit: I am coming.
