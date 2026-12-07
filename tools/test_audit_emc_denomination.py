import unittest
from audit_valuation_hook_abi import parse_methods, require_method
from audit_emc_denomination import FLIGHT_CALL, FLIGHT_MIXIN, provider_invocation, verify_flight_selector


class AddonInvocationCensusTest(unittest.TestCase):
    def test_direct_provider_owners(self):
        for line in (
            "  12: invokeinterface #42 // InterfaceMethod moze_intel/projecte/api/capabilities/IKnowledgeProvider.getEmc:()Ljava/math/BigInteger;",
            "  15: invokestatic #21 // Method cool/furry/mc/neoforge/projectexpansion/util/Util.getDimension:()V",
            "  1: invokevirtual #7 // Method moze_intel/projecte/utils/EMCHelper.getEMCPerDurability:()J",
        ):
            self.assertTrue(provider_invocation(line), line)

    def test_noninvocations_and_unrelated_owners(self):
        for line in (
            "  1: getstatic #7 // Field moze_intel/projecte/api/proxy/IEMCProxy.INSTANCE:Ljava/lang/Object;",
            "  2: invokestatic #7 // Method other/Owner.use:(Lmoze_intel/projecte/Foo;)V",
            "  3: invokedynamic #7 // InvokeDynamic #0:use:()V",
        ):
            self.assertFalse(provider_invocation(line), line)


class JavapCheckedExceptionTest(unittest.TestCase):
    def test_checked_exception_methods_are_separate_and_required(self):
        output = """public class Example {
  private static int lambda$register$1(com.mojang.brigadier.context.CommandContext) throws com.mojang.brigadier.exceptions.CommandSyntaxException;
    descriptor: (Lcom/mojang/brigadier/context/CommandContext;)I
    Code:
       0: invokestatic #1 // Method setEmc:(J)I
       3: ireturn

  private static int lambda$register$2(com.mojang.brigadier.context.CommandContext) throws java.io.IOException, java.lang.Exception;
    descriptor: (Lcom/mojang/brigadier/context/CommandContext;)I
    Code:
       0: invokestatic #1 // Method setEmc:(J)I
       3: ireturn

  private static int unrelated();
    descriptor: ()I
    Code:
       0: iconst_0
       1: ireturn
}
"""
        found = parse_methods(output)
        desc = "(Lcom/mojang/brigadier/context/CommandContext;)I"
        self.assertEqual(set(found), {
            ("lambda$register$1", desc), ("lambda$register$2", desc),
            ("unrelated", "()I"),
        })
        for name in ("lambda$register$1", "lambda$register$2"):
            require_method(found, "Example", name, desc, (("setEmc:(J)I", 1),))
        with self.assertRaises(ValueError):
            require_method(found, "Example", "lambda$register$3", desc)
        with self.assertRaises(ValueError):
            require_method(found, "Example", "lambda$register$1", desc, (("setEmc:(J)I", 2),))


class FlightSelectorTest(unittest.TestCase):
    def setUp(self):
        self.source = FLIGHT_MIXIN.read_text(encoding="utf-8")
        self.name = "lambda$shouldPlayerFly$0"
        self.desc = "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)Z"
        self.body = "  16: invokestatic #314 // Method " + FLIGHT_CALL
        self.table = {(self.name, self.desc): self.body}

    def test_production_annotation_matches_exact_native_fixture(self):
        verify_flight_selector(self.table, self.source)

    def test_original_wildcard_and_wrong_descriptor_fail(self):
        for selector in ("lambda$shouldPlayerFly$*", self.name + "()Z", "lambda$shouldPlayerFly$1" + self.desc):
            with self.subTest(selector=selector), self.assertRaises(ValueError):
                verify_flight_selector(self.table, self.source.replace(self.name + self.desc, selector))

    def test_wrong_invocation_and_cardinality_fail(self):
        with self.assertRaises(ValueError):
            verify_flight_selector(self.table, self.source.replace(";hasEmc(", ";consumeFuel("))
        for body in ("", self.body + "\n" + self.body):
            with self.subTest(body=body), self.assertRaises(ValueError):
                verify_flight_selector({(self.name, self.desc): body}, self.source)

    def test_ambiguous_native_predicates_fail(self):
        with self.assertRaises(ValueError):
            verify_flight_selector({**self.table, ("lambda$shouldPlayerFly$1", self.desc): self.body}, self.source)
