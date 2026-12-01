import json
from pathlib import Path
import sqlite3
import tempfile
import unittest
from recipe_type_crosswalk import crosswalk, load_rules


class CrosswalkTests(unittest.TestCase):
    def test_duplicates_and_bad_status_fail(self):
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp) / 'rules.txt'
            for text in ('native|a|m:r\nreview|b|m:r\n', 'bogus|a|m:r\n'):
                p.write_text(text)
                with self.assertRaises(ValueError):
                    load_rules(p)

    def test_drift_and_counts(self):
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp) / 'db.sqlite'
            def payload(kind, components=False):
                return json.dumps({'type': {'value': kind}, 'output': {'status': 'observed', 'value': {'components': {'x': 1}} if components else {}}})
            with sqlite3.connect(p) as db:
                db.execute('CREATE TABLE entries (registry TEXT, registry_id TEXT, evidence TEXT, payload_json TEXT)')
                db.executemany('INSERT INTO entries VALUES (?,?,?,?)', [
                    ('recipe_type','m:rite','runtime','{}'), ('recipe_type','m:empty','runtime','{}'),
                    ('recipe','m:a','runtime',payload('m:rite',True)),
                    ('recipe','m:a','static','{}'), ('recipe','m:a','static','{}'),
                    ('recipe','m:b','runtime',payload('m:rite')), ('recipe','m:c','runtime',payload('m:new'))])
            result = crosswalk(p, {'m:rite': ('adapter','test'), 'm:removed': ('review','test')})
            self.assertEqual({'types':1,'recipes':2}, result['summary']['adapter'])
            self.assertEqual({'types':1,'recipes':0}, result['summary']['empty'])
            self.assertEqual({'types':1,'recipes':1}, result['summary']['unclassified'])
            self.assertEqual(['m:new'], result['observed_unregistered'])
            self.assertEqual(['m:removed'], result['unused_rules'])
            row = next(r for r in result['rows'] if r['type']=='m:rite')
            self.assertEqual((1,2,1), (row['matching_static_id_rows'],row['observed_default_output'],row['component_output_rows']))

if __name__ == '__main__':
    unittest.main()
