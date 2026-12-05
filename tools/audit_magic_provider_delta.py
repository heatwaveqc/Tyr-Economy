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

def normalize_javap_line(line):
    # Ignore constant-pool indices and alignment, not resolved operands,
    # branch targets, literal values or member names.
    instruction, marker, comment = line.partition("//")
    instruction = re.sub(r"#\d+", "#", instruction).rstrip()
    return instruction + (" // " + comment.lstrip() if marker else "")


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
            result[current].append(normalize_javap_line(line))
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


def audit_recipe_changes(baseline, candidate, changes, namespace):
    """Report native recipe content, including type transitions and additions.
    JSON equality is semantic equality of serialized data, not execution."""
    with zipfile.ZipFile(baseline) as old, zipfile.ZipFile(candidate) as new:
        for path in changes["changed"] + changes["added"] + changes["removed"]:
            before = json.loads(old.read(path)) if path in old.namelist() else None
            after = json.loads(new.read(path)) if path in new.namelist() else None
            if before != after:
                print("REVIEW", namespace, "recipe", path,
                      json.dumps({"old": before, "new": after}, sort_keys=True), flush=True)


def audit_execution_classes(baseline, candidate, old, new, label, simple_names):
    # Classpath inventory is explicit in the log. Do not claim unchanged
    # execution when an expected native implementation is absent.
    matched = sorted(n for n in set(old) | set(new)
                     if n.rsplit("/", 1)[-1].removesuffix(".class") in simple_names)
    print("REVIEW", label, "native execution class coverage", matched, flush=True)
    require(bool(matched), "no native execution class candidates: " + label)
    for name in matched:
        if name not in old or name not in new:
            print("REVIEW", label, "native execution class added/removed", name, flush=True)
            continue
        if old[name] == new[name]:
            print("PASS", label, "execution class byte identical", name, flush=True)
            continue
        clazz = name.removesuffix(".class").replace("/", ".")
        a, b = methods(baseline, clazz), methods(candidate, clazz)
        changed = changed_methods(a, b)
        print("REVIEW", label, "execution class changed", name, json.dumps(changed), flush=True)
        for declaration in changed:
            print("REVIEW", label, "execution method", declaration,
                  *difflib.unified_diff(a.get(declaration, []), b.get(declaration, []),
                                        fromfile="baseline", tofile="candidate", lineterm=""),
                  sep="\n", flush=True)


def audit_ars(mods, research_dir):
    old = {"filename": "ars_nouveau-1.21.1-5.13.5.jar",
           "download": {"hash-format": "sha1", "hash": "cdc946c63e1eb676f0e29e4640335c0ce68d7de3",
                        "mode": "metadata:curseforge"},
           "update": {"curseforge": {"project-id": 401955, "file-id": 9521184}}}
    pin = tomllib.loads((LOCAL_LOCK/"mods/ars-nouveau.pw.toml").read_text())
    fetch(old, research_dir)
    baseline, candidate = research_dir/old["filename"], mods/pin["filename"]
    require(file_hash(candidate) == "24cb2ec429f830428fb7d133c6240605431d3ea6dfa0a0e5dc513a0f52b22092",
            "Ars candidate bytes differ from reviewed target")
    old_classes = members(baseline, lambda n: n.endswith(".class"))
    new_classes = members(candidate, lambda n: n.endswith(".class"))
    classes = set()
    for src in ("ArsSourceMapper.java", "converter/SourceConverters.java"):
        classes |= direct_classes((JAVA/src).read_text(), "com.hollingsworth.arsnouveau")
    require(bool(classes), "empty Ars direct class inventory")
    for name in sorted(classes):
        require(name in old_classes and name in new_classes, "Ars direct class missing: " + name)
        print("REVIEW Ars direct class", name, "identical" if old_classes[name] == new_classes[name] else "changed", flush=True)
    audit_execution_classes(baseline, candidate, old_classes, new_classes, "Ars",
        ("ImbuementRecipe", "EnchantingApparatusRecipe", "GlyphRecipe", "SourceJar",
         "SourceJarTile", "BlockFillContents", "CapabilityRegistry", "ImbuementTile",
         "EnchantingApparatusTile", "ScribesTile", "ScribesTableTile", "SourceUtil"))
    recipe = lambda n: n.startswith("data/") and "/recipe/" in n and n.endswith(".json")
    changes = delta(members(baseline, recipe), members(candidate, recipe))
    print("REVIEW Ars recipe delta counts", counts(changes), flush=True)
    audit_recipe_changes(baseline, candidate, changes, "ars_nouveau")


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
            if slug=="botania-revived":
                audit_recipe_changes(baseline, candidate, recipes, "botania")
                audit_execution_classes(baseline, candidate, old, new, "Botania",
                    ("RunicAltarBlockEntity", "ManaPoolBlockEntity", "TerrestrialAgglomerationPlateBlockEntity",
                     "TerraPlateBlockEntity", "PureDaisyBlockEntity", "PetalApothecaryBlockEntity",
                     "RunicAltarTile", "ManaPoolTile", "TerraPlateTile", "PureDaisyTile", "PetalApothecaryTile"))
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
                    if name in a and name in b:
                        print("REVIEW Athanor method bytecode delta", name,
                              *difflib.unified_diff(a.get(name, []), b.get(name, []),
                                                   fromfile="baseline", tofile="candidate", lineterm=""),
                              sep="\n", flush=True)
            print("PASS byte-identical direct class contract",slug,counts(class_delta),flush=True)
        audit_display_targets(mods, Path(d))
        audit_ars(mods, Path(d))
    print("TYPE A: direct class/recipe evidence only; changed execution and installed recipe behavior still require review.")

if __name__=="__main__":
    if len(sys.argv)!=2:
        raise SystemExit("usage: audit_magic_provider_delta.py <verified-provider-dir>")
    audit(Path(sys.argv[1]).resolve(strict=True))
