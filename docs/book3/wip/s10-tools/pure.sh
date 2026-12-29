cd /home/user/eyes
timeout 1700 /tmp/claude-0/s/740346111633/scratchpad/run-two.sh --continue compileTitles :engine:test :script:model:test :script:compiler:test :sim:test :script:cli:test checkPurity checkGenericity mountCheck 2>&1 | tail -30
python3 /tmp/claude-0/s/740346111633/scratchpad/sum.py /home/user/eyes test engine script/model script/compiler sim script/cli
