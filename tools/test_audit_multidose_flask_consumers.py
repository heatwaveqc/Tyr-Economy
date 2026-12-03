import hashlib
from pathlib import Path
import tempfile
import tomllib
import unittest
from unittest.mock import patch

import audit_multidose_flask_consumers as audit


class MultidosePinTests(unittest.TestCase):
    def test_standalone_lock_location_and_filenames(self):
        for slug, name in (
            ("irons-spells-n-spellbooks", "irons_spellbooks-1.21.1-3.16.3.jar"),
            ("occultism", "occultism-1.21.1-neoforge-1.227.0.jar"),
            ("neovitae", "neovitae-1.21.1-1.1.54.jar"),
        ):
            with self.subTest(slug=slug):
                pin = tomllib.loads((audit.LOCK / f"{slug}.pw.toml").read_text(encoding="utf-8"))
                self.assertEqual(name, pin["filename"])

    def test_pin_checks_fail_closed(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            jar = root / "fixture.jar"
            jar.write_bytes(b"fixture bytes")
            digest = hashlib.sha256(jar.read_bytes()).hexdigest()
            (root / "fixture.pw.toml").write_text(
                f'filename = "fixture.jar"\n[download]\nhash-format = "sha256"\nhash = "{digest}"\n',
                encoding="utf-8",
            )
            with patch.object(audit, "LOCK", root):
                audit.exact_jar(jar, "fixture")
                with self.assertRaisesRegex(SystemExit, "wrong JAR filename"):
                    audit.exact_jar(root / "wrong.jar", "fixture")
                jar.write_bytes(b"modified")
                with self.assertRaisesRegex(SystemExit, "pinned hash mismatch"):
                    audit.exact_jar(jar, "fixture")


if __name__ == "__main__":
    unittest.main()
