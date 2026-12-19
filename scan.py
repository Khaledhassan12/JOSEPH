import re
p = '/tmp/J4/app/src/main/java/com/khaledhassan/joseph/calls/AfterCall.kt'
s = open(p).read()
keys = ['setContentTitle', 'setContentText', 'bigText', 'action(', 'title', 'collapsed', 'Strings.get']
for i, l in enumerate(s.split('\n'), 1):
    if '"' in l and any(k in l for k in keys):
        print(i, l.strip()[:140])
