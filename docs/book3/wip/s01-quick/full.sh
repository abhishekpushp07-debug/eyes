# The whole pure run and which tests failed. detekt beside it: tools/book3/lint.sh, over the whole tree it hangs (S11).
cd /home/user/eyes && bash tools/book3/p.sh :kernel:test :script:model:test :script:compiler:test :script:cli:test :engine:test :sim:test :desk:test :panel:test :testkit:test compileTitles simTitles ktlintCheck checkGenericity checkPurity mountCheck checkModuleGraph --continue "$@" | tail -1
L=build/book3-logs/$(ls -t build/book3-logs | grep 'log$' | head -1)
echo "$L"; grep -E '^> Task .* FAILED|> .* FAILED$|^e: |^  *Task was|tests completed' $L | sed 's#file:///home/user/eyes/##' | sort -u | cut -c1-220 | head -80
