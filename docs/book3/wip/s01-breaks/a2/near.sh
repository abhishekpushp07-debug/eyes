#!/usr/bin/env bash
# near.sh: each break against its neighbours
RUN=/home/user/s01-b/docs/book3/wip/s01-quick/run.sh; O=/tmp/claude-0/s/586396668877/scratchpad/rb
one(){ n=$1; shift; pat=$(echo "$@" | tr ' ' '|'); c=$(grep -E "\.($pat)$" $O/classes.txt); BRK=$n bash $RUN /home/user/s01-b script/compiler $c > $O/near-$n.txt 2>&1; }
HEADS="TargetHeadsTest AnswerFilesTest FilmBindingTest WallBindingTest AskedRoadsTest FilmSpellingTest PointedAtTest LineThingsTest TimelineAnswerCheckTest WallFairTest AskedPapersTest TargetBindingTest ChoiceBindingTest BindingFileTest TargetBindingOddTest"
ASSETS="StoryAssetsTest AssetManifestTest MissingTest FilmBindingTest WallBindingTest FieldAssetsTest PlaceholdersTest AnswerFilesTest SoundBindingTest EmitterTest FilmFilesTest LongFilmsTest"
WALK="TitleWalkerTest BookRoadsTest MissingTest TitleDirectoryTest TextRulesTest ManifestReaderTest"
RULES="SeasonRulesTest SoundBindingTest SoundPackTest TimelineStepTest StoryTablesOddTest TablePartTest StoryTablesBreakTest"
CONT="ContinuityTest PhoneReachTest SameAttackTest PhoneCheckTest PhoneClockTest AwayCheckTest PhoneGuardsTest"
SPEECH="QuotedSpeechTest SayModeTest PresentTest InteractionLoweringTest ChoiceContextTest PhoneCastTest"
MEDIA="MediaTagsTest VoicePairingTest NoteBinderTest StoryNotesTest MiniCoverageTest"
NEEDS="NeedsTableTest WaitsForTest WaitsForRowsTest KnownFindingsTest AbilitiesTest AppKindsTest PlaceBudgetTest WallBindingTest FilmBindingTest ClauseBindingTest FieldBindingTest"
one 0 $HEADS $ASSETS $WALK $RULES $CONT $SPEECH $MEDIA $NEEDS
one 13 $HEADS
for n in 16 17 18 19 23; do one $n $ASSETS; done
one 26 $WALK; one 31 $RULES; for n in 33 36; do one $n $CONT; done
for n in 48 49 54; do one $n $SPEECH; done
for n in 59 60 62; do one $n $MEDIA; done
for n in 66 68 69 71 72 74 75 86; do one $n $NEEDS; done
