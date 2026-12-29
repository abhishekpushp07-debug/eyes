cd /tmp/claude-0/s/675580613693/scratchpad/crew-c; export FROM=/home/user/eyes-c
python3 cut4.py engine vid.py studio.engine.MediaPreviewQueryTest studio.engine.MediaPreviewsTest studio.engine.MediaProjectionTest studio.engine.NoticeTest studio.engine.RevealedMediaTest > vid.txt 2>&1
python3 cut4.py script/compiler vidc.py studio.script.compiler.MediaTagsTest studio.script.compiler.FairAnswerTest > vidc.txt 2>&1
python3 cut4.py script/cli miscli.py studio.script.cli.MissingReportTest > miscli.txt 2>&1
WHERE=script/compiler python3 cut4.py script/cli miscomp.py studio.script.cli.MissingReportTest > miscomp.txt 2>&1
