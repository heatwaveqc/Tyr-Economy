# Recipe-type valuation crosswalk — 2026-11-30

Scope: #322, #47, draft #965. Offline triage across all registered recipe types in
the attached Oracle Index registry.sqlite snapshot, archive SHA256
ec19bc2d7d866f0d00b9bd3e877fbfc115ec1a6119e6653b94ef04bd3f85425a.
Source comparison: #965 head bc3805e3ac5f4054ee462e6b9e3ba25f7b402e25
(6/6 quick CI success). ProjectE PE1.1.0 SHA1
24fb5997727453a15e956522761a3f586e646c2a; exact pinned binary javap
VanillaRecipeTypeMapper, SmithingRecipeMapper, FallbackRecipeTypeMapper,
CraftingMapper. Fallback accepts only CraftingRecipe, AbstractCookingRecipe,
SingleItemRecipe, SmithingTransformRecipe and SmithingTrimRecipe subclasses,
not arbitrary Recipe implementations. CraftingMapper handles each recipe,
not blanket type acceptance. Other providers' native integrations/config and
actual mapper precedence require per-family audit.

| Classification | Types | Runtime recipe rows |
|---|---:|---:|
| native (standard type path) | 7 | 18,336 |
| adapter (existing TMM source path, sometimes a strict subset) | 55 | 5,275 |
| review (candidate material routes) | 56 | 2,078 |
| complex (state/fluids/multiple products/variable yield) | 69 | 1,709 |
| noncraft (acquisition/world effects/metadata, review separately) | 47 | 1,039 |
| empty (registered without runtime rows) | 40 | 0 |
| Total | 274 | 28,437 |

All 234 populated types have exactly one provisional triage classification.
No duplicate, unused or unknown populated type rules in this capture.
23,611 rows (83.0%) belong to a type with a known mapper path, NOT a count
of successful mappings or positive values. A type may have heterogeneous
serializers, stateful recipes, excluded outputs or missing roots. No recipe
is marked accepted by this report. The noncraft bucket is NOT an EMC exclusion
list; it contains legitimate production and acquisition mechanics too.

Known non-RecipeManager mappings (not in type totals): IronScrollRecipeMapper,
ForbiddenForgeMapper, EnchantedCircleRiteMapper, TotemicCeremonyMapper,
canonical buckets, fixed approved exclusions and template mappers.
Mahou native circle registry, JEI/EMI-only recipes and other executable
registries remain separate discovery targets. Empty types can be serializers
or unconfigured systems (Summoning Rituals removal #748/#828), not proof of
no native mechanics.

## Next implementation queue (research first, no new anchor policy)

1. Occultism spirit fire (34), Feywild altar (31), Botania petal apothecary
   (67), terra plate (6), Pure Daisy (11): 149 rows. Verify item/block
   identity, exact quantity, consumed seeds/water/mana, reusable catalysts,
   block states, native fallback overlap and enabled recipes; extend the
   existing adapters or add one where absent.
2. Material throughput: Pastel anvil crushing (285), Ars Unification cut
   (198), Goety pulverize (82), Ars crush (80). Verify yield/quantity and
   tool/durability or world costs. The default-output field is absent for
   all 198 Ars Unification and all 80 Ars crush rows; 14/82 pulverize rows
   have a default item output. These are not necessarily absent outputs.
3. Shared kitchen adapter family: Farmer's Delight cutting (209) and cooking
   (130), then Farm & Charm and related addons. Account for bowls/containers,
   variable yield, reusable tools and co-products. Cooking pot recipes
   explicitly include a container separate from ingredients.
4. Complex routes: Occultism crushing/crystallize (85), JAWR oven/distilling,
   Enchanted distilling co-products and others; audit productive cycles and
   net material credits, do not assign full batch value to each output.
5. Component-sensitive paths remain coordinated with #939/#954. Reconcile
   native fallback overlap and final per-recipe accepted/held logs, then
   join final effective EMC map to registry items to distinguish actual
   missing roots, mapper gaps, intentional exclusions and stateful outputs.

## Reproduction and verification

    python compat/economy/tools/recipe_type_crosswalk.py /path/to/registry.sqlite --strict
    python -m unittest discover -s compat/economy/tools -p 'test_recipe_type_crosswalk.py' -v

Type A locally: strict report PASS on actual export; 274/234/28,437,
no unclassified/unused/unregistered rows; two isolated tests PASS
(duplicate/bad rules, snapshot drift, counting and component presence).
Rules use exact type IDs, no silent namespace fallback. Newly added or
removed populated types require review; zero-row types generated from the
capture. Report includes default-output evidence, static ID matches and
component presence, not serialized runtime ingredients. No generated
runtime conversions, anchor changes, full build or gameplay acceptance.

## 2026-12-01 Pass A implementation checkpoint

Five populated types / 149 rows investigated against the same historical
registry snapshot (not a fresh installed capture): petal 67, spirit fire 34,
Fey altar 31, Pure Daisy 11, terra plate 6. Exact JAR pins on the current
integration branch unchanged:
Botania Revived 2.0.2 SHA1 b333e5ac4fd55b0e8822238ced0b25b193db9628,
Feywild 5.6.4 SHA1 e59b68dd85b92ebbdbde478ea4e52fdb8b84c9d0,
Occultism 1.227.0 SHA512
063d775420e1efa916d1ed94f3f5bfc3b00b976b1de6fc333eda9886ea3665aa38254407a18469ed0a334bcac67b204392c9bf197fc10916ce36a9e29abd5ef0.
Direct Drive files and local hash/javap inspection; no game boot.

- SpiritFireBlock.entityInside discards the entire input entity;
  SpiritFireRecipe.assemble sets output count to input count regardless of
  declared result count. Use one-to-one, no grid remainders or repeated fuel.
- FeyAltarRecipe.matchesLists checks exactly five input slots;
  FeyAltarBlockEntity.lambda$craftItem$0 extracts one from each and constructs
  fresh output by item/count. No mana debit; hold component-sensitive
  declared output rather than invent preservation. Native JAR 31 recipes,
  all five ingredients and plain declared outputs.
- PetalApothecaryBlockEntity inserts one unit per slot; successful craft
  clears slots, shrinks final getReagent by one, empties water, emits
  PetalsRecipe.assemble copy. Ordinary water is approved zero EMC; don't
  charge the bucket or introduce an unpriced/zero graph dependency.
- RecipeTerraPlate.matches rejects input counts >1, success clears all
  matched stacks and resets mana. Add to existing BotaniaManaMapper via
  RecipeGraphPlan and exact ResourceAccounting.Rate.MANA (20 per EMC).
  Native Terrasteel and addon aerialite/orichalcos cost 500,000 Mana
  (25,000 EMC plus materials); Universe 1,000,000 (50,000 EMC);
  Rhein hammer 4,000,000 (200,000 EMC). Counts/amounts from static
  snapshot are illustrative; live adapter uses actual decoded recipes.
  Preserve #596 ordinary Infrangible Platform, existing acquisition gates.
- Pure Daisy uses native state predicates and replaces blocks in-world;
  normal output preview is absent. Exact BlockStateIngredient,
  BlocksStateIngredient and TagStateIngredient resolve default blocks;
  accept ordinary item-bearing non-BE, nonfluid blocks and output
  supported by a one-item raw effective loot resource (ordinary or silk).
  For StateCopyingPureDaisyRecipe only axis-copying is supported;
  same-block/no-op alternatives omitted. Hold unknown predicates,
  functions (End Stone to Cobbled Deepslate + Ender Air), itemless water
  to snow, conditional/unproven loot (including any unresolved iridescent
  sapling route), and stateful results; report partial input alternatives.
  Raw effective loot proof is necessary, not sufficient: runtime loot
  modifiers and actual harvest still need QA. No callback or world
  execution; no hardcoded per-output price or positive-price assertion.
  Time and reusable flower/altar are not extra material inputs.

Crosswalk rules now place these five types in adapter path (60 adapter /
5,424 rows, review 51 / 1,929 rows; other counts unchanged). Known
mapper-path rows become 23,760/28,437 = 83.55%, not successful mapping
coverage; stricter holds remain. Need rerun actual crosswalk against
committed rules and exact-head CI before source handoff.

Policy main resolved 55664766139dfa75f1baed1ac573a43a2a3d44b7,
Tyr pin a21ae409b7e61e744640e8686ee9e1baf2289473. Active feature writer
continues #965, target test/full-integration. Normal two-parent sync
from 18b6b16eefc1aec1e6decf66ececd76c17f5b54b; all 21 prior feature
changed paths inspected by complete tree hash; only concurrent
fetch_compile_classpath.py conflict (baseline added prefab, keep it
and all existing ritual compile pins; add Feywild). No shared ref writes,
no roster/index/pack lock modifications. Prior feature head 6/6 quick CI.

Type A: local pinned hashes, native javap and actual snapshot counts verified.
New plain block harvest tests written; compilation/test CI and exact
candidate evidence pending. Impacted acceptance: end.emc_every_item,
end.emc_balancing, end.emc_abuse, magic.botania (regression required, not
failed). Type C after separately authorized build: throw split/full stacks
into Spirit Fire, confirm one-to-one output and no remainder; five-input
Fey altar and seed-consuming petal recipe, check ingredient multiplicity
and full batch EMC; compare live Terra input sum + consumed Mana/20
and output count; harvest livingrock/log/ice, verify actual collectible
count and held callback/free-world recipes, check unchanged first-sample
gates/blacklists. No full game build authorized; status needs-review.

Next Pass B: high-volume material processing per original queue.
