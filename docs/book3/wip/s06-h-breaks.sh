#!/usr/bin/env bash
# The 13 breaks of the open question (P66.07, P58.17), each with the test classes that must turn red. "none" must be green.
# Run it in a worktree of its own with a clean tree: git worktree add ../s06-breaks <head>; cd ../s06-breaks; bash docs/book3/wip/s06-h-breaks.sh
cd "$(git rev-parse --show-toplevel)" || exit 1
[ -z "$(git status --porcelain)" ] || { echo "the tree is not clean"; exit 1; }
OUT=$(mktemp -d)
git apply docs/book3/wip/s06-h-3-breaks.patch || exit 1
go() { echo "== $1"; BREAK=$1 python3 tools/book3/shards/shards.py $OUT "$2" ${@:3} 2>&1 | grep -vE '^$|^[0-9]+ tests|JAVA' | tail -6 | cut -c1-230; }
go none :ui:phone,:apps:files,:apps:chat,:surfaces,:app HomeAnswerTest PictureAnswersTest AskedOnceTest DocumentMessageTest ConversationSearchTest ExaminedHostTest RecapPlaceTest PhoneInHandTest GroupAnswerTest PhoneLookTest
go word :ui:phone,:apps:files HomeAnswerTest PictureAnswersTest AskedOnceTest
go last :apps:files AskedOnceTest
go yes :ui:phone,:apps:files PictureAnswersTest AskedOnceTest
go told :ui:phone PictureAnswersTest HomeAnswerTest
go paper :apps:files AskedOnceTest
go search :surfaces DocumentMessageTest ConversationSearchTest
go gate :ui:phone ExaminedHostTest
go taken :ui:phone ExaminedHostTest
go recap :ui:phone RecapPlaceTest
go cast :ui:phone,:app ExaminedHostTest PhoneInHandTest
go same :app PhoneInHandTest
go group :apps:chat GroupAnswerTest
go dialog :ui:phone PhoneLookTest
git apply -R docs/book3/wip/s06-h-3-breaks.patch
