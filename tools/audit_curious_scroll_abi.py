#!/usr/bin/env python3
"""Exact current Curios provider ABI for migrated scroll redemption and layout.
Source-level evidence only: no game or Mixin execution.
"""
import hashlib
import sys
import tomllib
from pathlib import Path
from audit_valuation_hook_abi import methods, require_method

ROOT = Path(__file__).resolve().parents[1]
BASE = "top.theillusivec4.curios."
LIVING = "Lnet/minecraft/world/entity/LivingEntity;"
TAG = "Lnet/minecraft/nbt/CompoundTag;"

def verify(jar):
    pin = tomllib.loads((ROOT / "dependencies/economy-source/mods/curios.pw.toml").read_text())
    assert jar.name == pin["filename"]
    assert hashlib.file_digest(jar.open("rb"), pin["download"]["hash-format"]).hexdigest() == pin["download"]["hash"]
    targets = {
        "api.CuriosApi": [("getCuriosInventory", "(" + LIVING + ")Ljava/util/Optional;"),
                         ("getEntitySlots", "(" + LIVING + ")Ljava/util/Map;")],
        "api.type.capability.ICuriosItemHandler": [("getStacksHandler", "(Ljava/lang/String;)Ljava/util/Optional;"),
                                                    ("getWearer", "()" + LIVING)],
        "api.type.inventory.ICurioStacksHandler": [
            ("isVisible", "()Z"), ("getSlots", "()I"), ("getModifiers", "()Ljava/util/Map;"),
            ("getPermanentModifiers", "()Ljava/util/Set;"),
            ("addPermanentModifier", "(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"),
            ("removeModifier", "(Lnet/minecraft/resources/ResourceLocation;)V")],
        "api.type.ISlotType": [("writeNbt", "()" + TAG), ("getIdentifier", "()Ljava/lang/String;"),
                               ("getSize", "()I"), ("getOrder", "()I"), ("useNativeGui", "()Z")],
        "common.slottype.SlotType": [("from", "(" + TAG + ")Ltop/theillusivec4/curios/common/slottype/SlotType;")],
        "common.data.CuriosEntityManager": [("getEntitySlots", "(Lnet/minecraft/world/entity/EntityType;)Ljava/util/Map;")],
    }
    for suffix, checks in targets.items():
        cls = BASE + suffix
        found = methods(jar, cls)
        for name, desc in checks:
            require_method(found, cls, name, desc)
    cls = BASE + "common.capability.CurioInventory"
    found = methods(jar, cls)
    init = [(name, desc) for name, desc in found if name == "init"]
    if len(init) != 1 or not init[0][1].startswith("(L") or not init[0][1].endswith(";)V") or init[0][1].count(";") != 1:
        raise ValueError("Unexpected CurioInventory.init ABI: " + str(init))
    require_method(found, cls, *init[0])
    print("PASS exact Curios layout and permanent modifier ABI", flush=True)

if __name__ == "__main__":
    verify(Path(sys.argv[1]))
