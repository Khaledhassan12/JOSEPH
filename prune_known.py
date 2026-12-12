P = '/home/sandbox/JOSEPH/tools/known_reds.txt'
s = open(P).read()

keep = ("jemrec-api31-0.14", "jemrec-api35")
out, dropped = [], []
for line in s.splitlines():
    stripped = line.strip()
    if not stripped or stripped.startswith("#"):
        out.append(line)
        continue
    parts = [p.strip() for p in stripped.split("|")]
    if len(parts) >= 3 and parts[1] not in keep:
        dropped.append(stripped)
        continue
    out.append(line)

s = "\n".join(out).rstrip("\n") + "\n"

note = '''# The lines written for jemrec-api34, jemrec-api36 and jemrec-api37.2 are gone
# with those images: a red written off on an image nothing runs is dead weight,
# and dead weight here is how the next person talks themselves into excusing
# something. Nothing was dropped that belongs to a running image.
#
# The one line that carried evidence, app_call_ringing on jemrec-api34, went
# the same way - that image no longer runs - and its evidence is in the commit
# that pruned this file: run 48991495414, job 150686873659, 2026-12-12 15:42,
# "15:42:34.935 400 19064 W AudioFlinger: RecordThread: buffer overflow" on the
# new call capture's own thread inside that try, nothing delivered for the last
# 2.46 s of the call, and the same check green six times on that image the same
# day. The check itself is untouched and still runs on 15.
#
'''
anchor = "# --- proven the environment's -------------------------------------------"
assert s.count(anchor) == 1
s = s.replace(anchor, note + anchor)

open(P, 'w').write(s)
print("kept %d lines, dropped %d" % (len(s.splitlines()), len(dropped)))
print("\n".join(dropped))
