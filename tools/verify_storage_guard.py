#!/usr/bin/env python3
"""Verify compiled mandatory storage policy and native component paths.

This is a bytecode contract check, not Minecraft bootstrap or proof of Mixin
application. It rejects regressions that relegate filled containers to an
optional ProjectE data component processor.
"""
import argparse
import subprocess
from pathlib import Path
from audit_magic_provider_delta import methods, method_with_descriptor, require

PACKAGE = "io.github.heatwaveqc.tmm.economy."
STACK = "Lnet/minecraft/world/item/ItemStack;"
INFO = "Lmoze_intel/projecte/api/ItemInfo;"
CALLBACK = "Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;"


def verify_policy(table):
    embedded = method_with_descriptor(table, "hasEmbeddedItems", "(" + STACK + ")Z")
    for token in ("DataComponents.CONTAINER:", "DataComponents.BUNDLE_CONTENTS:",
                  "ItemContainerContents.stream:", "BundleContents.isEmpty:"):
        require(any(token in line for line in embedded), "missing filled storage test: " + token)
    held = method_with_descriptor(table, "held", "(" + INFO + ")Z")
    calls = [i for i, line in enumerate(held) if "invokestatic" in line and "hasEmbeddedItems:" in line]
    require(len(calls) == 1, "mandatory policy must invoke embedded storage check exactly once")
    i = calls[0]
    require(any("ireturn" in line for line in held[i+1:i+5]),
            "filled embedded items must return before native valuation")
    require(any("iconst_1" in line for line in held[i+1:i+5]),
            "filled embedded items must be held, not accepted")


def verify_botania(bridge, policy):
    body = method_with_descriptor(bridge, "held", "(" + STACK + ")Z")
    for token in ("PetalPouchItem", "FlowerPouchItem", "String Items",
                  "isMiniHandbag:", "ItemNBTHelper.getTagCopy:", "CompoundTag.get:",
                  "ListTag", "ItemStackSerialization.write:", "ItemStack.EMPTY:",
                  "equals:"):
        require(any(token in line for line in body), "Botania pouch guard missing " + token)
    handbag = method_with_descriptor(bridge, "isMiniHandbag", "(" + STACK + ")Z")
    for token in ("velrondevs.extrabotany.common.item.MiniHandbagItem", "Class.getSuperclass:", "Class.getName:"):
        require(any(token in line for line in handbag), "optional handbag match missing " + token)
    held = method_with_descriptor(policy, "held", "(" + INFO + ")Z")
    calls = [i for i, line in enumerate(held) if "BotaniaPouchState.held:" in line]
    require(len(calls) == 1, "mandatory policy must call optional pouch bridge")
    i = calls[0]
    require(any("String botania" in line for line in held[max(0,i-8):i]),
            "Botania bridge must be provider gated")
    require(any("iconst_1" in line for line in held[i+1:i+5])
            and any("ireturn" in line for line in held[i+1:i+5]), "filled pouch must be held")


def verify_mixin(table):
    for name in ("tmm$keepUnknownFilledState", "tmm$denyUnknownFilledState"):
        body = method_with_descriptor(table, name, "(" + INFO + CALLBACK + ")V")
        held = [i for i, line in enumerate(body) if "invokestatic" in line and "StoredResourcePolicy.held:" in line]
        projection = [i for i, line in enumerate(body) if "UpgradeProjection.inspect:" in line]
        require(len(held) == len(projection) == 1 and held[0] < projection[0],
                "mandatory storage policy must precede projection: " + name)
        require(any("setReturnValue:" in line for line in body[held[0]:projection[0]]),
                "held storage must cancel native path: " + name)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--module-jar", type=Path, required=True)
    args = parser.parse_args()
    policy = methods(args.module_jar, PACKAGE + "StoredResourcePolicy")
    verify_policy(policy)
    verify_botania(methods(args.module_jar, PACKAGE + "BotaniaPouchState"), policy)
    verify_mixin(methods(args.module_jar, PACKAGE + "mixin.StoredResourceGuardMixin"))
    print("PASS packaged mandatory embedded storage guard before ProjectE valuation/knowledge projection")


if __name__ == "__main__":
    main()
