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

    def test_method_delta_reports_change_add_remove(self):
        self.assertEqual(["add","change","remove"],audit.changed_methods(
            {"stable":["same"],"change":["before"],"remove":[]},
            {"stable":["same"],"change":["after"],"add":[]}))

if __name__=="__main__":
    unittest.main()
