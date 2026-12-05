#!/usr/bin/env python3
"""Read-only exact-pinned-JAR method/field audit for #16 portable storage.

Use only *already hash-verified* Economy CI classpath JARs. Never loads mod
classes, runs Minecraft, rewrites JARs, or claims Mixin application PASS.
"""
from pathlib import Path
import subprocess
import sys
import zipfile
import json

TARGETS = {
    "malum-1.21.1-1.8.2.jar": {
        "com.sammy.malum.common.data.component.pouch.MalumPouchContentsComponent$Mutable": (
            "tryInsert(net.minecraft.world.item.ItemStack)",
            "tryTransfer(net.minecraft.world.inventory.Slot, net.minecraft.world.entity.player.Player)",
        ),
    },
    "occultism-1.21.1-neoforge-1.227.0.jar": {
        "com.klikli_dev.occultism.common.container.satchel.StorageSatchelSlot": (
            "mayPlace(net.minecraft.world.item.ItemStack)",
        ),
    },
    "Botania-Revived-1.21.1-3.0.1-NeoForge.jar": {
        "velrondevs.botania.common.item.ItemBackedInventory": (
            "net.minecraft.world.item.ItemStack stack;",
            "setChanged()",
        ),
    },
    "ExtraBotany-1.21.1-1.0.4-NeoForge.jar": {
        "velrondevs.extrabotany.client.gui.handbag.MiniHandbagMenu": (
            "MiniHandbagMenu(int, net.minecraft.world.entity.player.Inventory, net.minecraft.world.item.ItemStack)",
            "quickMoveStack(net.minecraft.world.entity.player.Player, int)",
            "private static final int BAG_START = 4;",
            "private static final int BAG_END = 28;",
        ),
        "velrondevs.extrabotany.common.item.MiniHandbagItem": (
            "static final int SIZE = 24;",
            "overrideStackedOnOther(",
            "overrideOtherStackedOnMe(",
        ),
    },
}


def javap(jar: Path, cls: str, *, code: bool = False) -> str:
    args = ["javap", "-classpath", str(jar), "-p", "-constants"]
    if code:
        args.append("-c")
    args.append(cls)
    run = subprocess.run(args, text=True, capture_output=True, timeout=40, check=False)
    if run.returncode:
        raise RuntimeError(f"javap failed for {jar.name}!{cls}: {run.stderr.strip()}")
    return run.stdout


def audit_botania_payload(jar: Path) -> None:
    """Read actual item and block storage call sites, not only insertion ABI."""
    prefix = "velrondevs.botania."
    targets = ("common.helper.ItemNBTHelper",
               "common.item.ItemStackSerialization",
               "common.item.ItemBackedInventory",
               "common.item.PetalPouchItem",
               "common.item.PetalPouchItem$1",
               "common.item.FlowerPouchItem",
               "common.block.block_entity.PetalApothecaryBlockEntity",
               "common.block.PetalApothecaryBlock")
    for target in targets:
        body = javap(jar, prefix + target, code=True)
        if target == "common.helper.ItemNBTHelper":
            for token in ("getTagCopy(net.minecraft.world.item.ItemStack)", "DataComponents.CUSTOM_DATA:", "CustomData.copyTag:"):
                if token not in body:
                    raise ValueError("Botania raw storage snapshot ABI drift: " + token)
        if target == "common.item.ItemBackedInventory":
            for token in ("String Items", "ItemNBTHelper.getList:", "ItemNBTHelper.setList:", "ItemStackSerialization.write:"):
                if token not in body:
                    raise ValueError("Botania pouch storage contract drift: " + token)
        print("REVIEW Botania storage payload " + target, flush=True)
        print(body, flush=True)
    with zipfile.ZipFile(jar) as z:
        candidates = sorted(n for n in z.namelist() if n.endswith(".class") and
                            any(x in n.rsplit("/", 1)[-1].lower() for x in
                                ("datacomponent", "fluidhandler", "fluidstorage", "apothecary", "tankitem")))
        print("REVIEW Botania native payload/registration class inventory", json.dumps(candidates), flush=True)
        for n in candidates:
            if "datacomponent" not in n.rsplit("/", 1)[-1].lower() or "$" in n:
                continue
            print("REVIEW Botania component declarations " + n, flush=True)
            print(javap(jar, n.removesuffix(".class").replace("/", "."), code=True), flush=True)
    print("TYPE A storage payload inspection only: no native conversion or save behavior inferred.", flush=True)


def audit(dir_path: Path) -> None:
    if not dir_path.is_dir():
        raise ValueError(f"Missing verified JAR directory: {dir_path}")
    for jarname, classes in TARGETS.items():
        jar = dir_path / jarname
        if not jar.is_file():
            raise ValueError(f"Missing exact pinned JAR: {jarname}")
        for cls, expected in classes.items():
            signature = javap(jar, cls)
            for snippet in expected:
                if snippet not in signature:
                    raise AssertionError(f"{jarname}!{cls}: missing expected ABI: {snippet}")
            if cls.endswith("MiniHandbagItem"):
                code = javap(jar, cls, code=True)
                if "velrondevs/botania/common/item/ItemBackedInventory.\"<init>\":(Lnet/minecraft/world/item/ItemStack;I)V" not in code:
                    raise AssertionError("MiniHandbag no longer uses native Botania item-backed storage")
                print("REVIEW Extra Botany native handbag payload", code, sep="\n", flush=True)
            if cls.endswith("MiniHandbagMenu"):
                code = javap(jar, cls, code=True)
                if "net/minecraft/world/inventory/Slot" not in code:
                    raise AssertionError("MiniHandbagMenu no longer constructs vanilla Slots")
                if "MiniHandbagItem.getInventory" not in code:
                    raise AssertionError("MiniHandbagMenu no longer opens the expected item inventory")
            print(f"PASS source ABI {jarname}!{cls}", flush=True)
    audit_botania_payload(dir_path / "Botania-Revived-1.21.1-3.0.1-NeoForge.jar")
    print("PASS: exact-JAR signatures still match planned targeted hooks; "
          "does NOT establish Mixin application or gameplay safety.")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: audit_portable_storage_abi.py <hash-verified-mods-dir>")
    audit(Path(sys.argv[1]).resolve())
