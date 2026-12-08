"""tools/check_imports.py: the same import twice, and the imports that are fine.

Each test writes a small source tree of its own, as the app's is laid out, and
reads the faults the script finds in it.
"""
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
import check_imports as imports  # noqa: E402

CALLS = os.path.join("app", "src", "main", "java", "com", "khaledhassan", "joseph", "calls")


def written(files):
    """A temporary tree with {relative path: text} in it; its root is returned."""
    root = tempfile.mkdtemp()
    for name, text in files.items():
        path = os.path.join(root, name)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as handle:
            handle.write(text)
    return root


class Duplicates(unittest.TestCase):
    def test_the_same_import_twice_is_a_fault(self):
        # The one that reached main on 2026-12-08, in the file it reached it in.
        root = written({os.path.join(CALLS, "CallMonitorService.kt"): """package com.khaledhassan.joseph.calls

import android.util.Log
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.calls.AfterCall
import com.khaledhassan.joseph.R

class CallMonitorService
"""})
        found = imports.faults(os.path.join(root, CALLS, "CallMonitorService.kt"))
        self.assertEqual(1, len(found))
        self.assertIn("import com.khaledhassan.joseph.R", found[0])
        self.assertIn(":6:", found[0])
        self.assertIn("already on line 4", found[0])
        self.assertEqual(1, imports.main(["check_imports.py", root]))

    def test_one_of_each_is_no_fault(self):
        root = written({os.path.join(CALLS, "Rows.kt"): """package com.khaledhassan.joseph.calls

// A comment between them changes nothing.
import android.util.Log
import com.khaledhassan.joseph.R

object Rows
"""})
        self.assertEqual([], imports.faults(os.path.join(root, CALLS, "Rows.kt")))
        self.assertEqual(0, imports.main(["check_imports.py", root]))

    def test_one_simple_name_from_two_packages_is_left_alone(self):
        # SettingsScreen.kt has a pair on purpose, and they compile.
        root = written({os.path.join(CALLS, "Screen.kt"): """package com.khaledhassan.joseph.calls

import android.graphics.drawable.Icon
import androidx.compose.material3.Icon

object Screen
"""})
        self.assertEqual([], imports.faults(os.path.join(root, CALLS, "Screen.kt")))

    def test_java_reads_too(self):
        root = written({os.path.join("app", "src", "main", "java", "com", "jemcik", "shell", "Checks.java"): """package com.jemcik.shell;

import java.util.List;
import java.util.List;

class Checks {}
"""})
        found = imports.faults(os.path.join(root, "app", "src", "main", "java", "com", "jemcik", "shell", "Checks.java"))
        self.assertEqual(1, len(found))

    def test_an_import_named_in_a_comment_is_not_an_import(self):
        root = written({os.path.join(CALLS, "Notes.kt"): """package com.khaledhassan.joseph.calls

import android.util.Log
// import com.khaledhassan.joseph.R was here and went
import com.khaledhassan.joseph.R

object Notes
"""})
        self.assertEqual([], imports.faults(os.path.join(root, CALLS, "Notes.kt")))


class TheRepository(unittest.TestCase):
    def test_the_repository_has_none(self):
        here = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
        self.assertEqual(0, imports.main(["check_imports.py", here]))


if __name__ == "__main__":
    unittest.main()
