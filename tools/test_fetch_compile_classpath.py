import hashlib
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
