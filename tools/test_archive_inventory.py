import json
from pathlib import Path
import tempfile
import unittest
import zipfile
from archive_inventory import (verify_scrolls, verify_mixins, CATALOG, SHOP, LOCALE,
                               LOCALE_PREFIX, MESSAGE_KEYS, SCROLL_PREFIX, ROOT_MIXIN)


class ArchiveInventoryTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.res = self.root / "src/main/resources"
        self.res.mkdir(parents=True)
        self.jar = self.root / "fixture.jar"
        self.data = {}

    def resource(self, name, obj):
        data = json.dumps(obj).encode()
        path = self.res / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        self.data[name] = data

    def archive(self):
        with zipfile.ZipFile(self.jar, "w") as z:
            for name, value in self.data.items():
                z.writestr(name, value)
        return zipfile.ZipFile(self.jar)

    def scrolls(self, slots):
        self.resource(CATALOG, {"entries": [{"slot": s, "price": 10} for s in slots]})
        self.resource(LOCALE, {**{LOCALE_PREFIX + s: s for s in slots}, **{k: k for k in MESSAGE_KEYS}})
        self.resource(SHOP, {"entries": [{"uuid": "tmm-curious-scrolls-" + s, "type": "BUY",
            "currency": "coins", "price": 10, "item": {"item": "tyr_progression:curious_scroll_" + s, "count": 1}} for s in slots]})
        for s in [*slots, "base"]:
            self.resource(SCROLL_PREFIX + s + ".json", {"parent": "item/generated"})

    def test_scroll_extension_and_substitution(self):
        self.scrolls(["ring"])
        with self.archive() as z:
            verify_scrolls(self.root, z)
        self.scrolls(["ring", "belt"])
        with self.archive() as z:
            verify_scrolls(self.root, z)
        self.data[SCROLL_PREFIX + "wrong.json"] = self.data.pop(SCROLL_PREFIX + "belt.json")
        with self.archive() as z, self.assertRaisesRegex(ValueError, "Scroll models"):
            verify_scrolls(self.root, z)

    def test_duplicate_catalog_and_missing_translation(self):
        self.scrolls(["ring", "ring"])
        with self.archive() as z, self.assertRaisesRegex(ValueError, "Duplicate scroll slot"):
            verify_scrolls(self.root, z)
        self.scrolls(["ring"])
        self.resource(LOCALE, {k: k for k in MESSAGE_KEYS})
        with self.archive() as z, self.assertRaisesRegex(ValueError, "Scroll translations"):
            verify_scrolls(self.root, z)

    def source(self, name, mixin=True):
        path = self.root / "src/main/java" / (name.replace(".", "/") + ".java")
        path.parent.mkdir(parents=True, exist_ok=True)
        package, simple = name.rsplit(".", 1)
        code = "@Mixin(Target.class) " if mixin else ""
        body = "" if mixin else "public List<String> getMixins() { return null; }"
        path.write_text(f"package {package}; {code}public class {simple} {{ {body} }}")
        self.data[name.replace(".", "/") + ".class"] = b"fixture"

    def config(self, names):
        config = "tmm_economy.mixins.json"
        plugin = ROOT_MIXIN + "Plugin"
        self.source(plugin, False)
        self.resource(config, {"required": True, "package": ROOT_MIXIN.rstrip("."),
            "mixins": names, "plugin": plugin, "injectors": {"defaultRequire": 1}})
        meta = self.res / "META-INF/neoforge.mods.toml"
        meta.parent.mkdir(parents=True, exist_ok=True)
        meta.write_text(f'[[mixins]]\nconfig="{config}"\n')
        return {"mixins": [{"config": config}]}

    def test_mixin_extension_omission_and_duplicate(self):
        self.source(ROOT_MIXIN + "First")
        meta = self.config(["First"])
        with self.archive() as z:
            verify_mixins(self.root, z, meta, [])
        self.source(ROOT_MIXIN + "Second")
        meta = self.config(["First", "Second"])
        with self.archive() as z:
            verify_mixins(self.root, z, meta, [])
        meta = self.config(["Second"])
        with self.archive() as z, self.assertRaisesRegex(ValueError, "Source/registration"):
            verify_mixins(self.root, z, meta, [])
        meta = self.config(["First", "First"])
        with self.archive() as z, self.assertRaisesRegex(ValueError, "Duplicate"):
            verify_mixins(self.root, z, meta, [])

    def test_retired_and_missing_compiled(self):
        self.source(ROOT_MIXIN + "First")
        self.source(ROOT_MIXIN + "Retired")
        meta = self.config(["First"])
        with self.archive() as z:
            verify_mixins(self.root, z, meta, ["Retired"])
        del self.data[(ROOT_MIXIN + "First").replace(".", "/") + ".class"]
        with self.archive() as z, self.assertRaisesRegex(ValueError, "Missing compiled mixin"):
            verify_mixins(self.root, z, meta, ["Retired"])
