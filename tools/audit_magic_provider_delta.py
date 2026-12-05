#!/usr/bin/env python3
"""Verify Economy-specific compatibility research against actual locked JARs.

Read-only comparison: no class loading, Minecraft boot or valuation changes.
Old inputs are immutable research-only artifacts, never on the compile path.
"""
import difflib
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import tomllib
import zipfile
from fetch_compile_classpath import fetch, ROOT, LOCAL_LOCK

JAVA = ROOT / "src/main/java/io/github/heatwaveqc/tmm/economy"
MANIFEST = LOCAL_LOCK / "provider-targets-20261204.json"

def require(ok, reason):
    if not ok:
        raise ValueError(reason)

def file_hash(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()

def members(jar, predicate):
    with zipfile.ZipFile(jar) as z:
        names = [n for n in z.namelist() if predicate(n)]
        require(len(names) == len(set(names)), "duplicate native ZIP members")
        return {n: hashlib.sha256(z.read(n)).hexdigest() for n in names}

def delta(old, new):
    common = set(old) & set(new)
    changed = sorted(n for n in common if old[n] != new[n])
    return {"old": len(old), "identical": len(common)-len(changed),
            "changed": changed, "added": sorted(set(new)-set(old)),
            "removed": sorted(set(old)-set(new))}

def counts(d):
    return [d["old"], d["identical"], len(d["changed"]), len(d["added"]), len(d["removed"])]

def direct_classes(source, prefix):
    # Covers both explicit imports and inline fully-qualified recipe interfaces.
    pattern = re.escape(prefix) + r"(?:\.[a-z][A-Za-z0-9_$]*)+\.[A-Z][A-Za-z0-9_$]*"
    return {m.group().replace(".", "/") + ".class" for m in re.finditer(pattern, source)}

def unchanged_direct(old, new, classes):
    require(bool(classes), "no direct provider classes found")
    for name in sorted(classes):
        require(name in old and name in new and old[name] == new[name],
                "direct Economy provider class drift: " + name)

def metadata(jar):
    with zipfile.ZipFile(jar) as z:
        return tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode("utf-8"))

def methods(jar, name):
    out = subprocess.run(["javap","-classpath",str(jar),"-p","-c","-s",name],
                         check=True,text=True,capture_output=True,timeout=60).stdout
    # Method declaration followed by descriptor/code; normalize constant pool
    # indexes, not actual branch offsets or member references.
    result = {}
    current = None
    for line in out.splitlines():
        if re.match(r"^  \S.*\(.*\).*(;|\{)$", line):
            current = line.strip()
            require(current not in result, "ambiguous javap method")
            result[current] = []
        elif line.startswith("  ") and not line.startswith("    "):
            current = None
        elif current is not None:
            result[current].append(re.sub(r"#\d+", "#", line))
    require(bool(result), "no javap methods found")
    return result

def changed_methods(old, new):
    return sorted(k for k in set(old)|set(new) if old.get(k) != new.get(k))

def method_with_descriptor(table, name, descriptor):
    matches = [lines for declaration, lines in table.items()
               if re.search(r"\b" + re.escape(name) + r"\(", declaration)
               and any(line.strip() == "descriptor: " + descriptor for line in lines)]
    require(len(matches) == 1, "missing or ambiguous native target: " + name + descriptor)
    return matches[0]


def literal_calls(lines):
    # Same owner and descriptor as TitaniumOpDisplayMixin's @ModifyArg.
    target = "net/minecraft/network/chat/Component.literal:(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"
    return [line.strip() for line in lines if "invokestatic" in line and target in line]


def audit_display_targets(mods, research_dir):
    titanium = tomllib.loads((LOCAL_LOCK/"mods/titanium.pw.toml").read_text())
    quests = tomllib.loads((LOCAL_LOCK/"mods/ftb-quests-forge.pw.toml").read_text())
    old = {"filename": "titanium-1.21-4.0.52.jar",
           "download": {"hash-format": "sha1",
                        "hash": "b46f625333c9c570eed9962a355f37687d39e731",
                        "mode": "metadata:curseforge"},
           "update": {"curseforge": {"project-id": 287342, "file-id": 9439122}}}
    fetch(old, research_dir)
    clazz = "com.hrznstudio.titanium.client.screen.addon.EnergyBarScreenAddon"
    descriptor = "(II)Ljava/util/List;"
    before = method_with_descriptor(methods(research_dir/old["filename"], clazz), "getTooltip", descriptor)
    after = method_with_descriptor(methods(mods/titanium["filename"], clazz), "getTooltip", descriptor)
    require(len(literal_calls(before)) == 2, "historical Titanium tooltip call shape drift")
    require(len(literal_calls(after)) == 2, "candidate Titanium tooltip ordinal requires correction")
    print("REVIEW Titanium exact native tooltip method equality", before == after, flush=True)
    if before != after:
        print("REVIEW Titanium tooltip old/new bytecode", *difflib.unified_diff(before, after, fromfile=old["filename"], tofile=titanium["filename"], lineterm=""), sep="\n", flush=True)
    require(before == after, "Titanium tooltip changed: reviewed activation is not valid")
    # TAIL injection needs the exact native target, including the void return.
    panel = "dev.ftb.mods.ftbquests.client.gui.quests.OtherButtonsPanelTop"
    body = method_with_descriptor(methods(mods/quests["filename"], panel), "addWidgets", "()V")
    require(any(re.search(r":\s+return\s*$", line) for line in body), "FTB toolbar has no native return")
    print("PASS candidate Titanium/FTB target descriptors and bounded call shape; runtime application not tested", flush=True)


def audit(mods):
    research = json.loads(MANIFEST.read_text())["research"]
    with tempfile.TemporaryDirectory(prefix="economy-provider-research-") as d:
        for slug, pair in research["pairs"].items():
            pin = tomllib.loads((LOCAL_LOCK/"mods"/(slug+".pw.toml")).read_text())
            candidate = mods/pin["filename"]
            require(file_hash(candidate) == pair["candidate_sha256"], "candidate SHA256 mismatch: "+slug)
            fetch(pair["old"], Path(d))
            baseline = Path(d)/pair["old"]["filename"]
            old = members(baseline, lambda n:n.endswith(".class"))
            new = members(candidate, lambda n:n.endswith(".class"))
            class_delta = delta(old,new)
            require(counts(class_delta)==pair["expected_class_delta"], "class census drift: "+slug)
            classes = set()
            for src in pair["source"]:
                classes |= direct_classes((JAVA/src).read_text(),pair["prefix"])
            unchanged_direct(old,new,classes)
            print("PASS exact direct Economy classes",slug,len(classes),*sorted(classes),sep="\n",flush=True)
            before,after=metadata(baseline),metadata(candidate)
            require(before.get("dependencies")==after.get("dependencies"),"native dependency declarations changed: "+slug)
            print("PASS native dependency declaration equality",slug,flush=True)
            recipe = lambda n:n.startswith("data/") and "/recipe/" in n and n.endswith(".json")
            recipes=delta(members(baseline,recipe),members(candidate,recipe))
            if slug=="neovitae":
                require(not (recipes["changed"] or recipes["added"] or recipes["removed"]),"Neo Vitae recipe data changed")
            print("Economy review recipe delta",slug,json.dumps(recipes,sort_keys=True),flush=True)
            if slug=="neovitae":
                clazz="com.breakinblocks.neovitae.common.blockentity.AthanorBlockEntity"
                a,b=methods(baseline,clazz),methods(candidate,clazz)
                changed=changed_methods(a,b)
                require(bool(changed),"expected changed Athanor implementation missing")
                print("REVIEW Athanor native changed methods",json.dumps(changed),flush=True)
                # Print only changed method member references. This is a
                # bounded diagnostic for semantic review, not a runtime proof.
                for name in changed:
                    def refs(lines):
                        return {l.split("//",1)[1].strip() for l in lines if "//" in l and ("Method " in l or "Field " in l)}
                    added=sorted(refs(b.get(name,[]))-refs(a.get(name,[])))
                    removed=sorted(refs(a.get(name,[]))-refs(b.get(name,[])))
                    print("Athanor reference delta",name,json.dumps({"added":added,"removed":removed},sort_keys=True),flush=True)
                    if "tryDisenchant(" in name:
                        print("REVIEW Athanor disenchant bytecode delta",
                              *difflib.unified_diff(a.get(name, []), b.get(name, []),
                                                   fromfile="baseline", tofile="candidate", lineterm=""),
                              sep="\n", flush=True)
            print("PASS byte-identical direct class contract",slug,counts(class_delta),flush=True)
        audit_display_targets(mods, Path(d))
    print("TYPE A: direct class/recipe evidence only; changed execution and installed recipe behavior still require review.")

if __name__=="__main__":
    if len(sys.argv)!=2:
        raise SystemExit("usage: audit_magic_provider_delta.py <verified-provider-dir>")
    audit(Path(sys.argv[1]).resolve(strict=True))
