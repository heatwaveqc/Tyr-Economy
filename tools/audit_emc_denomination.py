#!/usr/bin/env python3
"""Exact pinned provider denomination surface inventory; no mod execution.
Reports candidate classes and native mapping/quantization paths for #12.
A census is not proof of complete coverage or compatible injection.
"""
import json
import re
import subprocess
import sys
import zipfile
from pathlib import Path
from audit_valuation_hook_abi import PE, EXP, verify_pin, methods, require_method

SURFACES = {
    "mapping": (b"EMCMappingHandler", b"IMappingCollector", b"setValueBefore", b"setValueAfter", b"addConversion", b"CustomEMC", b"Fraction", b"BigFraction"),
    "generation": (b"Collector", b"Relay", b"emcPerTick", b"emcGen", b"getEmcGen", b"getGeneration"),
    "storage": (b"getStoredEmc", b"getEMC", b"getEmc", b"setEmc", b"getMaxEmc", b"getMaximumEmc", b"maxEmc", b"KleinStar"),
    "conversion": (b"getSellValue", b"getEmcValue", b"reverseRatio", b"emcPerEnergy", b"energyPerEmc"),
    "fixed_cost_candidates": (b"consumeFuel", b"hasEmc", b"removeFractionalEMC", b"consumePlayerFuel", b"getEmcPerTick", b"infiniteFuelCost", b"infiniteSteakCost", b"getCost", b"getEMCPerDurability"),
    "persistence": (b"CompoundTag", b"serializeNBT", b"deserializeNBT", b"saveAdditional", b"loadAdditional"),
}
FOCUS = re.compile(r"(EMCMappingHandler|.*MappingCollector.*|.*GraphMapper.*|.*CustomEMC.*|.*APICustomEMC.*|.*Default.*EMC.*|.*Default.*Mapper.*|.*Fraction.*|.*EMCMapper.*|.*CollectorBlockEntity.*|.*RelayBlockEntity.*|.*KleinStar.*|.*Config.*|.*EMCStorage.*|.*EmcStorage.*)$")


# Validate the actual literal selector and invocation in the production annotation.
# Deliberately support only an exact name + JVM descriptor for this pinned hook,
# not glob/regex approximations of Mixin selector semantics.
FLIGHT_MIXIN = Path(__file__).resolve().parents[1] / "src/main/java/io/github/heatwaveqc/tmm/economy/mixin/DenominationInternalAbilitiesMixin.java"
FLIGHT_CLASS = "moze_intel.projecte.handlers.InternalAbilities"
FLIGHT_CALL = "moze_intel/projecte/gameObjs/items/ItemPE.hasEmc:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z"


def verify_flight_selector(table, source):
    annotation = re.search(
        r'@ModifyArg\(\s*method\s*=\s*"([^"]+)"\s*,\s*'
        r'at\s*=\s*@At\(\s*value\s*=\s*"INVOKE"\s*,\s*target\s*=\s*"([^"]+)"\s*\)\s*,'
        r'\s*index\s*=\s*2\s*,\s*require\s*=\s*1\s*,\s*expect\s*=\s*1\s*,\s*allow\s*=\s*1\s*,\s*remap\s*=\s*false\s*\)',
        source)
    if annotation is None:
        raise ValueError("Missing reviewed exact flight-cost ModifyArg contract")
    selector, target = annotation.groups()
    match = re.fullmatch(r'(lambda\$shouldPlayerFly\$\d+)(\([^)]*\)Z)', selector)
    if match is None:
        raise ValueError("Flight selector must be a literal name and descriptor: " + selector)
    name, descriptor = match.groups()
    # Preserve the actual native flight affordability path, not merely any
    # similarly named synthetic method.
    candidates = [key for key, body in table.items()
                  if key[0].startswith("lambda$shouldPlayerFly$") and FLIGHT_CALL in body]
    if candidates != [(name, descriptor)]:
        raise ValueError("Flight selector does not resolve uniquely to native affordability: " + selector)
    expected_target = "Lmoze_intel/projecte/gameObjs/items/ItemPE;hasEmc(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z"
    if target != expected_target:
        raise ValueError("Flight invocation target differs from reviewed native call: " + target)
    require_method(table, FLIGHT_CLASS, name, descriptor, ((FLIGHT_CALL, 1),))


def verify_graph_ingress(jar):
    collector = "moze_intel.projecte.emc.collector.LongToBigFractionCollector"
    found = methods(jar, collector)
    for name in ("setValueBefore", "setValueAfter"):
        require_method(found, collector, name, "(Ljava/lang/Object;Ljava/lang/Long;)V",
            (("IExtendedMappingCollector." + name + ":(Ljava/lang/Object;Ljava/lang/Comparable;)V", 1),))
    handler = "moze_intel.projecte.emc.EMCMappingHandler"
    require_method(methods(jar, handler), handler, "map",
        "(Lnet/minecraft/server/ReloadableServerResources;Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/server/packs/resources/ResourceManager;)V",
        (("MappingConfig.usePregenerated:()Z", 1),))
    helper = "moze_intel.projecte.utils.EMCHelper"
    require_method(methods(jar, helper), helper, "getEMCPerDurability",
        "(Lnet/minecraft/world/item/ItemStack;)J",
        (("IEMCProxy.getValue:(Lnet/minecraft/world/item/ItemStack;)J", 1),
         ("Math.ceil:(D)D", 1), ("Math.max:(JJ)J", 1)))
    # Read(false) must not deserialize a stale unit-denominated map.
    cache = "moze_intel.projecte.emc.pregenerated.PregeneratedEMC"
    read_desc = "(Lnet/minecraft/core/HolderLookup$Provider;Ljava/nio/file/Path;Z)Ljava/util/Optional;"
    cache_methods = methods(jar, cache)
    require_method(cache_methods, cache, "read", read_desc,
        (("PECodecHelper.readFromFile:", 1), ("Optional.empty:()Ljava/util/Optional;", 1)))
    read = cache_methods[("read", read_desc)]
    if not re.search(r"(?m)^\s*0:\s+iload_2\s*\n\s*1:\s+ifeq\s+22\s*$", read):
        raise ValueError("Unverified pregenerated cache false branch")
    if not re.search(r"(?m)^\s*22:\s+invokestatic.*Optional.empty:", read):
        raise ValueError("Pregenerated cache false branch does not return empty")
    repair = "moze_intel.projecte.gameObjs.customRecipes.RecipesCovalenceRepair"
    require_method(methods(jar, repair), repair, "findIngredients",
        "(Lnet/minecraft/world/item/crafting/CraftingInput;)Lmoze_intel/projecte/gameObjs/customRecipes/RecipesCovalenceRepair$RepairTargetInfo;",
        (("LongStream.sum:()J", 1),))
    cmd = "moze_intel.projecte.network.commands.SetEmcCMD"
    cmd_desc = "(Lcom/mojang/brigadier/context/CommandContext;Lmoze_intel/projecte/api/nss/NSSItem;J)I"
    require_method(methods(jar, cmd), cmd, "setEmc", cmd_desc,
        (("CustomEMCParser.addToFile:(Lmoze_intel/projecte/api/nss/NSSItem;J)V", 1),))
    for entry in ("lambda$register$1", "lambda$register$2", "lambda$register$3"):
        require_method(methods(jar, cmd), cmd, entry,
            "(Lcom/mojang/brigadier/context/CommandContext;)I",
            (("setEmc:" + cmd_desc, 1),))
    print("PASS repair mapped-value and budget boundaries, base custom EMC command ingress and pregenerated cache false branch")
    for cls, selectors in (
        ("moze_intel.projecte.gameObjs.EnumCollectorTier", (("getGenRate","()J"),("getStorage","()J"))),
        ("moze_intel.projecte.gameObjs.EnumRelayTier", (("getChargeRate","()J"),("getStorage","()J"))),
        ("moze_intel.projecte.gameObjs.items.KleinStar", (("getMaximumEmc","(Lnet/minecraft/world/item/ItemStack;)J"),)),
    ):
        found = methods(jar, cls)
        for name, descriptor in selectors:
            require_method(found, cls, name, descriptor)
    for tier in ("MK1", "MK2", "MK3"):
        relay = "moze_intel.projecte.gameObjs.block_entities.Relay" + tier + "BlockEntity"
        require_method(methods(jar, relay), relay, "getBonusToAdd", "()D")
    furnace = "moze_intel.projecte.gameObjs.block_entities.DMFurnaceBlockEntity"
    found = methods(jar, furnace)
    tick = "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lmoze_intel/projecte/gameObjs/block_entities/DMFurnaceBlockEntity;)V"
    for name, desc, constant, count in (
        ("getEmcInsertLimit","()J",2,1), ("tickServer",tick,2,4),
        ("DMFurnaceBlockEntity","(Lmoze_intel/projecte/gameObjs/registration/impl/BlockEntityTypeRegistryObject;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)V",64,1),
    ):
        # javap constructor headers use the qualified class name but the
        # methods parser records its final simple name.
        require_method(found, furnace, name, desc)
        actual = len(re.findall(r"(?m)^\s*\d+:\s+ldc2_w\s+.*// long " + str(constant) + r"l$", found[(name,desc)]))
        if actual != count:
            raise ValueError(f"Furnace absolute EMC constant {name}: expected {count}, got {actual}")
    watch = "moze_intel.projecte.gameObjs.items.rings.TimeWatch"
    require_method(methods(jar, watch), watch, "getEmcPerTick", "(I)D")
    # Native item calls verified in 47481434239, not a shared consumeFuel hook.
    for item, name, desc, calls in (
        ("DestructionCatalyst", "useOn", "(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;", (("consumeFuel:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z", 1),)),
        ("VolcaniteAmulet", "useOn", "(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;", (("consumeFuel:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z", 1),)),
        ("HyperkineticLens", "shootProjectile", "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Z", (("consumeFuel:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z", 1),)),
        ("rings.BodyStone", "inventoryTick", "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;IZ)V", (("consumeFuel:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z", 1), ("removeEmc:(Lnet/minecraft/world/item/ItemStack;J)V", 1),)),
        ("rings.SoulStone", "inventoryTick", "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;IZ)V", (("consumeFuel:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z", 1), ("removeEmc:(Lnet/minecraft/world/item/ItemStack;J)V", 1),)),
        ("rings.LifeStone", "inventoryTick", "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;IZ)V", (("consumeFuel:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z", 1), ("removeEmc:(Lnet/minecraft/world/item/ItemStack;J)V", 2),)),
        ("rings.HarvestGoddess", "inventoryTick", "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;IZ)V", (("hasEmc:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z", 1), ("removeEmc:(Lnet/minecraft/world/item/ItemStack;F)V", 1),)),
        ("rings.Ignition", "inventoryTick", "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;IZ)V", (("hasEmc:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z", 1), ("removeEmc:(Lnet/minecraft/world/item/ItemStack;F)V", 1),)),
        ("rings.SWRG", "tick", "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)V", (("hasEmc:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z", 1), ("removeEmc:(Lnet/minecraft/world/item/ItemStack;F)V", 1),)),
    ):
        cls = "moze_intel.projecte.gameObjs.items." + item
        require_method(methods(jar, cls), cls, name, desc, calls)
    # Archangel Smite must keep the mapped arrow value, without denomination again.
    arrow = "moze_intel.projecte.gameObjs.items.rings.ArchangelSmite"
    candidates = [(key, body) for key, body in methods(jar, arrow).items()
                  if "consumeFuel:" in body and "IEMCProxy.getValue:" in body]
    if len(candidates) != 1 or "Items.ARROW:" not in candidates[0][1]:
        raise ValueError("Unverified mapped arrow fuel path")
    # Source-aligned projectile costs; exact bytecode gate before activation.
    for entity, name, desc, token in (
        ("EntityFireProjectile", "onHitEntity", "(Lnet/minecraft/world/phys/EntityHitResult;)V", "consumeFuel:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z"),
        ("EntityLavaProjectile", "onHitBlock", "(Lnet/minecraft/world/phys/BlockHitResult;)V", "consumeFuel:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z"),
        ("EntityLavaProjectile", "onHitEntity", "(Lnet/minecraft/world/phys/EntityHitResult;)V", "consumeFuel:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z"),
        ("EntitySWRGProjectile", "onHitBlock", "(Lnet/minecraft/world/phys/BlockHitResult;)V", "consumeFuel:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z"),
        ("EntitySWRGProjectile", "onHitEntity", "(Lnet/minecraft/world/phys/EntityHitResult;)V", "consumeFuel:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z"),
        ("EntityMobRandomizer", "onHitEntity", "(Lnet/minecraft/world/phys/EntityHitResult;)V", "consumePlayerFuel:(Lnet/minecraft/world/entity/player/Player;J)J"),
    ):
        cls = "moze_intel.projecte.gameObjs.entity." + entity
        require_method(methods(jar, cls), cls, name, desc, ((token, 1),))
    verify_flight_selector(methods(jar, FLIGHT_CLASS), FLIGHT_MIXIN.read_text(encoding="utf-8"))
    print("PASS exact native denomination anchor, cache, PE tier/storage and fixed-cost hook cardinality; no runtime activation")


def verify_expansion_ingress(jar):
    prefix = "cool.furry.mc.neoforge.projectexpansion."
    cls = prefix + "util.Matter"
    found = methods(jar, cls)
    independent = ("getCollectorOutput", "getRelayBonus", "getRelayTransfer",
                   "getEMCLinkEMCLimit", "getPowerFlowerOutput")
    for name in independent:
        require_method(found, cls, name, "()Ljava/math/BigInteger;",
                       (("BigDecimal.toBigInteger:()Ljava/math/BigInteger;", 1),))
        body = found[(name, "()Ljava/math/BigInteger;")]
        for other in independent:
            if any(re.search(r"\binvoke\w*\b.*Method (?:[\w/$]+\.)?" + other + r":", line)
                   for line in body.splitlines()):
                raise ValueError("Nested scaled Matter entry point: " + name + " -> " + other)
    for name, desc, underlying in (
        ("getCollectorOutputForTicks", "(I)Ljava/math/BigDecimal;", "getCollectorOutput"),
        ("getRelayBonusForTicks", "(I)Ljava/math/BigInteger;", "getRelayBonus"),
        ("getRelayTransferForTicks", "(I)Ljava/math/BigInteger;", "getRelayTransfer"),
        ("getPowerFlowerOutputForTicks", "(I)Ljava/math/BigInteger;", "getPowerFlowerOutput"),
    ):
        require_method(found, cls, name, desc)
        if underlying + ":()Ljava/math/BigInteger;" not in found[(name, desc)]:
            raise ValueError("Uncovered derived rate: " + name)
    fuel = prefix + "util.Fuel"
    require_method(methods(jar, fuel), fuel, "getCollectorEMCLimit",
        "(Lcool/furry/mc/neoforge/projectexpansion/util/Matter;)J",
        (("Matter.getCollectorOutput:()Ljava/math/BigInteger;", 1),))
    flower = prefix + "block.entity.BlockEntityPowerFlower"
    require_method(methods(jar, flower), flower, "getMaximumEmcBigInteger", "()Ljava/math/BigInteger;")
    storage = prefix + "block.entity.BlockEntityEMC"
    star = prefix + "item.ItemStar"
    require_method(methods(jar, storage), storage, "getMaximumEmcBigInteger", "()Ljava/math/BigInteger;")
    require_method(methods(jar, star), star, "getMaximumEmc", "(Lnet/minecraft/world/item/ItemStack;)J")
    for kind, checks in (
        ("Fuel", (("getBurnTime", "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/RecipeType;)I"),
                  ("getCraftingRemainingItem", "(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))),
        ("Steak", (("use", "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResultHolder;"),
                   ("finishUsingItem", "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"))),
    ):
        item = prefix + "item.ItemInfinite" + kind
        table = methods(jar, item)
        for name, desc in checks:
            require_method(table, item, name, desc, (("BigInteger.valueOf:(J)Ljava/math/BigInteger;", 1),))
            if "infinite" + kind + "Cost:" not in table[(name, desc)]:
                raise ValueError("Unverified absolute configured cost: " + item + "." + name)
        tooltip = [key for key in table if key[0] == "appendHoverText"]
        if len(tooltip) != 1:
            raise ValueError("Ambiguous native tooltip " + item)
        require_method(table, item, *tooltip[0], (("EMCFormat.getComponent:(J)Lnet/minecraft/network/chat/MutableComponent;", 1),))
    teleport = prefix + "capability.CapabilityAlchemicalBookLocations$TeleportLocation"
    require_method(methods(jar, teleport), teleport, "getCost",
        "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/BlockPos;)I", (("Math.ceil:(D)D", 2),))
    player_cost = "TeleportLocation.getCost:(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)I"
    packet = prefix + "net.packets.to_server.PacketTeleportToLocation"
    packet_methods = methods(jar, packet)
    handle_desc = "(Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V"
    require_method(packet_methods, packet, "handle", handle_desc, ((player_cost, 1),))
    body = packet_methods[("handle", handle_desc)]
    if "BookError" not in body or body.index(player_cost) >= body.index("IKnowledgeProvider.setEmc:"):
        raise ValueError("Teleport overflow must be rejected inside native BookError handling before debit")
    screen = prefix + "gui.GUIAlchemicalBook"
    screen_methods = methods(jar, screen)
    location_desc = "Lcool/furry/mc/neoforge/projectexpansion/capability/CapabilityAlchemicalBookLocations$TeleportLocation;"
    require_method(screen_methods, screen, "canTeleport", "(" + location_desc + ")Z", ((player_cost, 1),))
    require_method(screen_methods, screen, "getTeleportationTooltip", "(" + location_desc + "Z)Lnet/minecraft/network/chat/Component;", ((player_cost, 1),))
    require_method(screen_methods, screen, "getItemStack", "()Lnet/minecraft/world/item/ItemStack;", (("getItemInHand:(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;", 1),))
    print("PASS exact Expansion base/derived rate, storage, fixed-cost and teleport caller contract; no runtime activation")


def scan(jar):
    if jar.name == PE:
        verify_graph_ingress(jar)
    else:
        verify_expansion_ingress(jar)
    with zipfile.ZipFile(jar) as z:
        groups = {key: [] for key in SURFACES}
        focus = []
        resources = []
        for name in sorted(z.namelist()):
            if name.endswith(".json") and "emc" in name.lower():
                resources.append(name)
            if not name.endswith(".class") or name.startswith("META-INF/"):
                continue
            data = z.read(name)
            cls = name.removesuffix(".class").replace("/", ".")
            for key, needles in SURFACES.items():
                if any(n in data for n in needles):
                    groups[key].append(cls)
            if any(n in data for n in SURFACES["fixed_cost_candidates"]) or FOCUS.fullmatch(cls.rsplit(".", 1)[-1]) or cls.rsplit(".", 1)[-1] in {
                "EnumCollectorTier", "EnumRelayTier", "CollectorMK1BlockEntity", "CollectorMK2BlockEntity", "CollectorMK3BlockEntity",
                "RelayMK1BlockEntity", "RelayMK2BlockEntity", "RelayMK3BlockEntity", "EmcBlockEntity",
                "BlockEntityCollector", "BlockEntityRelay", "BlockEntityPowerFlower", "BlockEntityEMC", "BlockEntityEMCLink", "BlockEntityCondenserMK3",
                "ItemCompressedCollector", "PowerFlowerCollector", "ItemMatterUpgrader", "BlockCollector", "BlockRelay", "BlockEMCLink",
                "Matter", "Fuel", "IRelay", "IRelayBigInteger", "BlockEntityEMCLink$EMCHandler", "BlockEntityEMCLink$ItemHandler", "BlockEntityEMCLink$FluidHandler",
                "DMFurnaceBlockEntity", "TimeWatch", "ItemPE", "EMCHelper", "PregeneratedEMC", "ItemStar", "ItemInfiniteFuel", "ItemInfiniteSteak", "CapabilityAlchemicalBookLocations$TeleportLocation", "PacketTeleportToLocation", "RecipesCovalenceRepair"} or (
                    jar.name == PE and "/command" in name.lower() and any(token in data for token in (b"CustomEMCParser", b"setCustomEMC", b"EMCMappingHandler"))):
                focus.append(cls)
        print("REVIEW denomination inventory", jar.name, json.dumps(groups), flush=True)
        print("REVIEW native EMC JSON members", jar.name, json.dumps(resources), flush=True)
        for name in resources:
            raw = z.read(name)
            if len(raw) <= 1200:
                print("REVIEW native EMC resource", name, raw.decode("utf-8", errors="replace"), flush=True)
        if jar.name == PE and not any(c.endswith(".EMCMappingHandler") for c in focus):
            raise ValueError("Missing exact PE mapping handler")
        for cls in focus:
            out = subprocess.run(["javap", "-p", "-s", "-c", "-classpath", str(jar), cls],
                                 capture_output=True, text=True, check=True, timeout=40).stdout
            # Include full handler, declarations for other candidates, and selected
            # method bodies where units or quantization may cross the native boundary.
            print("REVIEW denomination class", cls, flush=True)
            if cls.endswith((".EMCMappingHandler", ".Matter", ".Fuel", ".RelayMK1BlockEntity", ".RelayMK2BlockEntity", ".RelayMK3BlockEntity", ".KleinStar", ".DMFurnaceBlockEntity", ".ItemPE", ".EMCHelper", ".PregeneratedEMC", ".ItemStar", ".ItemInfiniteFuel", ".ItemInfiniteSteak", "$TeleportLocation", ".PacketTeleportToLocation", ".RecipesCovalenceRepair")) or (jar.name == PE and ".command" in cls.lower()):
                print(out, flush=True)
            elif cls.endswith((".CustomEMCMapper", ".CrTCustomEMCMapper")):
                print(out, flush=True)
                verbose = subprocess.run(["javap", "-v", "-p", "-classpath", str(jar), cls],
                                         capture_output=True, text=True, check=True, timeout=40).stdout
                print("REVIEW mapper method references", cls, flush=True)
                print("\n".join(line for line in verbose.splitlines()
                                if "REF_invoke" in line and ("setValue" in line or "forSelfAndEachElement" in line)), flush=True)
            else:
                chunks = re.split(r"(?m)(?=^  \S.*(?:;|\{)$)", out)
                for chunk in chunks:
                    if len(chunk.splitlines()) <= 3 or re.search(
                        r"setValueBefore|setValueAfter|addConversion|Fraction|longValue|intValue|"
                        r"getEmc|setEmc|EMC|emc|KleinStar|Collector|Relay|PowerFlower|BonusToAdd|consumeFuel|hasEmc|removeFractional|consumePlayerFuel|getCost|ToolHelper", chunk):
                        print(chunk[:14000], flush=True)


# Class-file reference census across the *already hash-verified compile
# provider directory*. A direct link is a candidate, not proof of economic
# use; reflection, scripts and the full downstream roster are separate.
PE_REFERENCES = (b"moze_intel/projecte/", b"cool/furry/mc/neoforge/projectexpansion/")
ECONOMIC_REFERENCES = (b"getEmc", b"getEMC", b"getValue", b"setEmc", b"setEMC",
                       b"extractEmc", b"insertEmc", b"consumeFuel", b"hasEmc",
                       b"removeEmc", b"consumePlayerFuel", b"setValueBefore",
                       b"setValueAfter", b"addConversion", b"getMaximumEmc",
                       b"getSellValue", b"emcCost", b"EMCMappingHandler")

def provider_invocation(line):
    """Match actual PE/Expansion method owners in javap instruction comments."""
    return bool(re.search(r"\binvoke\w*\b.*// (?:Interface)?Method (?:moze_intel/projecte/|cool/furry/mc/neoforge/projectexpansion/)", line))


def scan_addons(directory):
    roster = []
    for jar in sorted(directory.glob("*.jar")):
        if jar.name in (PE, EXP):
            continue
        referenced = []
        candidates = []
        with zipfile.ZipFile(jar) as z:
            for name in sorted(z.namelist()):
                if not name.endswith(".class") or name.startswith("META-INF/"):
                    continue
                data = z.read(name)
                if any(ref in data for ref in PE_REFERENCES):
                    cls = name.removesuffix(".class").replace("/", ".")
                    referenced.append(cls)
                    if any(ref in data for ref in ECONOMIC_REFERENCES):
                        candidates.append(cls)
        roster.append((jar.name, len(referenced), len(candidates)))
        if referenced:
            print("REVIEW addon references", jar.name, json.dumps(referenced), flush=True)
        for cls in referenced:
            direct = 0
            for (name, desc), body in methods(jar, cls).items():
                if any(provider_invocation(line) for line in body.splitlines()):
                    direct += 1
                    print("REVIEW addon direct invocation", jar.name, cls, name, desc, flush=True)
                    print(body, flush=True)
            print("REVIEW addon direct invocation count", jar.name, cls, direct, flush=True)
            if cls.rsplit(".", 1)[-1] in {"ChargedProtection", "EnergyEMC", "UpgradeRecipe"}:
                out = subprocess.run(["javap", "-p", "-s", "-c", "-classpath", str(jar), cls],
                                     capture_output=True, text=True, check=True, timeout=40).stdout
                print("REVIEW addon residual class", jar.name, cls, flush=True)
                print(out, flush=True)
    print("REVIEW addon roster [jar, PE references, economic candidates]", json.dumps(roster), flush=True)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: audit_emc_denomination.py <hash-verified-mods-dir>")
    directory = Path(sys.argv[1])
    for name in (PE, EXP):
        scan(verify_pin(directory, name))
    scan_addons(directory)
    print("TYPE A denomination census only: non-unit runtime activation remains held (#12).")
