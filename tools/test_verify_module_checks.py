import contextlib
import io
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from verify_module_checks import bounded_tail, run_checks


class BoundedDiagnosticsTest(unittest.TestCase):
    def test_noisy_success_keeps_full_evidence_and_small_console(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            command = [sys.executable, "-c", "print('x' * 1000000)"]
            output = io.StringIO()
            with contextlib.redirect_stdout(output):
                run_checks([("noisy", command)], root)
            self.assertLess(len(output.getvalue().encode()), 2048)
            log = root / "noisy.log"
            self.assertGreater(log.stat().st_size, 1000000)
            self.assertEqual(json.loads((root / "summary.json").read_text()), [
                {"check": "noisy", "exit": 0, "bytes": log.stat().st_size, "log": "noisy.log"}
            ])

    def test_noisy_failure_keeps_code_stops_and_has_actionable_tail(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            command = [sys.executable, "-c",
                       "import sys; print('x' * 1000000); print('ACTIONABLE_ERROR', file=sys.stderr, flush=True); sys.exit(7)"]
            # Flush stdout before stderr so the actionable error is at the tail.
            command[2] = command[2].replace("1000000);", "1000000, flush=True);")
            (root / "later.log").write_text("stale")
            output = io.StringIO()
            with contextlib.redirect_stdout(output):
                with self.assertRaises(subprocess.CalledProcessError) as error:
                    run_checks([("failed", command), ("later", [sys.executable, "-c", "print('unexpected')"])], root)
            self.assertEqual(error.exception.returncode, 7)
            self.assertIn("ACTIONABLE_ERROR", output.getvalue())
            self.assertLess(len(output.getvalue().encode()), 8192)
            self.assertFalse((root / "later.log").exists())
            self.assertEqual(json.loads((root / "summary.json").read_text())[0]["exit"], 7)

    def test_multibyte_and_many_lines_cannot_escape_bound_or_command_prefix(self):
        with tempfile.TemporaryDirectory() as tmp:
            log = Path(tmp) / "noisy.log"
            log.write_bytes(("漢" * 10000 + "\n" * 10000 + "\n::error::injected\r\x1b\n").encode())
            excerpt = bounded_tail(log)
            self.assertLessEqual(len(excerpt.encode()), 6146)
            self.assertTrue(all(line.startswith("| ") for line in excerpt.splitlines()))
            self.assertNotIn("\r", excerpt)
            self.assertNotIn("\x1b", excerpt)


if __name__ == "__main__":
    unittest.main()
