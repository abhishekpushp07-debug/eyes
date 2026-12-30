# compiles script:model's changed words in front of the built classes
C=/tmp/claude-0/s/675580613693/scratchpad/crew-a; cd /home/user/eyes-a; rm -rf $C/run/extra
python3 -I - <<'P'
import sys; sys.argv=['x','none']; sys.path.insert(0,'/tmp/claude-0/s/675580613693/scratchpad/crew-a')
import fast
j=[x for x in fast.raw if 'script/model' in x]; print(j)
print(fast.compile([fast.R+'script/model/src/main/kotlin/studio/script/model/words/P54Words.kt'],fast.D/'extra',[],j,'studio_script_model'))
P
ls -R $C/run/extra | grep class$ | head
