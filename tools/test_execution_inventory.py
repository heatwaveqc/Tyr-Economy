"""Match independently discovered compiled Jupiter identities to actual Gradle XML."""
from collections import Counter
import json
import re
import xml.etree.ElementTree as ET

IDENTITY = re.compile(r"[\w.$]+#[\w$]+")
METHOD = re.compile(r"([\w$]+)(?:\(\))?")


def verify_execution(inventory, reports):
    raw = json.loads(inventory.read_text(encoding="utf-8"))
    if not isinstance(raw, list) or not raw or any(not isinstance(x, str) or not IDENTITY.fullmatch(x) for x in raw):
        raise ValueError("invalid or empty independent test discovery receipt")
    expected = Counter(raw)
    if any(n != 1 for n in expected.values()):
        raise ValueError("duplicate independently discovered test identity")
    totals = dict.fromkeys(("tests", "failures", "errors", "skipped"), 0)
    executed = Counter()
    for report in reports:
        suite = ET.parse(report).getroot()
        if suite.tag != "testsuite":
            raise ValueError("unsupported JUnit XML root: " + report.name)
        cases = suite.findall("testcase")
        counts = {key: int(suite.attrib[key]) for key in totals}
        if counts["tests"] != len(cases) or any(v < 0 for v in counts.values()):
            raise ValueError("inconsistent JUnit XML summary: " + report.name)
        for key in totals:
            totals[key] += counts[key]
        for case in cases:
            method = METHOD.fullmatch(case.get("name", ""))
            classname = case.get("classname", "")
            if not method or not re.fullmatch(r"[\w.$]+", classname):
                raise ValueError("unsupported JUnit testcase identity: " + report.name)
            identity = classname + "#" + method[1]
            if any(case.find(tag) is not None for tag in ("failure", "error", "skipped")):
                raise ValueError("non-passing test: " + identity)
            executed[identity] += 1
    if any(totals[k] for k in ("failures", "errors", "skipped")):
        raise ValueError("non-passing test summary: " + str(totals))
    if expected != executed:
        missing = sorted((expected - executed).elements())
        unexpected = sorted((executed - expected).elements())
        raise ValueError(f"JUnit identity coverage mismatch: missing={missing[:8]} unexpected_or_duplicate={unexpected[:8]}")
    return totals
