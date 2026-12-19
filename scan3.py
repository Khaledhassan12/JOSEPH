import re, subprocess, os
root = '/tmp/J4'
files = subprocess.run(['git', 'diff', '--name-only', '--diff-filter=ACMR', 'HEAD'], cwd=root,
                       capture_output=True, text=True).stdout.split()
names = set(re.findall(r'name="([^"]+)"', open(os.path.join(root, 'app/src/main/res/values/strings.xml')).read()))
missing = {}
for f in files:
    if not f.endswith('.kt'):
        continue
    p = os.path.join(root, f)
    if not os.path.exists(p):
        continue
    used = set(re.findall(r'R\.string\.(\w+)', open(p).read()))
    gone = sorted(u for u in used if u not in names)
    if gone:
        missing[f] = gone
for f, g in missing.items():
    print(f)
    for n in g:
        print('   ', n)
print('files with missing strings:', len(missing))
