"""P59.06 broken on purpose by its second agent. One rule of the story or its bindings in each group."""
T='titles/_fixtures/p59/'
BASE=dict(s=T+'seasons/s1/e1.story',b=T+'seasons/s1/e1.bind.toml',f=T+'files.toml')
t=[':sim:test','--tests','*PaperTitleTest']
G=[
('two-are-enough',t,[('b','06 two traits are enough','everyQuestionLiesOnItsTableAndTakesItsAnswer','same(note-a, note-c, 3)','same(note-a, note-c, 2)')]),
('wrong-strip-gives-the-page',t,[('s','06 the wrong strip gives the pin too','onlyTheRightRoadHoldsThePinOfTheFit','- [x] The other strip => Wren: "It lies there. It does not close."','- [x] The other strip => Wren: "It lies there. It does not close." {WHOLE}')]),
('clock-back',t,[('s','06 the clock runs back on one road','theClockNeverGoesBackOnAnyRoad','22:54 Wren: The night page is still in two.','22:58 Wren: The night page is still in two.'),
 ('b','06 the pin names another file','theFitPutsTheWholePageIntoTheFilesForGood','source = "file(whole-page)"','source = "file(night-page)"')]),
('asked-for-nothing',t,[('s','06 the last question comes without the page','whoeverIsWrongEveryTimeIsNotAskedForWhatHeCannotHave','% IF WHOLE | He has a page that he can show','% IF -WHOLE | He has a page that he can show'),]),
]
