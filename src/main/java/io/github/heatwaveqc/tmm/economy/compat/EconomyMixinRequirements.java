package io.github.heatwaveqc.tmm.economy.compat;

import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Early metadata-only activation. The mixin JSON still owns physical side.
 * Legacy transfer hooks keep their existing behavior until destination acceptance.
 * New/unknown names are never implicitly enabled.
 */
public final class EconomyMixinRequirements {
    private EconomyMixinRequirements() {}
    private static final Map<String, Predicate<ProviderVersions>> REQUIREMENTS = build();
    private static final Set<String> LEGACY_TRANSFER = Set.of(
        "RepairTalismanCharmMixin",
        "ApotheosisPotionCharmRecipeMixin",
        "ApotheosisPotionCharmEligibilityMixin",
        "IronsAlchemistFlaskSafetyMixin",
        "OccultismPartnerFlaskSafetyMixin",
        "PortableStorageShulkerSlotMixin",
        "PortableStorageShulkerHopperMixin",
        "PortableStorageBundleInsertionMixin",
        "PortableStorageOccultismSatchelMixin",
        "PortableStorageMalumPouchMixin",
        "PortableStorageBotaniaBackedInventoryMixin",
        "PortableStorageMiniHandbagMenuMixin",
        "EvilCraftVengeanceSpiritMixin",
        "EvilCraftRandomSpiritMixin",
        "EvilCraftSpiritFurnaceMixin",
        "EvilCraftSpiritReanimatorMixin",
        "ReliquaryCaptureMixin",
        "ReliquaryFragmentEggMixin"
    );
    private static Map<String, Predicate<ProviderVersions>> build() {
        var rules = new LinkedHashMap<String, Predicate<ProviderVersions>>();
        add(rules, EconomyProviderPolicy::projectE,
            "GoetyProjectERemainderMixin", "ScrollKnowledgeMixin", "ScrollConsumeMixin", "ScrollQuickMoveMixin", "ScrollOutputMixin", "RelicTemplateMixin", "TomeTemplateMixin", "TomeMaterializationMixin", "TomeCondenserLockMixin", "StoredResourceGuardMixin");
        add(rules, EconomyProviderPolicy::expansion,
            "ExpansionScrollImportMixin", "ExpansionScrollTabletMixin", "ExpansionScrollReturnMixin", "ExpansionScrollCollectionMixin", "ExpansionTomeCondenserLockMixin");
        add(rules, EconomyProviderPolicy::energy,
            "OpConverterConfigMixin", "OpConverterLedgerMixin", "OpConverterTierMixin", "OpConverterStatusMixin", "OpConverterTooltipMixin");
        add(rules, EconomyProviderPolicy::enchanting,
            "ApothicPersonalFilterMixin", "PortableEnchantingOpenMixin", "PortableEnchantingLegacyMenuMixin", "PortableEnchantingLegacyBooksMixin");
        add(rules, EconomyProviderPolicy::anvil,
            "PortableAnvilOpenMixin");
        add(rules, EconomyProviderPolicy::eidolon,
            "EidolonPersonalFilterMixin");
        add(rules, EconomyProviderPolicy::shopCodec,
            "QShopRegistryCodecMixin");
        add(rules, EconomyProviderPolicy::shopToolbar,
            "QuestShopToolbarMixin");
        add(rules, EconomyProviderPolicy::jade,
            "JadeOpDisplayMixin");
        add(rules, EconomyProviderPolicy::titanium,
            "TitaniumOpDisplayMixin");
        return Map.copyOf(rules);
    }
    private static void add(Map<String,Predicate<ProviderVersions>> rules,
                            Predicate<ProviderVersions> requirement, String... mixins) {
        for (String mixin : mixins)
            if (rules.putIfAbsent(mixin, requirement) != null)
                throw new IllegalStateException("Duplicate mixin requirement: " + mixin);
    }
    public static boolean enabled(String name, ProviderVersions versions) {
        var requirement = REQUIREMENTS.get(name);
        return requirement == null ? LEGACY_TRANSFER.contains(name) : requirement.test(versions);
    }
    public static Set<String> gatedNames() { return REQUIREMENTS.keySet(); }
    public static Set<String> legacyTransferNames() { return LEGACY_TRANSFER; }
}
