#!/usr/bin/env python3
"""Fails when a file imports the same thing twice.

A merge resolves two branches' import blocks by keeping both sides, and the
same import twice does not compile: Kotlin refuses the file and every job
stops. It reached main on 2026-12-08 - CallMonitorService.kt had `import
com.khaledhassan.joseph.R` twice after a 37-conflict merge, and the build, the
tests and the APK all failed on it - so this holds each Kotlin and Java source
to one of each import.

Two imports of one simple name from different packages are left alone: they
compile, and SettingsScreen.kt imports Android's Icon and Compose's on purpose.

Standard library only, no dates written. Run by the checks job of build.yml,
and by tools/tests/test_check_imports.py.
"""
import os
import re
import sys

ROOTS = ("app/src", "shellserver/src")

IMPORT = re.compile(r"^\s*import\s+(?:static\s+)?[\w.]+(?:\s+as\s+\w+)?\s*;?\s*$")


def sources(root="."):
    for base in ROOTS:
        top = os.path.join(root, base)
        if not os.path.isdir(top):
            continue
        for dirpath, _dirnames, filenames in os.walk(top):
            for name in sorted(filenames):
                if name.endswith((".kt", ".java")):
                    yield os.path.join(dirpath, name)


def imports_of(path):
    """Every import in the file's header, as (line number, the line)."""
    out = []
    with open(path, encoding="utf-8") as handle:
        for number, line in enumerate(handle, 1):
            if IMPORT.match(line):
                out.append((number, line.strip()))
            elif out and line.strip() and not line.strip().startswith(("//", "/*", "*")):
                break  # the header ends at the first thing that is not a comment
    return out


def faults(path):
    seen = {}
    problems = []
    for number, text in imports_of(path):
        if text in seen:
            problems.append(f"{path}:{number}: {text} (already on line {seen[text]})")
            continue
        seen[text] = number
    return problems


def main(argv):
    root = argv[1] if len(argv) > 1 else "."
    found = []
    for path in sources(root):
        found.extend(faults(path))
    for problem in found:
        print(problem)
    if found:
        print(f"{len(found)} duplicate import(s).", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
