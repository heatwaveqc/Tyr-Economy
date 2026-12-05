#!/usr/bin/env python3
"""Type-A review of frozen #954 conversion hooks in exact verified provider JARs.

Checks target descriptors and redirect cardinality; prints bytecode of relevant
native methods for call-site review. Does not execute providers or establish
Mixin application, output synchronization, or gameplay acceptance.
"""
from pathlib import Path
import hashlib
import re
import subprocess
import sys

PE = "ProjectE-1.21.1-PE1.1.0.jar"
EXP = "projectexpansion-1.21.1-1.0.6.jar"
PIN = {
    PE: ("sha1", "24fb5997727453a15e956522761a3f586e646c2a"),
    EXP: ("sha512", "97e832da2ca03309f4ef875b42a9250bba3798453f271f82b441e7c0bf739e103ee9f4274839b5e4d9a154a44167cc0f8169bd97ed37b3d16e7e09d34cfe3c85"),
}
ITEM = "Lmoze_intel/projecte/api/ItemInfo;"
STACK = "Lnet/minecraft/world/item/ItemStack;"
PLAYER = "Lnet/minecraft/world/entity/player/Player;"
BASE = "moze_intel.projecte."
EXT = "cool.furry.mc.neoforge.projectexpansion."


def verify_pin(directory, name):
    path = directory / name
    alg, expected = PIN[name]
    with path.open("rb") as f:
        if hashlib.file_digest(f, alg).hexdigest() != expected:
            raise ValueError(f"Unexpected exact JAR: {name}")
    return path


def methods(jar, cls):
    result = subprocess.run(["javap", "-p", "-s", "-c", "-classpath", str(jar), cls],
                            check=True, text=True, capture_output=True, timeout=60).stdout
    return parse_methods(result)


def parse_methods(result):
    # javap includes checked exceptions in source-like declarations, but
    # the JVM descriptor is unchanged. Split each method before its body.
    parts = re.split(r"(?m)(?=^  [^\s].*\([^\n]*\)(?: throws [^\n;]+)?;$)", result)
    found = {}
    for part in parts:
        header = re.match(r"^  .*?([\w$]+)\([^\n]*\)(?: throws [^\n;]+)?;\n\s+descriptor: (\S+)", part)
        if header:
            found[header.groups()] = part
    return found


def require_method(found, cls, name, descriptor, calls=()):
    body = found.get((name, descriptor))
    if body is None:
        raise ValueError(f"Missing reviewed target {cls}.{name}{descriptor}; got {list(found)}")
    for token, count in calls:
        matches = sum(token in line and re.match(r"\s*\d+:\s+invoke", line) is not None
                      for line in body.splitlines())
        if matches != count:
            raise ValueError(f"{cls}.{name}: expected {count} calls to {token}, got {matches}")
    print(f"PASS exact hook {cls}.{name}{descriptor}", flush=True)
    print(body, flush=True)


def audit(directory):
    pe, exp = (verify_pin(directory, n) for n in (PE, EXP))
    handle = "TransmutationInventory.handleKnowledge:(Lnet/minecraft/world/item/ItemStack;)V"
    add = "Util.addKnowledge:"
    targets = [
        (pe, BASE + "emc.components.DataComponentManager", [
            ("getPersistentInfo", "(" + ITEM + ")" + ITEM, ()),
            ("getEmcValue", "(" + ITEM + ")J", ())]),
        (pe, BASE + "impl.capability.KnowledgeImpl", [
            ("addKnowledge", "(" + ITEM + ")Z", ()),
            ("hasKnowledge", "(" + ITEM + ")Z", ()),
            ("getKnowledge", "()Ljava/util/Set;", ())]),
        (pe, BASE + "gameObjs.container.slots.transmutation.SlotOutput", [
            ("remove", "(I)" + STACK, ()),
            ("mayPickup", "(" + PLAYER + ")Z", ())]),
        (pe, BASE + "gameObjs.container.TransmutationContainer", [
            ("quickMoveStack", "(" + PLAYER + "I)" + STACK, ((handle, 1),))]),
        (pe, BASE + "gameObjs.block_entities.CondenserBlockEntity", [
            ("getLockInfo", "()" + ITEM, ())]),
        (exp, EXT + "gui.container.ContainerArcaneTransmutationTablet", [
            ("quickMoveStack", "(" + PLAYER + "I)" + STACK, ((handle, 1),))]),
        (exp, EXT + "block.entity.BlockEntityCondenserMK3$SidedHandler", [
            ("getLockInfo", "()" + ITEM, ())]),
    ]
    for jar, cls, checks in targets:
        found = methods(jar, cls)
        for name, descriptor, calls in checks:
            require_method(found, cls, name, descriptor, calls)
        if cls.endswith("ContainerArcaneTransmutationTablet"):
            # The redirect is name-selected in the existing mixin. Require
            # exactly one matching method and one invocation in that method.
            matches = [(name, desc) for name, desc in found if name == "clearCrafting"]
            if len(matches) != 1:
                raise ValueError(f"Ambiguous clearCrafting target: {matches}")
            require_method(found, cls, *matches[0], ((add, 1),))
    print("PASS scoped frozen valuation Mixin target descriptors and redirect cardinality; no game execution.")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: audit_valuation_hook_abi.py <hash-verified-mods-dir>")
    audit(Path(sys.argv[1]))
