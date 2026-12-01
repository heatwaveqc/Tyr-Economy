import json
from pathlib import Path
import sqlite3
import tempfile
import unittest

from recipe_coverage import report

class RecipeCoverageTests(unittest.TestCase):
    def test_observed_and_registered_are_distinct(self):
        with tempfile.TemporaryDirectory() as d:
            path = Path(d) / "registry.sqlite"
            with sqlite3.connect(path) as db:
                db.execute("CREATE TABLE entries (registry TEXT, registry_id TEXT, namespace TEXT, evidence TEXT, payload_json TEXT)")
                entries = [
                    ("recipe_type","test:rite","test","runtime","{}"),
                    ("recipe_type","test:empty","test","runtime","{}"),
                    ("recipe","pack:custom","pack","runtime",json.dumps({"type":{"value":"test:rite"}})),
                    ("recipe","pack:custom","pack","static","{}"),
                    ("recipe","pack:custom","pack","static","{}"),
                    ("recipe","test:other","test","runtime",json.dumps({"type":{"value":"test:rite"}})),
                    ("recipe","test:unknown","test","runtime",json.dumps({"type":{"value":"test:unregistered"}})),
                    ("test:ceremony","test:x","test","runtime","{}"),
                ]
                db.executemany("INSERT INTO entries VALUES(?,?,?,?,?)",entries)
            legacy = report(path)
            self.assertEqual(2, len(legacy))
            inv = report(path, inventory=True)
            self.assertEqual(2, inv["registered_type_count"])
            self.assertEqual(2, inv["observed_type_count"])
            self.assertEqual(["test:empty"], inv["registered_without_runtime_rows"])
            self.assertEqual(["test:unregistered"], inv["observed_without_registration"])
            rows = {r["type"]:r for r in inv["types"]}
            self.assertEqual(0, rows["test:empty"]["runtime_rows"])
            self.assertEqual(2, rows["test:rite"]["runtime_rows"])
            self.assertEqual(1, rows["test:rite"]["matching_static_id_rows"])
            self.assertEqual(["pack","test"],rows["test:rite"]["recipe_id_namespaces"])
            self.assertEqual([{"registry":"test:ceremony","runtime_rows":1}],
                             inv["separate_namespaced_registries"])

if __name__ == "__main__":
    unittest.main()
