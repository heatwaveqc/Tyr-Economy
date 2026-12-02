#!/usr/bin/env python3
"""Fetch/verify the immutable published Tyr Library dependency, not a pack."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PIN = ROOT / "dependencies/tyr-library.json"


def verify(path, pin):
    with path.open("rb") as f:
        digest = hashlib.file_digest(f, "sha256").hexdigest()
    if digest != pin["sha256"] or path.stat().st_size != pin["size"]:
        raise ValueError("Tyr Library release digest/size mismatch")
    with zipfile.ZipFile(path) as jar:
        mods = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode())["mods"]
        if [(m["modId"], m["version"]) for m in mods] != [("tyr_library", pin["version"])]:
            raise ValueError("Tyr Library loader metadata mismatch")
    print(f'PASS Tyr Library {pin["version"]} source={pin["source"]} sha256={digest}')


def main():
    pin = json.loads(PIN.read_text(encoding="utf-8"))
    filename = f'tyr_library-{pin["version"]}.jar'
    url = f'https://github.com/heatwaveqc/Tyr-Library/releases/download/v{pin["version"]}/{filename}'
    if pin["repository"] != "heatwaveqc/Tyr-Library" or pin["tag"] != f'v{pin["version"]}' or pin["filename"] != filename or pin["url"] != url:
        raise ValueError("Unexpected Library release lock")
    target = Path(sys.argv[1]) if len(sys.argv) == 2 else ROOT / ".gradle/tyr-deps" / filename
    if len(sys.argv) > 2:
        raise SystemExit("usage: fetch_tyr_library.py [target-jar]")
    target.parent.mkdir(parents=True, exist_ok=True)
    if target.exists():
        verify(target, pin)
        return
    with tempfile.TemporaryDirectory(dir=target.parent) as work:
        tmp = Path(work) / filename
        subprocess.run(["curl", "--fail", "--silent", "--show-error", "--location",
                        "--proto", "=https", "--proto-redir", "=https", "--max-time", "120",
                        "--output", str(tmp), url], check=True)
        verify(tmp, pin)
        tmp.replace(target)


if __name__ == "__main__":
    main()
