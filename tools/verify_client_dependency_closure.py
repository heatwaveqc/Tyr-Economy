#!/usr/bin/env python3
"""Fail-closed Economy client dependency closure against a pinned provider JAR.

Compare the *compiled* first-party NeoForge metadata to the provider's effective
loader-visible version, not the filename or a human-facing release number.
This audit handles exact Maven [version] ranges only; do not approximate open
Maven version ranges using Python lexical version comparisons.

No Minecraft launch or provider execution.
"""
from __future__ import annotations

import argparse
import hashlib
from pathlib import Path
import re
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PROVIDER = "jade"
CONSUMER = "tmm_economy"
MIXIN_TARGET = "snownee/jade/api/view/EnergyView.class"
CLIENT_TARGETS = {PROVIDER: MIXIN_TARGET,
                  "titanium": "com/hrznstudio/titanium/client/screen/addon/EnergyBarScreenAddon.class"}
EXACT = re.compile(r"^\[([0-9A-Za-z][0-9A-Za-z.+_-]*)\]$")
MANIFEST_VERSION_REF = "$" + "{file.jarVersion}"


class DependencyClosureError(ValueError):
    pass


def manifest_attrs(raw: bytes) -> dict[str, str]:
    """Read the main JAR manifest section, including continuation lines."""
    lines = raw.decode("utf-8", errors="strict").replace("\r\n", "\n").split("\n")
    attrs: dict[str, str] = {}
    current = None
    for line in lines:
        if not line:
            break
        if line.startswith(" "):
            if current is None:
                raise DependencyClosureError("Malformed JAR manifest continuation")
            attrs[current] += line[1:]
            continue
        if ": " not in line:
            raise DependencyClosureError("Malformed JAR manifest header")
        key, val = line.split(": ", 1)
        attrs[key] = val
        current = key
    return attrs


def actual_mod_version(provider: Path, *, check_mixin_target: bool = True, provider_id: str = PROVIDER) -> str:
    if provider_id not in CLIENT_TARGETS:
        raise DependencyClosureError("Unsupported reviewed client provider: " + provider_id)
    if not provider.is_file() or not zipfile.is_zipfile(provider):
        raise DependencyClosureError("Missing or non-JAR client provider")
    with zipfile.ZipFile(provider) as jar:
        try:
            meta = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        except (KeyError, tomllib.TOMLDecodeError, UnicodeError) as exc:
            raise DependencyClosureError("Unparseable client provider mod metadata") from exc
        versions = [mod.get("version") for mod in meta.get("mods", [])
                    if mod.get("modId") == provider_id]
        if len(versions) != 1 or not isinstance(versions[0], str):
            raise DependencyClosureError("Missing or duplicated client native version declaration")
        version = versions[0]
        if version == MANIFEST_VERSION_REF:
            try:
                version = manifest_attrs(jar.read("META-INF/MANIFEST.MF")).get("Implementation-Version")
            except (KeyError, UnicodeError) as exc:
                raise DependencyClosureError("Client provider declares file.jarVersion without JAR manifest") from exc
        if not isinstance(version, str) or not re.fullmatch(r"[0-9A-Za-z][0-9A-Za-z.+_-]*", version):
            raise DependencyClosureError("Client provider effective mod version is missing or unsafe")
        if check_mixin_target and CLIENT_TARGETS[provider_id] not in jar.namelist():
            raise DependencyClosureError("Missing Economy client target class: " + CLIENT_TARGETS[provider_id])
        return version


def verify_pinned_bytes(provider: Path, pin_path: Path) -> None:
    pin = tomllib.loads(pin_path.read_text(encoding="utf-8"))
    if pin.get("filename") != provider.name or pin.get("side") not in ("both", "client"):
        raise DependencyClosureError("Client JAR does not match the selected Packwiz filename/side")
    digest = pin.get("download", {})
    algo, value = digest.get("hash-format"), digest.get("hash")
    if algo not in ("sha1", "sha256", "sha512") or not isinstance(value, str):
        raise DependencyClosureError("Unsupported Packwiz client digest")
    with provider.open("rb") as stream:
        actual = hashlib.file_digest(stream, algo).hexdigest()
    if actual != value.lower():
        raise DependencyClosureError("client provider differs from hash-verified pinned bytes")


def check_client_optional_present(
        dependencies: dict, provider_id: str, version: str | None
) -> str:
    """Exactly one client-optional dependency; if installed, match its exact bound.

    Complex Maven ranges with commas/open bounds are intentionally unsupported
    by this *narrow* audit. We do not claim general Maven ordering semantics.
    """
    rows = [x for x in dependencies.get(CONSUMER, []) if x.get("modId") == provider_id]
    if len(rows) != 1:
        raise DependencyClosureError(f"Expected exactly one {provider_id} dependency entry")
    row = rows[0]
    if (row.get("type"), row.get("side"), row.get("ordering")) != ("optional", "CLIENT", "AFTER"):
        raise DependencyClosureError(f"{provider_id} dependency lost optional/client/AFTER semantics")
    spec = row.get("versionRange")
    bound = EXACT.fullmatch(spec) if isinstance(spec, str) else None
    if not bound:
        raise DependencyClosureError(f"{provider_id} requires reviewed exact Maven [version] range")
    if version is None:
        return "optional-absent"
    if bound.group(1) != version:
        raise DependencyClosureError(
            f"{provider_id} optional but installed: Economy requires {spec}, effective provider version [{version}]"
        )
    return "matched"


def verify(module_jar: Path, provider_jar: Path | None, pin_path: Path | None = None,
           *, provider_id: str = PROVIDER) -> str:
    if provider_id not in CLIENT_TARGETS:
        raise DependencyClosureError("Unsupported reviewed client provider: " + provider_id)
    if not module_jar.is_file() or not zipfile.is_zipfile(module_jar):
        raise DependencyClosureError("Missing or non-JAR first-party Economy artifact")
    with zipfile.ZipFile(module_jar) as jar:
        try:
            meta = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        except (KeyError, tomllib.TOMLDecodeError, UnicodeError) as exc:
            raise DependencyClosureError("Unparseable compiled Economy metadata") from exc
        if [mod.get("modId") for mod in meta.get("mods", [])] != [CONSUMER]:
            raise DependencyClosureError("Wrong packaged first-party Economy mod ID")
    if provider_jar is None:
        if pin_path is not None:
            raise DependencyClosureError("Pinned client provider is selected but the provider JAR is missing")
        version = None
    else:
        if pin_path is not None:
            verify_pinned_bytes(provider_jar, pin_path)
        version = actual_mod_version(provider_jar, provider_id=provider_id)
    return check_client_optional_present(meta.get("dependencies", {}), provider_id, version)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--module-jar", type=Path, required=True)
    parser.add_argument("--provider-jar", type=Path, required=True)
    parser.add_argument("--provider-id", choices=sorted(CLIENT_TARGETS), default=PROVIDER)
    parser.add_argument("--pin", type=Path)
    args = parser.parse_args()
    pin = args.pin or ROOT / ("dependencies/economy-source/mods/" + args.provider_id + ".pw.toml")
    result = verify(args.module_jar, args.provider_jar, pin, provider_id=args.provider_id)
    if result != "matched":
        raise DependencyClosureError("Selected client provider is present but closure is not confirmed")
    print("PASS: compiled Economy optional CLIENT", args.provider_id, "range matches effective, hash-verified",
          actual_mod_version(args.provider_jar, provider_id=args.provider_id), "from the exact pinned provider JAR")


if __name__ == "__main__":
    main()
