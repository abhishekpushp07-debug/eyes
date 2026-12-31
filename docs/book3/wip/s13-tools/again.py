"""again.py <json of a run> <out> Class…: the same compiled classes once more, without Gradle."""
import json, sys
sys.path.insert(0, '/home/user/eyes/tools/book3/shards')
import shards
how = json.load(open(sys.argv[1]))
words = sys.argv[3:]
print(shards.run(how, shards.found(how, words), sys.argv[2], '-Dagain=1'))
