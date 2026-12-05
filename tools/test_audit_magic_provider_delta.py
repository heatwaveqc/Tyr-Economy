import tempfile
import unittest
import zipfile
from pathlib import Path
import audit_magic_provider_delta as audit

class MagicProviderDeltaTests(unittest.TestCase):
    def test_decompressed_member_delta_not_zip_metadata(self):
        with tempfile.TemporaryDirectory() as d:
            old,new=Path(d)/"old.jar",Path(d)/"new.jar"
            with zipfile.ZipFile(old,"w") as z:
                z.writestr("a.class",b"same")
                z.writestr("b.class",b"old")
                z.writestr("c.class",b"removed")
            with zipfile.ZipFile(new,"w",compression=zipfile.ZIP_DEFLATED) as z:
                z.writestr("a.class",b"same")
                z.writestr("b.class",b"new")
                z.writestr("d.class",b"added")
            a,b=[audit.members(p,lambda n:n.endswith(".class")) for p in (old,new)]
            self.assertEqual([3,1,1,1,1],audit.counts(audit.delta(a,b)))
            audit.unchanged_direct(a,b,{"a.class"})
            for names in ({"b.class"},{"c.class"},{"unknown.class"},set()):
                with self.assertRaises(ValueError):
                    audit.unchanged_direct(a,b,names)

    def test_source_census_includes_import_and_inline_interface(self):
        source="import velrondevs.botania.common.crafting.ManaInfusionRecipe;\nif (r instanceof velrondevs.botania.api.recipe.ManaInfusionRecipe) {}"
        self.assertEqual({"velrondevs/botania/common/crafting/ManaInfusionRecipe.class",
                          "velrondevs/botania/api/recipe/ManaInfusionRecipe.class"},
                         audit.direct_classes(source,"velrondevs.botania"))

    def test_display_probe_rejects_missing_or_wrong_descriptor(self):
        call = "  12: invokestatic # // InterfaceMethod net/minecraft/network/chat/Component.literal:(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"
        lines = ["    descriptor: (II)Ljava/util/List;", call, call, "  15: areturn"]
        table = {"public java.util.List getTooltip(int, int);": lines,
                 "public void getTooltip();": ["    descriptor: ()V"]}
        self.assertEqual(lines, audit.method_with_descriptor(table, "getTooltip", "(II)Ljava/util/List;"))
        self.assertEqual(2, len(audit.literal_calls(lines)))
        self.assertEqual([], audit.literal_calls(["  12: invokevirtual # // Method literal:()V"]))
        for descriptor in ("(I)Ljava/util/List;", "(II)V"):
            with self.assertRaises(ValueError):
                audit.method_with_descriptor(table, "getTooltip", descriptor)

    def test_javap_normalization_preserves_literals_and_branch_operands(self):
        a = "  738: ldc_w         #123                // int 6693546"
        b = "  738: ldc_w         #456               // int 6693546"
        self.assertEqual(audit.normalize_javap_line(a), audit.normalize_javap_line(b))
        self.assertNotEqual(audit.normalize_javap_line(a),
                            audit.normalize_javap_line(b.replace("6693546", "6693547")))
        self.assertNotEqual(audit.normalize_javap_line("  0: ldc #1 // String #123"),
                            audit.normalize_javap_line("  0: ldc #2 // String #456"))
        self.assertNotEqual(audit.normalize_javap_line("  5: goto 7"),
                            audit.normalize_javap_line("  5: goto 8"))

    def test_method_delta_reports_change_add_remove(self):
        self.assertEqual(["add","change","remove"],audit.changed_methods(
            {"stable":["same"],"change":["before"],"remove":[]},
            {"stable":["same"],"change":["after"],"add":[]}))

if __name__=="__main__":
    unittest.main()
