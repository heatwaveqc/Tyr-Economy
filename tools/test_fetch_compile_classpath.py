import hashlib
import json
import tomllib
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import fetch_compile_classpath as resolver


class CompileClasspathTests(unittest.TestCase):
    def make_lock(self, root, filenames):
        (root / 'mods').mkdir()
        rows = []
        for slug, filename in filenames.items():
            path = f'mods/{slug}.pw.toml'
            raw = f'filename = "{filename}"\n'.encode()
            (root / path).write_bytes(raw)
            rows.append(f'[[files]]\nfile = "{path}"\nhash = "{hashlib.sha256(raw).hexdigest()}"\nmetafile = true\n')
        index = '\n'.join(rows).encode()
        (root / 'index.toml').write_bytes(index)
        (root / 'pack.toml').write_text(f'[index]\nhash-format = "sha256"\nhash = "{hashlib.sha256(index).hexdigest()}"\n')

    def test_committed_lock_has_exact_reviewed_scope(self):
        pins = resolver.read_lock(resolver.LOCAL_LOCK)
        self.assertEqual(66, len(pins))
        self.assertEqual(66, len({p["filename"] for p in pins}))
        self.assertIn("Jade-1.21.1-NeoForge-15.10.6.jar", {p["filename"] for p in pins})

    def test_tmm_candidate_provider_matrix_matches_committed_lock(self):
        root = resolver.LOCAL_LOCK
        manifest = json.loads((root / "provider-targets-20261204.json").read_text())
        self.assertEqual(8, len(manifest["selected"]))
        self.assertEqual(2, len(manifest["held"]))
        self.assertEqual(2, len(manifest["additional_validation_targets"]))
        self.assertEqual("compile-validation-candidate-not-pack-freeze", manifest["status"])
        pins = resolver.read_lock(root)
        files = {p["filename"]: p for p in pins}
        for row in manifest["selected"]:
            with self.subTest(slug=row["slug"]):
                pin = tomllib.loads((root / "mods" / (row["slug"] + ".pw.toml")).read_text())
                self.assertEqual(row["filename"], pin["filename"])
                self.assertEqual(row["project"], pin["update"]["modrinth"]["mod-id"])
                self.assertEqual(row["version"], pin["update"]["modrinth"]["version"])
                self.assertEqual("sha512", pin["download"]["hash-format"])
                self.assertEqual(row["sha512"], pin["download"]["hash"])
                self.assertIn(row["filename"], files)
                self.assertNotIn(row["previous"], files)
        for row in manifest["additional_validation_targets"]:
            with self.subTest(slug=row["slug"]):
                pin = tomllib.loads((root / "mods" / (row["slug"] + ".pw.toml")).read_text())
                self.assertEqual(row["filename"], pin["filename"])
                self.assertIn(row["filename"], files)
                self.assertNotIn(row["previous"], files)
                self.assertEqual("candidate_dependency_hold", row["survey_status"])
                provider = row["provider"]
                update = pin["update"][provider]
                if provider == "curseforge":
                    self.assertEqual(row["project"], str(update["project-id"]))
                    self.assertEqual(row["version"], str(update["file-id"]))
                else:
                    self.assertEqual(row["project"], update["mod-id"])
                    self.assertEqual(row["version"], update["version"])
                algo = pin["download"]["hash-format"]
                self.assertEqual(row["hashes"][algo], pin["download"]["hash"])
        staged = manifest["staged_refresh"]
        self.assertEqual("compile-validation-only", staged["status"])
        self.assertEqual(9, len(staged["selected"]))
        self.assertEqual(9, len({row["slug"] for row in staged["selected"]}))
        for row in staged["selected"]:
            with self.subTest(slug=row["slug"]):
                pin = tomllib.loads((root / "mods" / (row["slug"] + ".pw.toml")).read_text())
                self.assertEqual(row["filename"], pin["filename"])
                self.assertIn(row["filename"], files)
                self.assertNotIn(row["previous"], files)
                self.assertEqual("curseforge", row["provider"])
                self.assertEqual(row["project"], str(pin["update"]["curseforge"]["project-id"]))
                self.assertEqual(row["version"], str(pin["update"]["curseforge"]["file-id"]))
                self.assertEqual(row["hashes"][pin["download"]["hash-format"]], pin["download"]["hash"])
        for row in manifest["held"]:
            with self.subTest(slug=row["slug"]):
                self.assertIn(row["filename"], files)
                self.assertNotIn(row["excluded_candidate"], files)

    def test_explicit_root_and_order(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / 'external-pack'
            root.mkdir()
            self.make_lock(root, {'a': 'a.jar', 'b': 'b.jar'})
            with patch.object(resolver, 'SLUGS', ['b', 'a']):
                self.assertEqual(['b.jar', 'a.jar'], [p['filename'] for p in resolver.read_lock(root)])

    def test_modified_index_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.make_lock(root, {'a': 'a.jar'})
            with (root / 'index.toml').open('a') as f:
                f.write('# mutation\n')
            with patch.object(resolver, 'SLUGS', ['a']):
                with self.assertRaisesRegex(ValueError, 'index is not hash-locked'):
                    resolver.read_lock(root)

    def test_modified_metafile_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.make_lock(root, {'a': 'a.jar'})
            (root / 'mods/a.pw.toml').write_text('filename = "changed.jar"\n')
            with patch.object(resolver, 'SLUGS', ['a']):
                with self.assertRaisesRegex(ValueError, 'Invalid locked metafile'):
                    resolver.read_lock(root)

    def test_duplicate_filenames_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.make_lock(root, {'a': 'same.jar', 'b': 'same.jar'})
            with patch.object(resolver, 'SLUGS', ['a', 'b']):
                with self.assertRaisesRegex(ValueError, 'Duplicate classpath filenames'):
                    resolver.read_lock(root)


if __name__ == '__main__':
    unittest.main()
