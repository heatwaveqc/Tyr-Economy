#!/usr/bin/env python3
"""Economy's full product-owned CI/release validation; no game or pack checkout."""
import hashlib
import json
import pathlib
import subprocess
import sys
import tomllib
import zipfile
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[1]
if not __debug__:
    raise RuntimeError("Archive validation requires Python assertions enabled")


def run(*args):
    subprocess.run([sys.executable, *map(str, args)], cwd=ROOT, check=True)


def pinned_jar(mods, slug):
    pin = tomllib.loads((ROOT / 'dependencies/economy-source/mods' / (slug + '.pw.toml')).read_text(encoding='utf-8'))
    return mods / pin['filename']


def candidate_evidence(mods):
    manifest = json.loads((ROOT / "dependencies/economy-source/provider-targets-20261204.json").read_text())
    for row in manifest["additional_validation_targets"] + manifest["staged_refresh"]["selected"]:
        jar = pinned_jar(mods, row["slug"])
        assert jar.name == row["filename"]
        for algorithm, expected in row["hashes"].items():
            with jar.open("rb") as stream:
                assert hashlib.file_digest(stream, algorithm).hexdigest() == expected, row["slug"]
        with jar.open("rb") as stream:
            actual = hashlib.file_digest(stream, "sha256").hexdigest()
        print("PASS candidate bytes", row["slug"], jar.name, "sha256", actual, flush=True)


def static(mods):
    candidate_evidence(mods)
    run("tools/audit_magic_provider_delta.py", str(mods))
    # All former custom CI checks, including the complete Python discovery
    # suite (formerly partially repeated in a separate step).
    run("tools/verify_converter_contract.py")
    run("-m", "unittest", "discover", "-s", "tools", "-p", "test_*.py", "-v")
    run("tools/audit_goety_remainder_abi.py", str(mods))
    run("tools/audit_portable_anvil_abi.py", str(mods))
    run("tools/audit_portable_storage.py")
    run("tools/audit_portable_storage_abi.py", str(mods))
    run("tools/audit_native_emc_link_offline.py", str(mods) + "/projectexpansion-1.21.1-1.0.6.jar")
    run("tools/audit_repair_talisman_charm.py", str(mods) + "/ProjectE-1.21.1-PE1.1.0.jar", str(mods) + "/Apotheosis-1.21.1-8.9.0.jar")
    run("tools/audit_potion_charm_recipe.py", str(mods) + "/Apotheosis-1.21.1-8.9.0.jar")
    run("tools/audit_multidose_flask_consumers.py", pinned_jar(mods, "irons-spells-n-spellbooks"), pinned_jar(mods, "occultism"), pinned_jar(mods, "neovitae"))
    run("tools/audit_valuation_hook_abi.py", str(mods))
    run("tools/audit_emc_denomination.py", str(mods))
    run("tools/audit_curious_scroll_abi.py", pinned_jar(mods, "curios"))
    run("tools/audit-op-converter.py", pinned_jar(mods, "projecte-energy-converters"))
    print("PASS Economy source, Python regressions and native provider ABI checks")


def evidence(mods, build):
    root = ROOT
    files = sorted((build/"test-results/test").glob("TEST-*.xml"))
    totals = {k: sum(int(ET.parse(p).getroot().get(k, "0")) for p in files) for k in ("tests", "failures", "errors", "skipped")}
    assert totals["tests"] >= 99 and not any(totals[k] for k in ("failures", "errors", "skipped")), totals
    assert any("ValuationProfilesTest" in p.name for p in files)
    jars = list((build/"libs").glob("*.jar"))
    assert len(jars) == 1, jars
    jar = jars[0]
    props = dict(line.split("=",1) for line in (root/"gradle.properties").read_text().splitlines() if "=" in line and not line.startswith("#"))
    assert jar.name == props["mod_id"]+"-"+props["mod_version"]+".jar"
    pin = json.loads((root/"dependencies/tyr-library.json").read_text())
    assert pin["version"] == "0.2.0"
    with zipfile.ZipFile(jar) as z:
        meta = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        assert [(row["modId"],row["version"]) for row in meta["mods"]] == [(props["mod_id"],props["mod_version"])]
        assert meta["license"] == "MIT" and z.testzip() is None
        required = [d for d in meta["dependencies"][props["mod_id"]] if d["modId"] == "tyr_library"]
        assert len(required) == 1 and required[0]["type"] == "required" and required[0]["versionRange"] == "[" + pin["version"] + "]" and required[0]["side"] == "BOTH"
        assert not any(n.startswith("io/github/heatwaveqc/tyr/library/") or n.lower().endswith(".jar") for n in z.namelist())
        retired = ["ApothicPersonalFilterMixin","EidolonPersonalFilterMixin","PortableEnchantingOpenMixin","PortableEnchantingLegacyMenuMixin","PortableEnchantingLegacyBooksMixin","PortableAnvilOpenMixin"] 
        config = json.loads(z.read("tmm_economy.mixins.json"))
        assert not set(retired).intersection(config["mixins"] + config["client"])
        assert "data/tmm_economy/recipe/arcane_discrimination.json" not in z.namelist()
        assert not {"improvableskills", "apothic_enchanting"}.intersection(d["modId"] for d in meta["dependencies"][props["mod_id"]])
        language = json.loads(z.read("assets/tmm_economy/lang/en_us.json"))
        reference = json.loads((root/"design/progression-transfer/en_us.json").read_text())
        assert not set(reference).intersection(language)
        # Original IDs remain stable; only Economy owns their active implementation.
        scrolls = json.loads(z.read("tyr_progression/curious_scroll_catalogue.json"))["entries"]
        assert len(scrolls) == 21 and len({e["slot"] for e in scrolls}) == 21
        assert "io/github/heatwaveqc/tmm/economy/runtime/curios/CuriousScrollRegistration.class" in z.namelist()
        assert "tmm_economy_curious_layout.mixins.json" in z.namelist()
        scroll_locale = json.loads(z.read("assets/tyr_curios/lang/en_us.json"))
        assert len(scroll_locale) == 27
        for entry in scrolls:
            assert "assets/tyr_progression/models/item/curious_scroll_" + entry["slot"] + ".json" in z.namelist()
            assert "item.tyr_progression.curious_scroll_" + entry["slot"] in scroll_locale
        assert z.read("assets/tyr_progression/textures/item/curious_scroll/parchment.png") == (root/"src/main/resources/assets/tyr_progression/textures/item/curious_scroll/parchment.png").read_bytes()
        for name in ("LICENSE","THIRD_PARTY_NOTICES.md","ASSET-CREDITS.md","BOTANIA-ASSET-LICENSE.md"):
            assert z.read(name) == (root/name).read_bytes()
            assert z.read("META-INF/"+name) == (root/name).read_bytes()
    run("tools/verify_storage_guard.py", "--module-jar", jar)
    run("tools/verify_client_dependency_closure.py", "--module-jar", jar,
        "--provider-jar", mods / "Jade-1.21.1-NeoForge-15.10.6.jar",
        "--pin", ROOT / "dependencies/economy-source/mods/jade.pw.toml")
    run("tools/verify_client_dependency_closure.py", "--module-jar", jar,
        "--provider-id", "titanium", "--provider-jar", pinned_jar(mods, "titanium"),
        "--pin", ROOT / "dependencies/economy-source/mods/titanium.pw.toml")
    print("PASS exact published Library, Economy JUnit, local JAR, notices and archive identity",
          json.dumps(dict(library=pin, junit=totals, jar=dict(name=jar.name,
              size=jar.stat().st_size, sha256=hashlib.sha256(jar.read_bytes()).hexdigest()))))


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "static":
        static(pathlib.Path(sys.argv[2]).resolve(strict=True))
    elif len(sys.argv) == 4 and sys.argv[1] == "evidence":
        evidence(pathlib.Path(sys.argv[2]).resolve(strict=True),
                 pathlib.Path(sys.argv[3]).resolve(strict=True))
    else:
        raise SystemExit("usage: verify_module_checks.py static <provider-dir> | evidence <provider-dir> <build-dir>")
