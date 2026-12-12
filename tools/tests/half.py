import sys
import unittest


def flatten(suite):
    for item in suite:
        if isinstance(item, unittest.TestSuite):
            yield from flatten(item)
        else:
            yield item


part = int(sys.argv[1])
skip = sys.argv[2] if len(sys.argv) > 2 else None
tests = sorted(flatten(unittest.TestLoader().loadTestsFromName("test_emulator_checks")), key=lambda t: t.id())
half = len(tests) // 2
chosen = tests[:half] if part == 0 else tests[half:]
if skip:
    chosen = [t for t in chosen if skip not in t.id()]
print(f"part {part}: {len(chosen)} tests" + (f", {skip} skipped" if skip else ""))
result = unittest.TextTestRunner(verbosity=0).run(unittest.TestSuite(chosen))
sys.exit(0 if result.wasSuccessful() else 1)
