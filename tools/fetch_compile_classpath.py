#!/usr/bin/env python3
"""Fetch only the reviewed Economy compile classpath from Packwiz locks.

No mod execution, install, full pack resolution, version changes, world, or distribution.
"""
from concurrent.futures import ThreadPoolExecutor
import hashlib
from pathlib import Path
import subprocess
import sys
import tempfile
import tomllib
from urllib.parse import quote, urlparse
import zipfile

SLUGS = """
projecte apotheosis placebo botania-revived extra-botany-revived evilcraft ars-nouveau draconic-evolution
brandons-core neovitae malum lodestonelib theurgy forbidden-arcanus valhelsia-core
embers-re-ignited goety primal-magick astral-sorcery pastel irons-spells-n-spellbooks
irons-lib project-expansion projecte-energy-converters apothic-spawners
apothic-attributes apothic-enchanting relics artifacts reliquary-reincarnations
jade titanium replication occultism roots-classic fenns_totemic enchanted-witchcraft hexerei eidolon-repraised modopedia stateobserver just-another-witchery-remake modonomicon feywild observerlib cyclops-core curios geckolib patchouli
architectury-api resourceful-lib resourceful-config caelus playeranimator
codechicken-lib-1-8 cloth-config puzzles-lib smartbrainlib bookshelf improvable-skills hammer-lib q-shop
ftb-quests-forge ftb-library-forge ftb-teams-forge prefab
""".split()
HOSTS = {"cdn.modrinth.com", "edge.forgecdn.net", "mediafilez.forgecdn.net"}
DONOR_URL = "https://github.com/heatwaveqc/Too-Much-Magic-Modpack.git"
DONOR_SHA = "7d2544a5d61ce0817010724b1926d1416ba81c11"

def read_lock(root):
    pack = tomllib.loads((root / "pack.toml").read_text(encoding="utf-8"))
    index = root / "index.toml"
    raw = index.read_bytes()
    if pack["index"]["hash-format"] != "sha256" or hashlib.sha256(raw).hexdigest() != pack["index"]["hash"]:
        raise ValueError("Packwiz index is not hash-locked")
    doc = tomllib.loads(raw.decode("utf-8"))
    rows = {r["file"]: r for r in doc["files"]}
    pins = []
    for slug in SLUGS:
        path = f"mods/{slug}.pw.toml"
        row = rows[path]
        raw = (root / path).read_bytes()
        if not row.get("metafile") or hashlib.sha256(raw).hexdigest() != row["hash"]:
            raise ValueError(f"Invalid locked metafile: {path}")
        pins.append(tomllib.loads(raw.decode("utf-8")))
    if len({p["filename"] for p in pins}) != len(pins):
        raise ValueError("Duplicate classpath filenames")
    return pins

def fetch(pin, dest):
    name = pin["filename"]
    if Path(name).name != name or not name.endswith(".jar"):
        raise ValueError(f"Unsafe JAR filename: {name}")
    target = dest / name
    download = pin["download"]
    alg = download["hash-format"]
    if alg not in {"sha1", "sha256", "sha512"}:
        raise ValueError(f"Unsupported digest: {alg}")
    url = download.get("url")
    urls = [url] if url else []
    if not urls and download.get("mode") == "metadata:curseforge":
        fid = int(pin["update"]["curseforge"]["file-id"])
        tail = f"/files/{fid//1000}/{fid%1000:03d}/{quote(name)}"
        urls = ["https://" + host + tail for host in ("mediafilez.forgecdn.net", "edge.forgecdn.net")]
    for url in urls:
        parsed = urlparse(url)
        # Q Shop is a single reviewed exact GitHub release asset in the
        # hash-locked Packwiz index; do not allow arbitrary GitHub URLs.
        qshop = (name == "qshop-neoforge-1.21.1-1.8.5.jar"
                 and url == "https://github.com/QLNPLUS/Q-shop/releases/download/v1.8.5-neoforge-1.21.1/qshop-neoforge-1.21.1-1.8.5.jar"
                 and alg == "sha256"
                 and download["hash"] == "272971b0e12ba139c5e4d1d1b17bd2c89ad8219543de142754312f013113792f")
        if parsed.scheme != "https" or (parsed.hostname not in HOSTS and not qshop):
            raise ValueError(f"Unreviewed origin for {name}")
        result = subprocess.run(["curl", "--fail", "--location", "--retry", "1",
                                 "--proto", "=https", "--proto-redir", "=https",
                                 "--connect-timeout", "20", "--max-time", "120",
                                 "--silent", "--show-error", "--output", str(target), url])
        if result.returncode:
            target.unlink(missing_ok=True)
            continue
        with target.open("rb") as f:
            digest = hashlib.file_digest(f, alg).hexdigest()
        if digest.lower() != download["hash"].lower() or not zipfile.is_zipfile(target):
            target.unlink(missing_ok=True)
            raise ValueError(f"Hash or JAR validation failed: {name}")
        print(f"PASS exact compile pin {name}: {alg} {digest}", flush=True)
        return
    raise ValueError(f"Cannot obtain reviewed compile pin: {name}")

def read_pinned_donor():
    """Read only reviewed Packwiz lock inputs from the immutable donor commit."""
    with tempfile.TemporaryDirectory(prefix="economy-compile-lock-") as work:
        root = Path(work)
        subprocess.run(["git", "init", "--quiet", str(root)], check=True)
        git = ["git", "-C", str(root)]
        subprocess.run([*git, "-c", "credential.helper=", "fetch", "--quiet", "--depth=1",
                        "--no-tags", DONOR_URL, DONOR_SHA], check=True)
        actual = subprocess.check_output([*git, "rev-parse", "FETCH_HEAD"], text=True).strip()
        if actual != DONOR_SHA:
            raise ValueError("Unexpected pinned donor commit")
        for name in ["pack.toml", "index.toml", *(f"mods/{slug}.pw.toml" for slug in SLUGS)]:
            path = root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(subprocess.check_output([*git, "show", f"{DONOR_SHA}:{name}"]))
        return read_lock(root)


def main():
    if len(sys.argv) != 3:
        raise SystemExit("usage: fetch_compile_classpath.py <reviewed Packwiz checkout root|--pinned-donor> <fresh temporary directory>")
    pins = (read_pinned_donor() if sys.argv[1] == "--pinned-donor"
            else read_lock(Path(sys.argv[1]).resolve(strict=True)))
    dest = Path(sys.argv[2]).resolve()
    dest.mkdir(parents=True, exist_ok=False)
    with ThreadPoolExecutor(max_workers=4) as pool:
        list(pool.map(lambda pin: fetch(pin, dest), pins))
    print(f"PASS: {len(pins)} hash-verified Economy compile dependencies; no game execution.")

if __name__ == "__main__":
    main()
