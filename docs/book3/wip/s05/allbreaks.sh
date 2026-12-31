#!/usr/bin/env bash
# Every list of breaks, one after the other. Run it in a worktree of its own and never where somebody works: it changes sources
# and puts them back. If it is stopped in the middle, `git checkout -- .` there. What came out: build/breaks.txt.
cd "$(git rev-parse --show-toplevel)" || exit 1
mkdir -p build; W=docs/book3/wip/s05; R=build/breaks.txt; export WORKERS=4
say() { echo "== $(date +%H:%M) $1" >> $R; }
clean() { [ -z "$(git status --short | grep -v '^??')" ] || { echo "SOURCES NOT CLEAN after $1" >> $R; git checkout -q -- .; }; }
plain() { say "$1"; python3 $W/breaks.py $W/$1 "${@:2}" >> $R 2>&1; clean "$1"; }
many() { say "$1 $2"; python3 $W/batches.py $W/$1 $2 "${@:3}" >> $R 2>&1; clean "$1"; }
SIM=(:sim:test --tests '*ThroughEpisodeTest*' --tests '*PutDownTest*' --tests '*CarriedOverTest*' :script:cli:test --tests '*cli.round.*' --tests '*SimCommandTest*')
export STUDIO_PURE=1 BOOK3_LOCK=/tmp/book3-pure-0.lock
plain breaks-p60.02-p60.03-again.json "${SIM[@]:0:7}"
[ "$1" = all ] && plain breaks-p60.02-p60.05-one.json "${SIM[@]}"
plain breaks-p60.02-p60.05-two.json "${SIM[@]}"
plain breaks-p60.02-p60.05-three.json "${SIM[@]}"
plain breaks-p60.02-seed.json :sim:test --tests '*ThroughPlacesTest*' :script:cli:test --tests '*cli.round.*' --tests '*SimCommandTest*'
plain breaks-p60.15-store.json :script:cli:test --tests '*cli.round.*'
many breaks-p60.11.json fours :script:cli:test --tests '*cli.round.*'
many breaks-p57.12-17.json batches :panel:test :script:cli:test --tests '*Panel*' --tests '*Trace*'
plain breaks-p57.22-p60.14.json :script:model:test --tests '*PanelWords*' :script:cli:test --tests '*RoundLetters*' --tests '*Trace*'
many breaks-p57.22-p60.14-more.json pure :script:model:test --tests '*PanelWords*' :script:cli:test --tests '*RoundLetters*' --tests '*PanelBook*'
many breaks-p57.10-23.json pure :panel:test --tests '*ScreenMarkTest*' :engine:test --tests '*EarlierEditionTest*'
many breaks-p57.06.json cli :script:cli:test --tests '*ReleasedTitle*' --tests '*SealCommand*' --tests '*ReleasedEndings*' --tests '*ClearText*'
many breaks-p57.06-more.json cli :script:cli:test --tests '*SealCommand*' --tests '*ClearText*' --tests '*ReleasedTitle*'
many breaks-p57.11.json batches :panel:test --tests '*PanelFile*' --tests '*PanelReport*'
many breaks-p60.07.json pure :engine:test --tests '*EarlierEdition*' --tests '*HistoryTest*' --tests '*studio.engine.session*'
unset STUDIO_PURE BOOK3_LOCK
many breaks-p57.06-more.json logic :build-logic:convention:test --tests '*ReleaseSeal*' --tests '*SealedTitles*'
many breaks-p57.06.json logic :build-logic:convention:test --tests '*ReleaseSeal*'
many breaks-p60.18.json batches :panel:test :script:cli:test --tests '*Panel*' :ui:settings:testDebugUnitTest --tests '*AfterEpisode*'
many breaks-p57.22-p60.14-more.json android :ui:settings:testDebugUnitTest --tests '*settings.panel*'
plain breaks-seal-round.json :script:model:test --tests '*SealedFolder*' :script:cli:test --tests '*SealCommand*' --tests '*ClearText*' --tests '*cli.round.*' :panel:test --tests '*StandIns*' --tests '*RoundTest*' :platform:testDebugUnitTest --tests '*SealedSource*' :build-logic:convention:test --tests '*ReleaseSeal*'
many breaks-p57.10-23.json android :platform:testDebugUnitTest --tests '*DoorKeysTest*' --tests '*EarlierEditionSourceTest*' :app:testDebugUnitTest --tests '*SaveBackupTest*' --tests 'studio.app.book3.Panel*'
plain breaks-p57.19-back.json :panel:test --tests '*TakenBack*' :ui:settings:testDebugUnitTest --tests '*RingNoted*' :app:testDebugUnitTest --tests '*PanelSlowDisk*'
many breaks-p57.20.json ui :ui:settings:testDebugUnitTest --tests '*settings.panel*'
many breaks-p57.20.json app :app:testDebugUnitTest --tests '*PanelReplyTest'
say "all lists are through"
