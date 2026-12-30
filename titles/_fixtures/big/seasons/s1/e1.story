= EP 1 | Stock Day | 3 Mar 2031 | A long day of counting shelves, made up only to be long.
# PHONE: Olin, from 06:00
* 06:00 · You are at the stock room · first van at seven
# THEN: the day runs from van to van
# TICKS: one, then two
* Olin has the phone now.
@ SMS · Dorn
# MEDIA: P0100
06:00 Dorn: [photo] Row 0 from above.
+ P01 | Slip 1 | Stock slip 1 for row 41. Stamped 08.07.
+ P02 | Slip 2 | Stock slip 2 for row 42. Stamped 08.14.
06:01 ME: Shelf 2 has one folded lamp too many.
? Reply
- [ok] "Send row 1." => Dorn: "Written down as 1." {Q01A}
- [ok] "Keep row 1." => Dorn: "Written down as 1." {Q01B}
06:01 ME: Count row 3 again, the label is grey. I am at the back.
% IF Q01A | Case 1
06:01 Dorn: Shelf 4 has one grey ladder too many.
% END
06:01 ME: Count row 5 again, the folder is small.
% IF -Q01B | Case 2
06:01 ME: Number 6, loose roll, checked twice and written down. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q01A | Case 3
06:01 ME: Count row 7 again, the tray is empty. Leave it there until the van comes.
% END
% IF -Q01B | Case 4
06:01 Dorn: Did you move the scale from row 8?
% END
@ SMS · Dorn
% IF Q01A | Case 5
* Case 5 · the printer is heard
% END
06:04 ME: Did you move the roll from row 9?
06:08 Dorn: Shelf 10 has one heavy ladder too many. Nobody has signed for it since the morning, so write the time next to it.
? Who signs list 2?
- [ok] The morning shift => Dorn: "Written down as 2." {Q02A}
- [ok] The evening shift => Dorn: "Written down as 2." · A minute later: "Fine." {Q02B}
- [ok] Nobody => The list stays on the desk. {Q02C}
06:11 Dorn: The dusty box is on shelf 11.
% IF -Q02A | Case 6
06:11 ME: Shelf 12 has one grey crate too many.
% END
% IF Q02B+Q01B | Case 7
06:11 ME: The heavy lamp is on shelf 13.
% END
% IF Q02C-Q01B | Case 8
06:11 Dorn: Did you move the box from row 14? I am at the back.
% END
06:11 Dorn: Row 15 is done.
% IF Q02B | Case 9
06:11 ME: Number 16, grey folder, checked twice and written down. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF -Q02C | Case 10
06:11 Dorn: The folded tray is on shelf 17. Leave it there until the van comes.
06:11 ME: The loose roll is on shelf 18.
% END
@ SMS · Dorn
# HINT 1: Read the stamp.
# HINT 2: It is at the end of the slip.
? CLOCK · When was list 3 stamped?
- [x] 08.41 => That is the next van.
- [ok] 08.21 => The stamp fits. {Q03A}
% IF Q03A+Q02C | Case 11
06:11 Dorn: The folded folder is on shelf 19.
% END
06:11 ME: Did you move the crate from row 20?
% IF Q03A-Q02C | Case 12
06:11 Dorn: Count row 21 again, the roll is dusty.
% END
% IF Q01A | Case 13
06:11 ME: Number 22, empty bin, checked twice and written down.
% END
% IF -Q01B | Case 14
06:11 Dorn: The grey roll is on shelf 23.
% END
% IF Q02A+Q03A | Case 15
* Case 15 · the fan is heard
% END
06:15 ME: The loose tray is on shelf 24.
06:20 Dorn: The folded roll is on shelf 25. Leave it there until the van comes.
@ Bram
06:20 ME: Count row 26 again, the box is empty. Leave it there until the van comes.
# PHONE: Bram, from 06:20
* Bram has the phone now.
@ Olin
# MEDIA: A0101
06:20 Olin: [voice note, 0.07]
06:20 Olin: "This is number 1, the van is here."
+ P03 | Slip 3 | Stock slip 3 for row 43. Stamped 08.21.
+ P04 | Slip 4 | Stock slip 4 for row 44. Stamped 08.28.
06:20 Olin: Which slip belongs to list 4?
? Show the slip for list 4.
- [pin P04] The newest slip => Olin: "Written down as 4." {Q04A}
- [pin P03 ~] The slip before => Close, but one row off.
- [pin P02 x] An older slip => That one is from another day.
% IF Q04A-Q03A | Case 16
06:20 ME: Number 30, flat roll, checked twice and written down.
% END
06:21 Olin: Did you move the lamp from row 31?
% IF Q02A | Case 17
06:21 ME: Row 32 is done. I am at the back.
% END
% IF -Q02B | Case 18
06:21 Olin: Row 33 is done.
% END
% IF Q02C+Q04A | Case 19
06:21 Olin: Did you move the bin from row 34? Nobody has signed for it since the morning, so write the time next to it.
% END
06:21 Olin: Count row 35 again, the folder is wide.
@ Olin
% IF Q03A-Q04A | Case 20
06:21 ME: Count row 36 again, the ladder is heavy.
06:21 Olin: Shelf 37 has one flat crate too many. Leave it there until the van comes.
% END
# HOW: search "slip"
? FIND · Search for list 5.
- [x] lost 5 => Nothing found.
- [ok] slip 5 => It was in the second crate. {Q05A}
% IF Q04A | Case 21
06:21 Olin: Number 38, heavy tray, checked twice and written down.
% END
06:23 ME: The loose roll is on shelf 39.
% IF -Q01A | Case 22
06:23 Olin: Did you move the scale from row 40? Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q01B+Q04A | Case 23
06:23 Olin: Row 41 is done.
% END
% IF Q02A-Q04A | Case 24
06:23 Olin: Row 42 is done. I am at the back.
% END
% IF Q02B | Case 25
* Case 25 · the door is heard
% END
06:26 Olin: Count row 43 again, the lamp is dusty. Nobody has signed for it since the morning, so write the time next to it.
06:28 Olin: Row 44 is done. Nobody has signed for it since the morning, so write the time next to it.
@ Olin
? DIFF · What moved before list 6?
- [ok] The crate => It stands by the door now. {Q06A}
- [x] The lamp => It has always been there.
06:30 Olin: Row 45 is done.
% IF -Q06A | Case 26
06:30 Olin: Shelf 46 has one flat folder too many. I am at the back.
% END
% IF Q02A+Q06A | Case 27
06:30 Olin: Count row 47 again, the bin is small.
% END
06:33 Olin: Number 48, dusty ladder, checked twice and written down.
% IF Q02B-Q06A | Case 28
06:33 ME: Row 49 is done. I am at the back.
% END
% IF Q02C | Case 29
06:33 Olin: The spare bin is on shelf 50. I am at the back.
% END
% IF -Q03A | Case 30
06:33 ME: Did you move the lamp from row 51? Nobody has signed for it since the morning, so write the time next to it.
06:33 ME: Row 52 is done.
% END
@ Tess
# SAME: M0102
06:34 ME: Number 53, heavy scale, checked twice and written down. Leave it there until the van comes.
# PHONE: Tess, from 06:34
* Tess has the phone now.
@ Bram
# SAME: M0102
06:34 Bram: Number 53, heavy scale, checked twice and written down. Leave it there until the van comes.
@ Nora
# HOW: place a call
* Calling · Nora · ringing
* Voice call ended · Nora · 2 min 05 sec
+ P05 | Slip 5 | Stock slip 5 for row 45. Stamped 08.35.
06:35 ME: The grey label is on shelf 55.
+ P06 | Slip 6 | Stock slip 6 for row 46. Stamped 08.42.
06:35 ME: Count row 56 again, the ladder is spare.
? List 7 is still on the desk.
- [ok] File it => The drawer closes. {Q07A}
- [ok] Leave it => It stays under the lamp. {Q07B}
06:36 Nora: Did you move the bin from row 57? Leave it there until the van comes.
% IF Q07A+Q06A | Case 31
06:36 Nora: Shelf 58 has one spare folder too many. Nobody has signed for it since the morning, so write the time next to it.
% END
06:37 ME: Shelf 59 has one spare tray too many. I am at the back.
% IF Q07B-Q06A | Case 32
06:37 Nora: Row 60 is done.
% END
% IF Q02A | Case 33
06:37 Nora: Row 61 is done. Leave it there until the van comes.
% END
% IF -Q02B | Case 34
06:37 Nora: Count row 62 again, the lamp is grey.
% END
@ Nora
% IF Q02C+Q07B | Case 35
* Case 35 · the fan is heard
% END
06:42 ME: The heavy folder is on shelf 63. I am at the back.
06:46 Nora: Did you move the label from row 64?
06:46 Nora: List 8 was finished before the van came.
? CROSS · Which slip speaks against list 8?
- [ok] Newest slip => Nora: "Written down as 8." {Q08A}
- [x] Slip before => That one agrees.
% IF Q08A-Q07B | Case 36
06:46 Nora: The flat label is on shelf 66.
% END
% IF Q02B | Case 37
06:46 ME: Shelf 67 has one dusty folder too many. I am at the back.
% END
% IF -Q02C | Case 38
06:46 Nora: Count row 68 again, the crate is empty.
% END
06:48 Nora: The grey ladder is on shelf 69.
% IF Q03A+Q08A | Case 39
06:48 Nora: Did you move the box from row 70?
% END
% IF Q04A-Q08A | Case 40
06:48 Nora: Did you move the lamp from row 71?
06:48 Nora: Count row 72 again, the folder is small.
% END
@ Nora
# FUSE: 12
# IF NO ANSWER: 2
? Share list 9 with the office?
- [ok] Allow => The list is shared. {Q09A}
- [ok] Not now => The list stays here. {Q09B}
% IF Q09A | Case 41
06:48 ME: Shelf 73 has one dusty crate too many. Nobody has signed for it since the morning, so write the time next to it.
% END
06:53 Nora: Row 74 is done.
% IF -Q09B | Case 42
06:53 ME: Number 75, heavy lamp, checked twice and written down. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q02B+Q09B | Case 43
06:53 Nora: Count row 76 again, the scale is heavy. Leave it there until the van comes.
% END
% IF Q02C-Q09B | Case 44
06:53 ME: Count row 77 again, the crate is wide.
% END
% IF Q03A | Case 45
* Case 45 · the fan is heard
% END
06:57 Nora: Number 78, folded bin, checked twice and written down. Nobody has signed for it since the morning, so write the time next to it.
07:02 ME: Count row 79 again, the tray is flat.
@ Olin
07:02 ME: Row 80 is done. I am at the back.
# PHONE: Olin, from 07:14
# AWAY: 07:02 to 07:14
@ Nora
07:05 Nora: Row 81 is done.
07:08 Nora: Count row 82 again, the bin is small.
07:11 Nora: The small crate is on shelf 83. Leave it there until the van comes.
07:14 Nora: The spare bin is on shelf 84.
# AWAY END
* Olin has the phone now.
@ Tess
* Missed voice call · Tess · 07.14
07:14 ME: Call me about row 3.
# SEEN: 07:14
+ P07 | Slip 7 | Stock slip 7 for row 47. Stamped 08.49.
+ P08 | Slip 8 | Stock slip 8 for row 48. Stamped 08.56.
07:16 ME: Shelf 86 has one wide box too many. I am at the back.
@ Files
? What about folder 10?
- [ok] Open it => Two pages, both blank. {Q10A} {M+}
- [ok] Close it => The drawer sticks. {Q10B} {M-}
@ Tess
07:18 Tess: Shelf 87 has one grey lamp too many. I am at the back.
% IF -Q04A | Case 46
07:18 Tess: Did you move the lamp from row 88? Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q06A+Q09B | Case 47
07:18 ME: Count row 89 again, the box is dusty.
% END
% IF Q07A-Q09B | Case 48
07:18 Tess: The loose tray is on shelf 90.
% END
% IF Q07B | Case 49
07:18 Tess: Row 91 is done.
% END
@ Tess
% IF -Q08A | Case 50
07:18 Tess: Did you move the label from row 92?
07:18 Tess: Count row 93 again, the lamp is grey.
% END
? Reply
- [ok] "Send row 11." => Tess: "Written down as 11." {Q11A}
- [ok] "Keep row 11." => Tess: "Written down as 11." {Q11B}
% IF Q11A+Q09B | Case 51
07:18 ME: Count row 94 again, the label is grey. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q11B-Q09B | Case 52
07:18 Tess: Shelf 95 has one spare folder too many. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q06A | Case 53
07:18 Tess: Count row 96 again, the bin is dusty.
% END
% IF -Q07A | Case 54
07:18 Tess: Count row 97 again, the scale is dusty. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q07B+Q11B | Case 55
* Case 55 · the bell is heard
% END
07:20 Tess: Number 98, dusty lamp, checked twice and written down.
@ Tess
? Who signs list 12?
- [ok] The morning shift => Tess: "Written down as 12." {Q12A}
- [ok] The evening shift => Tess: "Written down as 12." · A minute later: "Fine." {Q12B}
- [ok] Nobody => The list stays on the desk. {Q12C}
07:24 ME: Row 99 is done.
% IF Q12A-Q11B | Case 56
07:24 Tess: Number 100, dusty lamp, checked twice and written down. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q12B | Case 57
07:24 ME: Shelf 101 has one grey lamp too many.
% END
% IF -Q12C | Case 58
07:24 Tess: Number 102, spare bin, checked twice and written down. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q02C+Q12C | Case 59
07:24 Tess: Number 103, dusty crate, checked twice and written down. I am at the back.
% END
% IF Q03A-Q12C | Case 60
07:24 Tess: Shelf 104 has one heavy roll too many. Leave it there until the van comes.
07:24 ME: Did you move the folder from row 105? Leave it there until the van comes.
% END
@ Bram
# SAME: M0104
07:25 ME: Number 106, small bin, checked twice and written down.
# PHONE: Bram, from 07:25
* Bram has the phone now.
@ Olin
# SAME: M0104
07:25 Olin: Number 106, small bin, checked twice and written down.
@ SMS · Dorn
# DRAFT: D04
* Draft, saved at 07.25 · "Row 4 can wait."
# REAL TIME: from 07:25 to 07:29
+ P09 | Slip 9 | Stock slip 9 for row 49. Stamped 09.03.
07:27 Dorn: Number 108, folded tray, checked twice and written down.
+ P10 | Slip 10 | Stock slip 10 for row 50. Stamped 09.10.
07:31 Dorn: Row 109 is done. I am at the back.
# HINT 1: Read the stamp.
# HINT 2: It is at the end of the slip.
? CLOCK · When was list 13 stamped?
- [x] 09.51 => That is the next van.
- [ok] 09.31 => The stamp fits. {Q13A}
07:31 Dorn: Did you move the roll from row 110?
% IF Q13A | Case 61
07:31 Dorn: Count row 111 again, the crate is wide.
% END
07:32 ME: Did you move the lamp from row 112? Leave it there until the van comes.
% IF -Q02C | Case 62
07:32 Dorn: Number 113, loose scale, checked twice and written down. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q03A+Q13A | Case 63
07:32 Dorn: The empty folder is on shelf 114. Leave it there until the van comes.
% END
% IF Q04A-Q13A | Case 64
07:32 Dorn: Row 115 is done.
% END
@ SMS · Dorn
% IF Q06A | Case 65
* Case 65 · the fan is heard
% END
07:32 Dorn: Did you move the scale from row 116? Leave it there until the van comes.
07:33 Dorn: Row 117 is done. Leave it there until the van comes.
07:33 Dorn: Which slip belongs to list 14?
? Show the slip for list 14.
- [pin P10] The newest slip => Dorn: "Written down as 14." {Q14A}
- [pin P09 ~] The slip before => Close, but one row off.
- [pin P08 x] An older slip => That one is from another day.
% IF -Q14A | Case 66
07:33 ME: Number 119, wide box, checked twice and written down.
% END
% IF Q04A+Q14A | Case 67
07:33 ME: Row 120 is done. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q06A-Q14A | Case 68
07:33 ME: Did you move the crate from row 121?
% END
07:36 Dorn: Did you move the folder from row 122? I am at the back.
% IF Q07A | Case 69
07:36 Dorn: Did you move the ladder from row 123? Leave it there until the van comes.
% END
% IF -Q07B | Case 70
07:36 Dorn: The loose folder is on shelf 124. Leave it there until the van comes.
07:36 Dorn: The wide label is on shelf 125. Leave it there until the van comes.
% END
@ SMS · Dorn
# HOW: film V0101, second 9 to 11
? FIND · Search for list 15.
- [x] lost 15 => Nothing found.
- [ok] slip 15 => It was in the second crate. {Q15A}
% IF Q08A+Q14A | Case 71
07:36 ME: Number 126, empty bin, checked twice and written down. Leave it there until the van comes.
% END
07:41 ME: Did you move the roll from row 127? I am at the back.
% IF Q09A-Q14A | Case 72
07:41 Dorn: Number 128, heavy bin, checked twice and written down.
% END
% IF Q09B | Case 73
07:41 ME: Did you move the ladder from row 129? Nobody has signed for it since the morning, so write the time next to it.
% END
% IF -Q11A | Case 74
07:41 Dorn: Count row 130 again, the box is dusty.
% END
% IF Q11B+Q14A | Case 75
* Case 75 · the bell is heard
% END
07:45 Dorn: Row 131 is done.
07:50 ME: Count row 132 again, the lamp is dusty.
@ Tess
# SAME: M0105
07:51 ME: Count row 133 again, the folder is empty. I am at the back.
# PHONE: Tess, from 07:51
* Tess has the phone now.
@ Bram
# SAME: M0105
07:51 Bram: Count row 133 again, the folder is empty. I am at the back.
@ Dorn
# MEDIA: P0105
07:51 Dorn: [video, 1.24] Row 5 from above.
+ P11 | Slip 11 | Stock slip 11 for row 51. Stamped 09.17.
+ P12 | Slip 12 | Stock slip 12 for row 52. Stamped 09.24.
07:53 ME: The small folder is on shelf 136.
? DIFF · What moved before list 16?
- [ok] The crate => It stands by the door now. {Q16A}
- [x] The lamp => It has always been there.
07:58 ME: The small box is on shelf 137.
% IF Q16A-Q14A | Case 76
07:58 Dorn: Number 138, spare scale, checked twice and written down. Nobody has signed for it since the morning, so write the time next to it.
% END
08:03 ME: Number 139, dusty scale, checked twice and written down. I am at the back.
% IF Q11A | Case 77
08:03 Dorn: Shelf 140 has one grey bin too many.
% END
% IF -Q11B | Case 78
08:03 Dorn: The spare crate is on shelf 141. Leave it there until the van comes.
% END
% IF Q12A+Q16A | Case 79
08:03 ME: Row 142 is done. I am at the back.
% END
@ Dorn
% IF Q12B-Q16A | Case 80
08:03 Dorn: Shelf 143 has one grey lamp too many. I am at the back.
08:03 Dorn: Number 144, heavy crate, checked twice and written down.
% END
? List 17 is still on the desk.
- [ok] File it => The drawer closes. {Q17A}
- [ok] Leave it => It stays under the lamp. {Q17B}
08:08 ME: Number 145, folded ladder, checked twice and written down. I am at the back.
% IF Q17A | Case 81
08:08 Dorn: Did you move the label from row 146? Nobody has signed for it since the morning, so write the time next to it.
% END
% IF -Q17B | Case 82
08:08 Dorn: Did you move the label from row 147?
% END
% IF Q11A+Q17B | Case 83
08:08 ME: Shelf 148 has one wide box too many. I am at the back.
% END
08:11 Dorn: Number 149, small ladder, checked twice and written down.
% IF Q11B-Q17B | Case 84
08:11 ME: Shelf 150 has one flat box too many.
% END
% IF Q12A | Case 85
* Case 85 · the printer is heard
% END
08:16 Dorn: Number 151, spare crate, checked twice and written down. Nobody has signed for it since the morning, so write the time next to it.
@ Dorn
08:16 Dorn: List 18 was finished before the van came.
? CROSS · Which slip speaks against list 18?
- [ok] Newest slip => Dorn: "Written down as 18." {Q18A}
- [x] Slip before => That one agrees.
% IF -Q18A | Case 86
08:16 Dorn: Number 153, grey label, checked twice and written down. I am at the back.
% END
08:16 ME: Number 154, empty roll, checked twice and written down. Leave it there until the van comes.
% IF Q11B+Q18A | Case 87
08:16 Dorn: Row 155 is done. Leave it there until the van comes.
% END
% IF Q12A-Q18A | Case 88
08:16 Dorn: Did you move the lamp from row 156?
% END
% IF Q12B | Case 89
08:16 Dorn: Shelf 157 has one wide bin too many.
% END
% IF -Q12C | Case 90
08:16 ME: Did you move the box from row 158? I am at the back.
08:16 Dorn: The loose tray is on shelf 159.
% END
@ Olin
08:16 ME: Number 160, loose roll, checked twice and written down.
# PHONE: Olin, from 08:28
# AWAY: 08:16 to 08:28
@ Nora
08:19 Nora: Did you move the crate from row 161?
08:22 Nora: Number 162, empty ladder, checked twice and written down. Nobody has signed for it since the morning, so write the time next to it.
08:25 Nora: Shelf 163 has one spare crate too many.
08:28 Nora: Number 164, small tray, checked twice and written down.
# AWAY END
* Olin has the phone now.
@ SMS · Dorn
# MEDIA: A0106
08:28 Dorn: [voice note, 0.07]
08:28 Dorn: "This is number 6, the van is here."
+ P13 | Slip 13 | Stock slip 13 for row 53. Stamped 09.31.
+ P14 | Slip 14 | Stock slip 14 for row 54. Stamped 09.38.
# FUSE: 12
# IF NO ANSWER: 2
? Share list 19 with the office?
- [ok] Allow => The list is shared. {Q19A}
- [ok] Not now => The list stays here. {Q19B}
08:29 ME: Row 167 is done. I am at the back.
% IF Q19A+Q18A | Case 91
08:29 ME: The dusty label is on shelf 168.
% END
% IF Q19B-Q18A | Case 92
08:29 Dorn: Row 169 is done.
% END
% IF Q11B | Case 93
08:29 Dorn: The folded box is on shelf 170. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF -Q12A | Case 94
08:29 Dorn: Row 171 is done. Nobody has signed for it since the morning, so write the time next to it.
% END
@ SMS · Dorn
% IF Q12B+Q19B | Case 95
* Case 95 · the bell is heard
% END
08:34 Dorn: Number 172, spare ladder, checked twice and written down.
@ Files
? What about folder 20?
- [ok] Open it => Two pages, both blank. {Q20A} {M+}
- [ok] Close it => The drawer sticks. {Q20B} {M-}
@ SMS · Dorn
08:35 Dorn: Did you move the box from row 173? Leave it there until the van comes.
% IF Q12C-Q19B | Case 96
08:35 Dorn: Row 174 is done. Leave it there until the van comes.
% END
% IF Q13A | Case 97
08:35 ME: The small bin is on shelf 175. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF -Q14A | Case 98
08:35 ME: Count row 176 again, the ladder is flat.
% END
% IF Q16A+Q19B | Case 99
08:35 Dorn: Row 177 is done. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q17A-Q19B | Case 100
08:35 ME: Shelf 178 has one small roll too many.
08:35 ME: Shelf 179 has one loose tray too many. Leave it there until the van comes.
% END
@ SMS · Dorn
? Reply
- [ok] "Send row 21." => Dorn: "Written down as 21." {Q21A}
- [ok] "Keep row 21." => Dorn: "Written down as 21." {Q21B}
% IF Q21A | Case 101
08:35 Dorn: Number 180, spare bin, checked twice and written down.
% END
% IF -Q21B | Case 102
08:35 Dorn: Number 181, loose folder, checked twice and written down. Leave it there until the van comes.
% END
% IF Q13A+Q21B | Case 103
08:35 Dorn: The spare box is on shelf 182. I am at the back.
% END
% IF Q14A-Q21B | Case 104
08:35 Dorn: Shelf 183 has one empty box too many.
% END
% IF Q16A | Case 105
* Case 105 · the door is heard
% END
08:38 Dorn: Row 184 is done.
08:39 Dorn: Shelf 185 has one spare lamp too many.
@ Bram
# SAME: M0107
08:40 ME: Shelf 186 has one loose ladder too many. Nobody has signed for it since the morning, so write the time next to it.
# PHONE: Bram, from 08:40
* Bram has the phone now.
@ Olin
# SAME: M0107
08:40 Olin: Shelf 186 has one loose ladder too many. Nobody has signed for it since the morning, so write the time next to it.
@ GROUP · Stock Floor
# HOW: place a call
* Calling · Tess · ringing
* Voice call ended · Tess · 7 min 05 sec
+ P15 | Slip 15 | Stock slip 15 for row 55. Stamped 09.45.
08:43 Tess: Number 188, heavy lamp, checked twice and written down.
+ P16 | Slip 16 | Stock slip 16 for row 56. Stamped 09.52.
08:47 Dorn: Shelf 189 has one empty lamp too many.
? Who signs list 22?
- [ok] The morning shift => Nora: "Written down as 22." {Q22A}
- [ok] The evening shift => Olin: "Written down as 22." · A minute later: "Fine." {Q22B}
- [ok] Nobody => The list stays on the desk. {Q22C}
08:51 Dorn: The empty scale is on shelf 190. Leave it there until the van comes.
% IF -Q22A | Case 106
08:51 ME: The grey lamp is on shelf 191. Nobody has signed for it since the morning, so write the time next to it.
% END
08:55 ME: Shelf 192 has one spare label too many.
% IF Q22B+Q21B | Case 107
08:55 ME: Did you move the crate from row 193?
% END
% IF Q22C-Q21B | Case 108
08:55 Dorn: Count row 194 again, the roll is folded. Leave it there until the van comes.
% END
% IF Q12A | Case 109
08:55 Tess: The wide label is on shelf 195.
% END
@ GROUP · Stock Floor
% IF -Q12B | Case 110
08:55 Pell: Did you move the bin from row 196? I am at the back.
08:55 Dorn: Row 197 is done. Nobody has signed for it since the morning, so write the time next to it.
% END
# HINT 1: Read the stamp.
# HINT 2: It is at the end of the slip.
? CLOCK · When was list 23 stamped?
- [x] 11.01 => That is the next van.
- [ok] 10.41 => The stamp fits. {Q23A}
08:55 Nora: The spare crate is on shelf 198.
% IF Q23A+Q22C | Case 111
08:55 Dorn: Shelf 199 has one dusty box too many. I am at the back.
% END
% IF Q12A-Q23A | Case 112
08:55 ME: The wide bin is on shelf 200.
% END
% IF Q12B | Case 113
08:55 ME: Count row 201 again, the box is heavy. Nobody has signed for it since the morning, so write the time next to it.
% END
09:00 ME: Shelf 202 has one flat crate too many. Nobody has signed for it since the morning, so write the time next to it.
% IF -Q12C | Case 114
09:00 ME: Shelf 203 has one grey tray too many.
% END
% IF Q13A+Q23A | Case 115
* Case 115 · the bell is heard
% END
09:04 ME: Did you move the roll from row 204?
@ GROUP · Stock Floor
09:04 Olin: Which slip belongs to list 24?
? Show the slip for list 24.
- [pin P16] The newest slip => Nora: "Written down as 24." {Q24A}
- [pin P15 ~] The slip before => Close, but one row off.
- [pin P14 x] An older slip => That one is from another day.
% IF Q24A-Q23A | Case 116
09:04 Tess: Row 206 is done. I am at the back.
% END
09:06 Pell: Row 207 is done.
% IF Q12C | Case 117
09:06 Nora: Number 208, wide lamp, checked twice and written down.
% END
% IF -Q13A | Case 118
09:06 Dorn: Row 209 is done.
% END
% IF Q14A+Q24A | Case 119
09:06 Nora: Row 210 is done. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q16A-Q24A | Case 120
09:06 Tess: The spare box is on shelf 211. Leave it there until the van comes.
09:06 ME: Count row 212 again, the scale is loose. Nobody has signed for it since the morning, so write the time next to it.
% END
@ Tess
# SAME: M0108
09:07 ME: Count row 213 again, the lamp is heavy. Leave it there until the van comes.
# PHONE: Tess, from 09:07
* Tess has the phone now.
@ Bram
# SAME: M0108
09:07 Bram: Count row 213 again, the lamp is heavy. Leave it there until the van comes.
@ SMS · Dorn
* Missed voice call · Dorn · 09.07
09:07 ME: Call me about row 8.
# SEEN: 09:07
+ P17 | Slip 17 | Stock slip 17 for row 57. Stamped 09.59.
+ P18 | Slip 18 | Stock slip 18 for row 58. Stamped 10.06.
09:09 Dorn: The heavy box is on shelf 216.
# HOW: object O0101
? FIND · Search for list 25.
- [x] lost 25 => Nothing found.
- [ok] slip 25 => It was in the second crate. {Q25A}
09:11 Dorn: Row 217 is done.
% IF Q17A | Case 121
09:11 Dorn: Did you move the bin from row 218?
% END
09:14 Dorn: Did you move the box from row 219? I am at the back.
% IF -Q17B | Case 122
09:14 Dorn: Shelf 220 has one small scale too many.
% END
% IF Q18A+Q24A | Case 123
09:14 Dorn: The grey roll is on shelf 221. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q19A-Q24A | Case 124
09:14 ME: Number 222, grey lamp, checked twice and written down.
% END
@ SMS · Dorn
% IF Q19B | Case 125
* Case 125 · the bell is heard
% END
09:14 ME: Did you move the crate from row 223? Nobody has signed for it since the morning, so write the time next to it.
09:14 ME: Did you move the box from row 224?
? DIFF · What moved before list 26?
- [ok] The crate => It stands by the door now. {Q26A}
- [x] The lamp => It has always been there.
09:15 Dorn: Number 225, flat bin, checked twice and written down.
% IF -Q26A | Case 126
09:15 ME: Count row 226 again, the tray is folded. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q19A+Q26A | Case 127
09:15 Dorn: The spare box is on shelf 227. Leave it there until the van comes.
% END
% IF Q19B-Q26A | Case 128
09:15 Dorn: The spare label is on shelf 228.
% END
09:18 ME: The dusty ladder is on shelf 229. Leave it there until the van comes.
% IF Q21A | Case 129
09:18 ME: Count row 230 again, the label is heavy.
% END
% IF -Q21B | Case 130
09:18 Dorn: Count row 231 again, the crate is dusty. I am at the back.
09:18 Dorn: Row 232 is done.
% END
@ SMS · Dorn
? List 27 is still on the desk.
- [ok] File it => The drawer closes. {Q27A}
- [ok] Leave it => It stays under the lamp. {Q27B}
% IF Q27A+Q26A | Case 131
09:18 Dorn: Shelf 233 has one spare ladder too many.
% END
09:22 Dorn: Row 234 is done.
% IF Q27B-Q26A | Case 132
09:22 Dorn: Number 235, heavy label, checked twice and written down. I am at the back.
% END
% IF Q19A | Case 133
09:22 ME: Shelf 236 has one folded lamp too many. I am at the back.
% END
% IF -Q19B | Case 134
09:22 Dorn: Did you move the lamp from row 237?
% END
% IF Q21A+Q27B | Case 135
* Case 135 · the door is heard
% END
09:22 Dorn: The wide bin is on shelf 238.
09:27 ME: Shelf 239 has one heavy label too many. Nobody has signed for it since the morning, so write the time next to it.
@ Olin
09:27 ME: Number 240, small bin, checked twice and written down.
# PHONE: Olin, from 09:39
# AWAY: 09:27 to 09:39
@ Nora
09:30 Nora: Row 241 is done. I am at the back.
09:33 Nora: The grey scale is on shelf 242. I am at the back.
09:36 Nora: Shelf 243 has one wide lamp too many.
09:39 Nora: Did you move the bin from row 244? Leave it there until the van comes.
# AWAY END
* Olin has the phone now.
@ Tess
# DRAFT: D09
* Draft, saved at 09.39 · "Row 9 can wait."
# REAL TIME: from 09:39 to 09:43
+ P19 | Slip 19 | Stock slip 19 for row 59. Stamped 10.13.
09:40 Tess: Shelf 245 has one small scale too many. I am at the back.
+ P20 | Slip 20 | Stock slip 20 for row 60. Stamped 10.20.
09:45 Tess: Number 246, folded label, checked twice and written down. Leave it there until the van comes.
09:45 Tess: List 28 was finished before the van came.
? CROSS · Which slip speaks against list 28?
- [ok] Newest slip => Tess: "Written down as 28." {Q28A}
- [x] Slip before => That one agrees.
% IF Q28A-Q27B | Case 136
09:45 Tess: Shelf 248 has one dusty bin too many.
% END
% IF Q19B | Case 137
09:45 Tess: Did you move the folder from row 249?
% END
% IF -Q21A | Case 138
09:45 ME: Row 250 is done.
% END
% IF Q21B+Q28A | Case 139
09:45 Tess: The wide folder is on shelf 251.
% END
@ Tess
% IF Q22A-Q28A | Case 140
09:45 Tess: The empty folder is on shelf 252. Leave it there until the van comes.
09:45 Tess: Number 253, empty roll, checked twice and written down.
% END
# FUSE: 12
# IF NO ANSWER: 2
? Share list 29 with the office?
- [ok] Allow => The list is shared. {Q29A}
- [ok] Not now => The list stays here. {Q29B}
% IF Q29A | Case 141
09:45 ME: Row 254 is done.
% END
% IF -Q29B | Case 142
09:45 Tess: Did you move the label from row 255?
% END
% IF Q19B+Q29B | Case 143
09:45 Tess: Count row 256 again, the roll is dusty. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q21A-Q29B | Case 144
09:45 ME: The loose ladder is on shelf 257. Leave it there until the van comes.
% END
% IF Q21B | Case 145
* Case 145 · the printer is heard
% END
09:48 ME: Row 258 is done.
@ Tess
@ Files
? What about folder 30?
- [ok] Open it => Two pages, both blank. {Q30A} {M+}
- [ok] Close it => The drawer sticks. {Q30B} {M-}
@ Tess
09:51 Tess: Row 259 is done.
% IF -Q22A | Case 146
09:51 Tess: Shelf 260 has one loose folder too many. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q22B+Q29B | Case 147
09:51 ME: Count row 261 again, the bin is grey.
% END
% IF Q22C-Q29B | Case 148
09:51 Tess: Number 262, folded scale, checked twice and written down. I am at the back.
% END
% IF Q23A | Case 149
09:51 Tess: The heavy folder is on shelf 263. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF -Q24A | Case 150
09:51 Tess: Shelf 264 has one dusty folder too many. Leave it there until the van comes.
09:51 Tess: Number 265, spare bin, checked twice and written down.
% END
@ Bram
# SAME: M0110
09:52 ME: Row 266 is done.
# PHONE: Bram, from 09:52
* Bram has the phone now.
@ Olin
# SAME: M0110
09:52 Olin: Row 266 is done.
@ SMS · Dorn
# MEDIA: P0110
09:52 Dorn: [photo] Row 10 from above.
+ P21 | Slip 21 | Stock slip 21 for row 61. Stamped 10.27.
+ P22 | Slip 22 | Stock slip 22 for row 62. Stamped 10.34.
09:57 Dorn: The dusty crate is on shelf 269. Nobody has signed for it since the morning, so write the time next to it.
? Reply
- [ok] "Send row 31." => Dorn: "Written down as 31." {Q31A}
- [ok] "Keep row 31." => Dorn: "Written down as 31." {Q31B}
09:57 ME: Did you move the crate from row 270?
% IF Q31A+Q29B | Case 151
09:57 ME: Did you move the box from row 271? I am at the back.
% END
10:00 Dorn: Shelf 272 has one dusty roll too many.
% IF Q31B-Q29B | Case 152
10:00 Dorn: Did you move the ladder from row 273? Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q22B | Case 153
10:00 Dorn: Number 274, loose lamp, checked twice and written down. I am at the back.
% END
% IF -Q22C | Case 154
10:00 ME: Row 275 is done. Leave it there until the van comes.
% END
@ SMS · Dorn
% IF Q23A+Q31B | Case 155
* Case 155 · the fan is heard
% END
10:00 Dorn: Number 276, flat tray, checked twice and written down. Leave it there until the van comes.
10:03 Dorn: Row 277 is done.
? Who signs list 32?
- [ok] The morning shift => Dorn: "Written down as 32." {Q32A}
- [ok] The evening shift => Dorn: "Written down as 32." · A minute later: "Fine." {Q32B}
- [ok] Nobody => The list stays on the desk. {Q32C}
10:07 Dorn: Number 278, dusty tray, checked twice and written down.
% IF Q32A-Q31B | Case 156
10:07 Dorn: Shelf 279 has one loose crate too many. I am at the back.
% END
% IF Q32B | Case 157
10:07 Dorn: The wide bin is on shelf 280. I am at the back.
% END
% IF -Q32C | Case 158
10:07 Dorn: Shelf 281 has one heavy crate too many.
% END
10:10 Dorn: Did you move the bin from row 282?
% IF Q21A+Q32C | Case 159
10:10 Dorn: Did you move the folder from row 283? I am at the back.
% END
% IF Q21B-Q32C | Case 160
10:10 Dorn: Number 284, empty scale, checked twice and written down. Leave it there until the van comes.
10:10 Dorn: Number 285, wide roll, checked twice and written down.
% END
@ SMS · Dorn
# HINT 1: Read the stamp.
# HINT 2: It is at the end of the slip.
? CLOCK · When was list 33 stamped?
- [x] 12.11 => That is the next van.
- [ok] 11.51 => The stamp fits. {Q33A}
% IF Q33A | Case 161
10:10 Dorn: The wide lamp is on shelf 286. Nobody has signed for it since the morning, so write the time next to it.
% END
10:13 ME: Did you move the label from row 287?
% IF -Q21A | Case 162
10:13 ME: Count row 288 again, the lamp is grey.
% END
% IF Q21B+Q33A | Case 163
10:13 Dorn: The flat crate is on shelf 289. I am at the back.
% END
% IF Q22A-Q33A | Case 164
10:13 Dorn: Number 290, folded label, checked twice and written down. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q22B | Case 165
* Case 165 · the printer is heard
% END
10:15 Dorn: The grey box is on shelf 291.
10:17 Dorn: Did you move the box from row 292? Leave it there until the van comes.
@ Tess
# SAME: M0111
10:18 ME: Row 293 is done. Nobody has signed for it since the morning, so write the time next to it.
# PHONE: Tess, from 10:18
* Tess has the phone now.
@ Bram
# SAME: M0111
10:18 Bram: Row 293 is done. Nobody has signed for it since the morning, so write the time next to it.
@ Olin
# MEDIA: A0111
10:18 Olin: [voice note, 0.07]
10:18 Olin: "This is number 11, the van is here."
+ P23 | Slip 23 | Stock slip 23 for row 63. Stamped 10.41.
+ P24 | Slip 24 | Stock slip 24 for row 64. Stamped 10.48.
10:18 Olin: Which slip belongs to list 34?
? Show the slip for list 34.
- [pin P24] The newest slip => Olin: "Written down as 34." {Q34A}
- [pin P23 ~] The slip before => Close, but one row off.
- [pin P22 x] An older slip => That one is from another day.
% IF -Q34A | Case 166
10:18 Olin: Row 298 is done.
% END
10:20 Olin: Did you move the tray from row 299?
% IF Q22A+Q34A | Case 167
10:20 Olin: Did you move the label from row 300? Leave it there until the van comes.
% END
% IF Q22B-Q34A | Case 168
10:20 Olin: Did you move the folder from row 301?
% END
% IF Q22C | Case 169
10:20 ME: Count row 302 again, the lamp is small. Nobody has signed for it since the morning, so write the time next to it.
% END
@ Olin
% IF -Q23A | Case 170
10:20 Olin: Number 303, small roll, checked twice and written down. I am at the back.
10:20 Olin: Did you move the roll from row 304? Nobody has signed for it since the morning, so write the time next to it.
% END
# HOW: search "slip" in P0101, finds 2
? FIND · Search for list 35.
- [x] lost 35 => Nothing found.
- [ok] slip 35 => It was in the second crate. {Q35A}
10:25 Olin: Row 305 is done.
% IF Q24A+Q34A | Case 171
10:25 Olin: Shelf 306 has one folded bin too many.
% END
% IF Q26A-Q34A | Case 172
10:25 Olin: Count row 307 again, the ladder is dusty. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q27A | Case 173
10:25 ME: Shelf 308 has one spare box too many. I am at the back.
% END
10:28 Olin: Count row 309 again, the crate is wide. I am at the back.
% IF -Q27B | Case 174
10:28 ME: Count row 310 again, the tray is empty.
% END
% IF Q28A+Q34A | Case 175
* Case 175 · the printer is heard
% END
10:29 ME: Shelf 311 has one wide bin too many.
@ Olin
? DIFF · What moved before list 36?
- [ok] The crate => It stands by the door now. {Q36A}
- [x] The lamp => It has always been there.
10:33 ME: Row 312 is done. Leave it there until the van comes.
% IF Q36A-Q34A | Case 176
10:33 ME: Row 313 is done.
% END
10:33 Olin: Count row 314 again, the scale is empty. I am at the back.
% IF Q27B | Case 177
10:33 ME: Row 315 is done.
% END
% IF -Q28A | Case 178
10:33 Olin: Did you move the roll from row 316? Leave it there until the van comes.
% END
% IF Q29A+Q36A | Case 179
10:33 Olin: The small label is on shelf 317. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q29B-Q36A | Case 180
10:33 ME: The grey crate is on shelf 318. Nobody has signed for it since the morning, so write the time next to it.
10:33 Olin: Shelf 319 has one dusty crate too many. Leave it there until the van comes.
% END
@ Olin
10:33 ME: The grey folder is on shelf 320.
# PHONE: Olin, from 10:45
# AWAY: 10:33 to 10:45
@ Nora
10:36 Nora: Shelf 321 has one folded scale too many.
10:39 Nora: The loose bin is on shelf 322.
10:42 Nora: Count row 323 again, the tray is spare. I am at the back.
10:45 Nora: Count row 324 again, the scale is small.
# AWAY END
* Olin has the phone now.
@ Bram
# HOW: place a call
* Calling · Bram · ringing
* Voice call ended · Bram · 12 min 05 sec
+ P25 | Slip 25 | Stock slip 25 for row 65. Stamped 10.55.
10:46 ME: Did you move the label from row 325?
+ P26 | Slip 26 | Stock slip 26 for row 66. Stamped 11.02.
10:49 Bram: Shelf 326 has one empty label too many. Leave it there until the van comes.
? List 37 is still on the desk.
- [ok] File it => The drawer closes. {Q37A}
- [ok] Leave it => It stays under the lamp. {Q37B}
10:53 Bram: Row 327 is done.
% IF Q37A | Case 181
10:53 ME: Did you move the box from row 328?
% END
% IF -Q37B | Case 182
10:53 Bram: Did you move the scale from row 329? Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q27B+Q37B | Case 183
10:53 Bram: Row 330 is done.
% END
% IF Q28A-Q37B | Case 184
10:53 Bram: Did you move the roll from row 331?
% END
@ Bram
% IF Q29A | Case 185
* Case 185 · the bell is heard
% END
10:53 ME: The spare box is on shelf 332. Leave it there until the van comes.
10:53 Bram: List 38 was finished before the van came.
? CROSS · Which slip speaks against list 38?
- [ok] Newest slip => Bram: "Written down as 38." {Q38A}
- [x] Slip before => That one agrees.
% IF -Q38A | Case 186
10:53 Bram: Shelf 334 has one wide bin too many. Leave it there until the van comes.
% END
10:53 Bram: Shelf 335 has one spare roll too many. Leave it there until the van comes.
% IF Q28A+Q38A | Case 187
10:53 Bram: Count row 336 again, the bin is loose.
% END
% IF Q29A-Q38A | Case 188
10:53 Bram: Row 337 is done.
% END
% IF Q29B | Case 189
10:53 Bram: Count row 338 again, the lamp is flat.
% END
% IF -Q31A | Case 190
10:53 Bram: Number 339, empty label, checked twice and written down.
10:53 Bram: The spare bin is on shelf 340. Nobody has signed for it since the morning, so write the time next to it.
% END
@ Bram
# FUSE: 12
# IF NO ANSWER: 2
? Share list 39 with the office?
- [ok] Allow => The list is shared. {Q39A}
- [ok] Not now => The list stays here. {Q39B}
% IF Q39A+Q38A | Case 191
10:53 ME: Count row 341 again, the tray is loose. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q39B-Q38A | Case 192
10:53 Bram: The folded ladder is on shelf 342.
% END
% IF Q28A | Case 193
10:53 Bram: Did you move the roll from row 343? I am at the back.
% END
% IF -Q29A | Case 194
10:53 Bram: The wide roll is on shelf 344.
% END
10:58 Bram: Row 345 is done. Nobody has signed for it since the morning, so write the time next to it.
@ Bram
# SAME: M0113
10:59 ME: Number 346, folded ladder, checked twice and written down. I am at the back.
# PHONE: Bram, from 10:59
* Bram has the phone now.
@ Olin
# SAME: M0113
10:59 Olin: Number 346, folded ladder, checked twice and written down. I am at the back.
@ Pell
* Missed voice call · Pell · 10.59
10:59 ME: Call me about row 13.
# SEEN: 10:59
+ P27 | Slip 27 | Stock slip 27 for row 67. Stamped 11.09.
+ P28 | Slip 28 | Stock slip 28 for row 68. Stamped 11.16.
11:04 Pell: The empty box is on shelf 349. I am at the back.
@ Files
? What about folder 40?
- [ok] Open it => Two pages, both blank. {Q40A} {M+}
- [ok] Close it => The drawer sticks. {Q40B} {M-}
@ Pell
11:04 Pell: Row 350 is done. I am at the back.
% IF Q29B+Q39B | Case 195
* Case 195 · the bell is heard
% END
11:06 ME: The small ladder is on shelf 351.
11:11 ME: Did you move the folder from row 352?
% IF Q31A-Q39B | Case 196
11:11 Pell: Number 353, dusty label, checked twice and written down. Leave it there until the van comes.
% END
% IF Q31B | Case 197
11:11 Pell: Shelf 354 has one loose label too many.
% END
% IF -Q32A | Case 198
11:11 ME: Shelf 355 has one loose label too many.
% END
11:14 ME: Did you move the box from row 356?
@ Pell
% IF Q32B+Q39B | Case 199
11:14 Pell: The loose lamp is on shelf 357.
% END
? Reply
- [ok] "Send row 41." => Pell: "Written down as 41." {Q41A}
- [ok] "Keep row 41." => Pell: "Written down as 41." {Q41B}
11:18 ME: Row 358 is done. I am at the back.
% IF Q41A-Q39B | Case 200
11:18 Pell: Shelf 359 has one folded crate too many. Leave it there until the van comes.
11:18 ME: Did you move the box from row 360?
% END
% IF Q41B | Case 201
11:18 Pell: Did you move the scale from row 361?
% END
% IF -Q31A | Case 202
11:18 Pell: Count row 362 again, the bin is heavy. Leave it there until the van comes.
% END
% IF Q31B+Q41B | Case 203
11:18 Pell: Number 363, empty ladder, checked twice and written down. I am at the back.
% END
11:21 Pell: Row 364 is done. I am at the back.
% IF Q32A-Q41B | Case 204
11:21 Pell: Shelf 365 has one grey label too many.
% END
@ Pell
? Who signs list 42?
- [ok] The morning shift => Pell: "Written down as 42." {Q42A}
- [ok] The evening shift => Pell: "Written down as 42." · A minute later: "Fine." {Q42B}
- [ok] Nobody => The list stays on the desk. {Q42C}
11:22 Pell: Count row 366 again, the tray is loose.
% IF Q42A | Case 205
* Case 205 · the printer is heard
% END
11:24 ME: Shelf 367 has one small ladder too many. I am at the back.
11:27 ME: The folded box is on shelf 368. Nobody has signed for it since the morning, so write the time next to it.
% IF -Q42B | Case 206
11:27 Pell: Shelf 369 has one empty tray too many. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q42C+Q41B | Case 207
11:27 Pell: Number 370, dusty folder, checked twice and written down. Leave it there until the van comes.
% END
% IF Q28A-Q42C | Case 208
11:27 Pell: Shelf 371 has one loose box too many.
% END
11:28 ME: Did you move the roll from row 372?
@ Tess
11:28 ME: Count row 373 again, the folder is grey.
# PHONE: Tess, from 11:28
* Tess has the phone now.
@ GROUP · Stock Floor
# DRAFT: D14
* Draft, saved at 11.28 · "Row 14 can wait."
# REAL TIME: from 11:28 to 11:32
+ P29 | Slip 29 | Stock slip 29 for row 69. Stamped 11.23.
11:29 ME: Count row 374 again, the ladder is flat. Leave it there until the van comes.
+ P30 | Slip 30 | Stock slip 30 for row 70. Stamped 11.30.
11:31 ME: Row 375 is done.
# HINT 1: Read the stamp.
# HINT 2: It is at the end of the slip.
? CLOCK · When was list 43 stamped?
- [x] 13.21 => That is the next van.
- [ok] 13.01 => The stamp fits. {Q43A}
11:31 ME: Row 376 is done.
11:34 ME: Row 377 is done.
% IF Q43A | Case 209
11:34 Dorn: Shelf 378 has one flat crate too many. Leave it there until the van comes.
% END
% IF -Q27B | Case 210
11:34 Dorn: Count row 379 again, the roll is flat. Leave it there until the van comes.
11:34 Pell: Row 380 is done.
% END
% IF Q28A+Q43A | Case 211
11:34 Bram: The loose folder is on shelf 381.
% END
% IF Q29A-Q43A | Case 212
11:34 Dorn: Number 382, small ladder, checked twice and written down.
% END
@ GROUP · Stock Floor
% IF Q29B | Case 213
11:34 Pell: Shelf 383 has one dusty label too many. Nobody has signed for it since the morning, so write the time next to it.
% END
11:34 Olin: Which slip belongs to list 44?
? Show the slip for list 44.
- [pin P30] The newest slip => Pell: "Written down as 44." {Q44A}
- [pin P29 ~] The slip before => Close, but one row off.
- [pin P28 x] An older slip => That one is from another day.
11:35 Nora: The flat label is on shelf 385. Nobody has signed for it since the morning, so write the time next to it.
% IF -Q44A | Case 214
11:35 Bram: Did you move the folder from row 386? Leave it there until the van comes.
% END
% IF Q29A+Q44A | Case 215
* Case 215 · the bell is heard
% END
11:40 Pell: The wide scale is on shelf 387. I am at the back.
11:42 ME: Shelf 388 has one dusty roll too many.
% IF Q29B-Q44A | Case 216
11:42 ME: Count row 389 again, the folder is grey. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q31A | Case 217
11:42 Nora: The flat scale is on shelf 390.
% END
% IF -Q31B | Case 218
11:42 ME: Count row 391 again, the roll is grey.
% END
11:44 Dorn: Count row 392 again, the crate is small. Nobody has signed for it since the morning, so write the time next to it.
@ GROUP · Stock Floor
# HOW: phone or face
? FIND · Search for list 45.
- [x] lost 45 => Nothing found.
- [ok] slip 45 => It was in the second crate. {Q45A}
11:47 Pell: Number 393, wide box, checked twice and written down.
% IF Q32A+Q44A | Case 219
11:47 ME: Count row 394 again, the ladder is grey.
% END
% IF Q32B-Q44A | Case 220
11:47 Pell: Row 395 is done. I am at the back.
11:47 ME: The grey crate is on shelf 396. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF Q32C | Case 221
11:47 ME: The heavy lamp is on shelf 397. Nobody has signed for it since the morning, so write the time next to it.
% END
% IF -Q33A | Case 222
11:47 ME: Number 398, small crate, checked twice and written down. Leave it there until the van comes.
% END
11:48 ME: Row 399 is done. I am at the back.
@ Olin
11:48 ME: Number 400, dusty scale, checked twice and written down. Leave it there until the van comes.
# MEANT: the label is from another year
* The label on the drawer says Friday, 3 March 2031.
# LOCKED: G0101, opens in chapter 2
* The last drawer is locked.
! 11:53 · Stock Floor · The shelves are counted.
