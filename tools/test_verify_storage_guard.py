import unittest
import verify_storage_guard as check

class StorageGuardTests(unittest.TestCase):
    def test_policy_rejects_missing_component_or_fail_open_branch(self):
        embedded = ["    descriptor: (" + check.STACK + ")Z",
                    "Field DataComponents.CONTAINER:", "Field DataComponents.BUNDLE_CONTENTS:",
                    "Method ItemContainerContents.stream:", "Method BundleContents.isEmpty:"]
        held = ["    descriptor: (" + check.INFO + ")Z",
                "10: invokestatic # // Method hasEmbeddedItems:",
                "13: ifeq 18", "16: iconst_1", "17: ireturn"]
        def table(e, h):
            return {"static boolean hasEmbeddedItems(net.minecraft.world.item.ItemStack);": e,
                    "public static boolean held(moze_intel.projecte.api.ItemInfo);": h}
        check.verify_policy(table(embedded, held))
        for i in range(1, len(embedded)):
            with self.assertRaises(ValueError):
                check.verify_policy(table(embedded[:i] + embedded[i+1:], held))
        for bad in (held[:1], [x.replace("iconst_1","iconst_0") for x in held]):
            with self.assertRaises(ValueError):
                check.verify_policy(table(embedded, bad))

    def test_native_pouch_bridge_and_optional_gate(self):
        bridge = ["    descriptor: (" + check.STACK + ")Z", "PetalPouchItem",
                  "FlowerPouchItem", "String Items", "isMiniHandbag:",
                  "ItemNBTHelper.getTagCopy:", "CompoundTag.get:", "ListTag",
                  "ItemStackSerialization.write:", "ItemStack.EMPTY:", "equals:"]
        policy = ["    descriptor: (" + check.INFO + ")Z", "String botania",
                  "ModList.isLoaded:", "BotaniaPouchState.held:", "ifeq 15",
                  "iconst_1", "ireturn"]
        handbag = ["    descriptor: (" + check.STACK + ")Z",
                   "velrondevs.extrabotany.common.item.MiniHandbagItem", "Class.getSuperclass:", "Class.getName:"]
        def run(b, p, h=handbag):
            check.verify_botania({"static boolean held(net.minecraft.world.item.ItemStack);": b,
                                  "private static boolean isMiniHandbag(net.minecraft.world.item.ItemStack);": h},
                                 {"public static boolean held(moze_intel.projecte.api.ItemInfo);": p})
        run(bridge, policy)
        for i in range(1, len(bridge)):
            with self.assertRaises(ValueError):
                run(bridge[:i] + bridge[i+1:], policy)
        with self.assertRaises(ValueError):
            run(bridge, policy[:1] + policy[2:])
        for i in range(1, len(handbag)):
            with self.assertRaises(ValueError):
                run(bridge, policy, handbag[:i] + handbag[i+1:])

    def test_both_mixin_paths_must_check_before_projection(self):
        body = ["    descriptor: (" + check.INFO + check.CALLBACK + ")V",
                "3: invokestatic # // Method StoredResourcePolicy.held:",
                "6: ifeq 15", "10: invokevirtual # // Method CallbackInfoReturnable.setReturnValue:",
                "15: invokestatic # // Method UpgradeProjection.inspect:"]
        a = "private static void tmm$keepUnknownFilledState(moze_intel.projecte.api.ItemInfo, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable);"
        b = a.replace("keepUnknown", "denyUnknown")
        check.verify_mixin({a: body, b: body})
        for bad in (body[:2] + body[4:], body[:1] + body[4:] + body[1:4]):
            with self.assertRaises(ValueError):
                check.verify_mixin({a: body, b: bad})

if __name__ == "__main__":
    unittest.main()
