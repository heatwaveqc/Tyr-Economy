import unittest
from audit_emc_denomination import provider_invocation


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
