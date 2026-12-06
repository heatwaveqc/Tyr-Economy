import json
from pathlib import Path
import tempfile
import unittest
import xml.etree.ElementTree as ET
from test_execution_inventory import verify_execution


class TestExecutionInventoryFixture(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        root = Path(self.temp.name)
        self.discovery = root / "inventory.json"
        self.report = root / "TEST-example.Test.xml"

    def verify(self, expected, actual, bad=None):
        self.discovery.write_text(json.dumps(expected))
        suite = ET.Element("testsuite", tests=str(len(actual)), failures="0", errors="0", skipped="0")
        for identity in actual:
            classname, method = identity.split("#")
            case = ET.SubElement(suite, "testcase", classname=classname, name=method+"()")
            if identity == bad:
                ET.SubElement(case, "skipped")
        ET.ElementTree(suite).write(self.report)
        return verify_execution(self.discovery, [self.report])

    def test_extension(self):
        a, b = "example.Test#first", "example.Other#second"
        self.assertEqual(1, self.verify([a], [a])["tests"])
        self.assertEqual(2, self.verify([a,b], [b,a])["tests"])

    def test_missing_same_count_substitution_and_duplicate(self):
        a, b, c = "example.Test#first", "example.Test#second", "example.Test#other"
        for actual in ([a], [a,c], [a,a], [a,b,b]):
            with self.assertRaisesRegex(ValueError, "coverage mismatch"):
                self.verify([a,b], actual)

    def test_missing_receipt_and_invalid_duplicate(self):
        with self.assertRaises(FileNotFoundError):
            verify_execution(self.discovery, [])
        with self.assertRaisesRegex(ValueError, "duplicate"):
            self.verify(["example.Test#first"]*2, ["example.Test#first"]*2)

    def test_skip_even_with_lying_summary(self):
        a = "example.Test#first"
        with self.assertRaisesRegex(ValueError, "non-passing"):
            self.verify([a], [a], bad=a)
