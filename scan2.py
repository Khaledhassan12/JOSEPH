import re
p = '/tmp/J4/app/src/main/java/com/khaledhassan/joseph/calls/AfterCall.kt'
s = open(p).read()
lines = s.split('\n')
for i, l in enumerate(lines, 1):
    if re.search(r'Moved|Recently deleted|Undo|out of reach|could not|Could not', l):
        print(i, l.strip()[:140])
