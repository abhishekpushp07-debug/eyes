# The whole pure half on book3/s06.
cd /home/user/eyes; S=/tmp/claude-0/s/437526839489/scratchpad/lead
bash tools/book3/p.sh :kernel:test :script:model:test :script:compiler:test :engine:test :sim:test detekt ktlintCheck checkGenericity checkPurity --continue > $S/pure.full 2>&1; echo "code $?" >> $S/pure.full
tail -2 $S/pure.full
