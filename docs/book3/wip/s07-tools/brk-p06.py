"""P59.06 broken by its second agent, second round: what the answer speaks of, the papers of whoever is wrong, and silence. With rungrp-pure.py."""
T='titles/_fixtures/p59/'
BASE=dict(s=T+'seasons/s1/e1.story',b=T+'seasons/s1/e1.bind.toml',f=T+'files.toml')
t=[':sim:test','--tests','*PaperTitleTest']
# A paper that only the right road shows is refused by the compiler itself (STORY_PAPER_NO_GROUND), so it needs no test here.
G=[
('neighbours',t,[
 ('b','06 the number and the time are swapped','whatIsTouchedIsWhatTheAnswerSpeaksOf','at = "A parcel number"\ntargets = ["paper(pad, number)"]\n[[choice.option]]\nat = "A time"\ntargets = ["paper(pad, time)"]','at = "A parcel number"\ntargets = ["paper(pad, time)"]\n[[choice.option]]\nat = "A time"\ntargets = ["paper(pad, number)"]'),
 ('s','06 a wrong answer is met with silence','everyAnswerOfEveryTableIsAnswered','- [x] A time => Wren: "A time alone could be anything."','- [x] A time'),
]),
('ink',t,[
 ('b','06 the other ink and the water mark are swapped','whatIsTouchedIsWhatTheAnswerSpeaksOf','at = "A line in another ink"\ntargets = ["paper(day-list, note)"]\n[[choice.option]]\nat = "A water mark"\ntargets = ["paper(day-list, wheel)"]','at = "A line in another ink"\ntargets = ["paper(day-list, wheel)"]\n[[choice.option]]\nat = "A water mark"\ntargets = ["paper(day-list, note)"]'),
 ('f','06 the whole page can be read before it is whole','theFitPutsTheWholePageIntoTheFilesForGood','doc = "whole-page"\nvisibleFrom = "P02"','doc = "whole-page"\nvisibleFrom = "always"'),
]),
('slip',t,[
 ('b','06 the slip has another number than the pad','whatIsTouchedIsWhatTheAnswerSpeaksOf','One grey parcel. It has the number 3864.','One grey parcel. It has the number 3846.'),
]),
]
