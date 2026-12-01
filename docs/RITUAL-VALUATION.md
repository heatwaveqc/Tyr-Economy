# Ritual valuation: first server-side slice

Owner request 2026-11-30; #322 (mapper engine), #47 (coverage), #44 (Stone).
Separate review boundary from #954 (stack valuation) and #956 (fixed dust values).
No progression, recipes, anchors, blacklists, item guards or EMC balance writes are changed.
No EMI/client dependency and no global value for bound books.

Evidence: Oracle Index registry.sqlite in attached TMM Drive registry.zip, capture
2026-11-30 01:42 UTC, build 2fb5d1cf11fb7c6e2ccaec5824c36698888ef956.
28,437 runtime recipe rows; 234 observed types, 274 registered type entries.
Static/runtime ritual counts: Occultism 165, Roots Classic 46, JAWR 62.
These are census counts, not mapped counts. Static data cannot replace native semantics.

Pinned binaries reviewed by javap: ProjectE PE1.1.0, Occultism 1.227.0,
Roots Classic 1.5.10, JAWR 0.5.39, all MC 1.21.1. Hashes matched packwiz.
- Occultism CraftRitual.finish shrinks activation stack; Ritual consumes one item
  per offering from bowl without crafting remainders. BoundBookOfBindingRecipe
  consumes unbound book, returns the Dictionary of Spirits; charge the precursor
  only when the binding recipe and native item mapping remain present.
- Roots RitualCrafting drops its decoded result, clears altar; activation clears
  incense braziers. Include each material and incense, not reusable structure.
- JAWR ConsumeItemsRitualEvent / ConsumeItemsWithParticlesRitualEvent debit sized
  ingredients, SummonItemRitualEvent provides explicit output (getResultItem is not
  authoritative). Hold dynamic IDs, sacrifices, unknown events, parallel events,
  multi-output, component-sensitive stacks and special requirements. Renewable
  altar power is intentionally not charged under existing resource policy.

Independent choices become a per-recipe per-slot fake node using the native
ProjectE graph. Only directed consumed-item -> choice -> output edges; no fake
roots or reverse conversions. Complexity linear in total choices instead of
product. Missing inputs receive no invented price. Existing ProjectE inference
and safeguards remain authoritative. Generic adapter intentionally excludes
custom ingredients, conditional state, remainders and coupled alternatives.
Existing Goety/resource-aware mappers are unchanged.

Offline census: python compat/economy/tools/recipe_coverage.py /path/to/registry.sqlite
reports all observed recipe families and static ID matching; it is a discovery
tool, not a proof of coverage. Future passes: compare loaded mapper acceptance
logs and final EMC export, review Enchanted, Hexerei, Eidolon and other families,
then EMI-only recipes. Never import client-displayed recipes into the economy
without verified consumption semantics.

Acceptance before integration: exact pinned Economy Module CI (compile + JUnit),
Repository CI and Integration Preflight. Runtime pending: next authorized
build, inspect mapper summaries and held recipe IDs, verify all twelve Stone
offering categories plus Marid book cost, actual least-cost complete route,
unresolved roots, no price on named bound books, and unchanged gates/blacklists.
Test ordinary Roots crafting with incense and JAWR sized material rituals,
and that sacrifices, summon effects, free/stateful outputs remain held.
Reconcile #954/#956 at integration; no full build or smoke authorized here.

## 2026-11-30 second slice — Enchanted, Hexerei, Eidolon

Exact binary pins in Drive (all three verified against Packwiz):
Enchanted 4.2.7 SHA1 2380cb5a49c7eb86afa6f790a920d1872d5cb85e;
Hexerei 0.5.0.3 SHA512 6ad9f14ad23e84e693c8a02fa210871f7f9f7abb34acb342d9c72aacaa822dc4d06d203d78803ab40dd5eb334344961586a3f223ae877c362f1788b7be1dad6a;
Eidolon Repraised 0.5.0.8 SHA1 12a816c11a064a7050e74c5c15cf07fb8269b6d4.
Read actual javap -p -c consumption and result methods; no game execution.
Registry.sqlite runtime rows: Enchanted wheel 30, kettle 16, distilling 6,
byproduct 9, separate circle rite registry 47; Hexerei drying 13,
pestle 4, mixing cauldron 37, dipper 15, fluid mixing 1,
cauldron filling/emptying 4 each; Eidolon worktable 29, crucible 33,
item brazier 2, general brazier 10, summoning 11, location 1,
chant 18, chant conversion 4, athame foraging 5. Counts describe the
export snapshot, not final positive EMC coverage.

Candidate source implementation:
- Enchanted SpinningWheelBlockEntity.spin and DistilleryBlockEntity.distill
  debit native stack counts; only single distinct output stack distillation,
  hold duplicate inputs because native first-slot matching is ambiguous.
  KettleBlockEntity requires full bucket-capacity water, discards ingredients
  on reset, and takes one glass bottle per bottled output; KettleInvWrapper
  calls the same extraction guard. Native partial stack matching ignores
  count so hold ingredient declarations other than one. Component-sensitive
  potion inputs held. No invented water anchor; use native NSSFluid in mB.
- Enchanted GoldChalkBlockEntity.tryConsumeItem shrinks required item counts;
  charged attuned stones are instead replaced with uncharged ones, so held.
  Registry EData.RITE_TYPES_REGISTRY, exact RiteType codec factory discriminator,
  only enchanted:create_item, no entities, enabled by server config, single
  plain output; CreateItemRite.onStart emits copies. No reflection or ritual
  execution. Config/registry availability during real ProjectE mapping needs QA.
- Hexerei DryingRackTile.craftTheItem sets output count equal to input
  stack count, hence 1:1 even if declared result count changes.
  PestleAndMortarTile clears input slots and outputs decoded result.
  MixingCauldronTile clears eight inputs and replaces fluid with remaining
  amount (old minus getFluidLevelsConsumed()); native getter reads output
  fluid amount or falls back to input. Only same plain fluid identity and
  deterministic item output; hold fluid changes and random tallow impurity.
  Dipper modifies/combines item components, and fluid debit/dip semantics need
  further classification; no mapping in this slice. Filling/emptying and
  fluid-only conversions need explicit container/co-product accounting.
- Eidolon WorktableResultSlot.onTake debits core and outer slot counts and
  returns native remainders; hold remainder-bearing routes. CrucibleRecipe
  matches one ingredient per consumed stack unit, supports stir-only steps,
  and CrucibleTileEntity success spawns actual result then drains 1000 mB
  water. No invented stirring or heating charge. Both native item-brazier
  recipes in snapshot require 20/40 health and keep reagent components,
  so deliberately held rather than value a stateful sword/amulet as ordinary
  item. Chants and other ritual effects require separate review.
- Hold five multi-product distilling batches: allocating each output the
  entire batch cost would overvalue combined outputs; require an audited
  co-product policy/independently priced credits before registering them.

Validation: previous head a256ec2935dbc50cb272ecd8712aac6f7e0f9ad7 all six
quick workflows success. New exact-head compile and regression CI pending.
Runtime QA: compare mapper summaries to effective loaded registry, verify
water/other fluid mapping and bottle counts, disabled rites, charged stone
remainders, dry rack ratios, held fluid changes/random output, actual worktable
outer costs and crucible output/batch size. Preserve roots, progression gates,
existing guards; no full assembly or build authorized.

## 2026-11-30 third slice — Mahou Tsukai, Totemic, Summoning Rituals

Exact Drive binaries verified by local sha1sum/sha512sum against integration
Packwiz locks at 2ab2e54ea9a3794970fc2f0c4d0dcdb51b4af206. Minecraft 1.21.1,
NeoForge/Java 21. No game execution or JAR redistribution.
- Mahou 1.36.31 SHA512
  0c4f3bc823d681ad9cb00895d348d2b414201c4d397ca3aa6427b45b8d2b369e0bae8c1f354a9541e4205dadb58c49203d3570e2433d772c3eef1227bc8bfa5a.
- Totemic 0.12.18 SHA512
  4b3c4a6c926b8bf203b5593c558264b096f870ecfe74e6b6dbeef850825c9814a3b9a2d9f03c3a91680042dd684574f0259280210b9173750c921ff733e94896.
- Summoning Rituals 3.14.2 SHA1 f67fa7b8a90b231491932b848f76c68cfc935c23.

Registry.sqlite queries on the same capture: Mahou 33 observed minecraft:crafting
recipes (one special William cloning serializer, not an ordinary conversion),
44 scroll item IDs. 53 makeRecipe calls in native MahoujinRecipeRegistrar.init;
the circle map is not RecipeManager. Native MahouEmiPlugin iterates this map,
needsCloth and ScrollGiver, and builds virtual circle/scroll displays. Direct
javap inspection confirms Mahoujin.useItemOn debits powders and cloth;
transformToSpell requires three catalyst units and checks native blacklist/stages.
SingleUseMahoujinBlockTileEntity.onRemove produces one ScrollGiver stack and
writes ScrollMahou caster UUID/name (including The Fae). WilliamCloningRecipe
copies WRITTEN_BOOK_CONTENT with generation and retains source book. Alchemical
Exchange transforms block states in time/config-dependent layers, not a
deterministic inventory recipe. Keep native crafting coverage, hold custom
stateful output and world transformations. No Mahou resource price (owner
standard), no global base-scroll mapping, and no new fixed-zero blacklist.
Physical-template/economic-only appraisal needs component-policy review
with #939/#954: distinguish caster-bound and Fae scrolls, actual reachable
material route, preservation and burn/reproduction rules. Do not infer a
plain scroll from EMI's displayed mahoujin block item. See existing exact
Atlas docs/mod-capabilities/mods/mahou-tsukai.md. Mahou custom mapper not added.

Totemic: 28 observed minecraft:crafting rows, 14 registered ceremonies.
FluteInfusionCeremony.effect checks ordinary flute item identity in dropped
stacks and inventories and replaces each with one NEW infused_flute stack,
not a copy of components. Cheapest legitimate batch is one ordinary flute
to one Pan's Flute; renewable music/time, structure and instruments not extra
consumed items. ModContent's native factory returns the singleton
FluteInfusionCeremony; the registry factory is final. New TotemicCeremonyMapper
checks native registry object and live disabledCeremonies config, fails closed
if unavailable, and adds only the directed one-to-one material edge. Does
not call any ceremony factory/effect. Other ceremonies (growth, weather,
buffs, creature transformations/summons) are not ordinary item conversion.
Cedar/buffalo/eagle material acquisition remains root/loot/farm research;
do not equate one summoned creature with arbitrary drops. No totemic behavior
or roster change. No price anchors added.

Summoning Rituals: zero loaded altar recipes and zero static altar recipes
in the export despite the registered summoningrituals:altar type/serializer.
Native AltarInventory.consumeRecipeInputs shrinks SizedIngredient counts,
clears one initiator (AltarBlockEntity.handleInitiatorInsertion takes one),
no grid remainders; ItemOutput.spawn splits the declared count into stacks
of at most four without changing total. Actual entity/command/display-only
outputs and fake inputs must remain distinct. More importantly, owner
already ordered removal #748, draft #828. No adapter/dependency or authored
ritual added: removal remains with integration writer. Historical evidence
retained; user request to inspect does not reverse the prior removal.

Coverage census: 274 registered recipe types, 234 observed types, 40 registered
with zero runtime rows and zero unknown/unregistered observed types in this
export. Add inventory mode to recipe_coverage.py to enumerate all types
including zero-row families, list recipe ID namespaces (not proof of mod
ownership), and enumerate separate registry counts without pretending to
serialize executable callbacks. This is a discovery/triage aid, not the
final ProjectE coverage metric. Next: classify observed types against actual
native mapper/adapter acceptance, including zero-row registered special
serializers and known non-RecipeManager registries, then compare actual
EMC output and held IDs on a future authorized capture. Do not automatically
generate conversions from type names.

Previous revision 2ab2e54ea9a3794970fc2f0c4d0dcdb51b4af206: six quick workflows
success. Current exact-head CI pending. Type A: native javap, hashes, read-only
registry queries, isolated census tests; Type C once authorized build includes
this revision: perform infusion of one ordinary flute, verify actual fresh
output and positive parity if ordinary flute has positive EMC; disable
ceremony in disposable config and confirm adapter does not contribute on
recalculation; preserve other recipe/exclusion behavior. No live-test-ready
claim or full build authorization.
