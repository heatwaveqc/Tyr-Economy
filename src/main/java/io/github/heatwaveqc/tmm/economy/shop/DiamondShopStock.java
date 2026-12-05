package io.github.heatwaveqc.tmm.economy.shop;

import com.mojang.logging.LogUtils;
import com.qshop.shop.ShopEntry;
import com.qshop.shop.ShopEntryType;
import com.qshop.shop.ShopJson;
import com.qshop.shop.ShopManager;
import com.qshop.shop.ShopTab;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import moze_intel.projecte.api.ItemInfo;
import io.github.heatwaveqc.tmm.economy.valuation.EffectiveStackEmc;
import moze_intel.projecte.emc.EMCMappingHandler;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/** Managed opt-in tab only. One concrete item per slot, no reroll on open/buy.
 * Q Shop 1.8.5 trade requests are positional, so never replace offers while
 * any player is connected. Next empty interval is the refresh opportunity. */
public final class DiamondShopStock {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String TAB_ID = "tmm-generated-buy-enchanted_diamond";
    private static final String PREFIX = "tmm-diamond-";
    private static final long PERIOD_TICKS = 7 * 24_000L;
    private static final List<String> SLOTS = List.of(
        "sword", "axe", "pickaxe", "helmet", "chestplate", "leggings", "boots");
    private static final String DESCRIPTION = "Rotating enchanted diamond equipment. Refreshes every seven played days when the server is empty.";
    private DiamondShopStock() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DiamondShopStock::onStarted);
        NeoForge.EVENT_BUS.addListener(DiamondShopStock::onTick);
    }
    private static void onStarted(ServerStartedEvent event) { refresh(event.getServer()); }
    private static void onTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.getPlayerList().getPlayerCount() == 0
                && server.overworld().getGameTime() % 200 == 0) refresh(server);
    }
    private static void refresh(MinecraftServer server) {
        if (server.getPlayerList().getPlayerCount() != 0
                || EMCMappingHandler.getLoadIndex() < 0 || EMCMappingHandler.getEmcMapSize() == 0) return;
        var shop = ShopManager.get("tmm");
        if (shop == null) return;
        var tabs = shop.tabs.stream().filter(t -> TAB_ID.equals(t.uuid)).toList();
        if (tabs.size() != 1) return; // old shop untouched; duplicate marker fails closed
        ShopTab tab = tabs.getFirst();
        long period = Math.floorDiv(server.overworld().getGameTime(), PERIOD_TICKS);
        // Legacy TMM shop adapter: its wallet coin is backed 1:1 by the
        // physical coin. The pack owns the coin's effective EMC mapping.
        var coin = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("tmm:coin"));
        if (coin.isEmpty()) return;
        var coinQuote = EffectiveStackEmc.evaluate(coin.orElseThrow().getDefaultInstance());
        if (!coinQuote.valued()) return;
        long coinValue = coinQuote.unitEmc();
        // A denomination change invalidates even the current period's managed
        // entries. The same deterministic seed preserves the chosen equipment.
        String prefix = PREFIX + period + "-" + coinValue + "-";
        // Respect manual/unmanaged entries and do not mutate unrelated tabs.
        if (tab.entries.stream().anyMatch(e -> !e.uuid.startsWith(PREFIX))) return;
        if (tab.entries.size() == SLOTS.size() && tab.entries.stream().allMatch(e ->
                e.uuid.startsWith(prefix) && !e.item.isEmpty() && e.item.isEnchanted())) return;
        try {
            List<ShopEntry> next = new ArrayList<>();
            // Deterministic per world & period, so retries/restarts do not reroll.
            Random random = new Random(server.overworld().getSeed() ^ (period * 0x9E3779B97F4A7C15L));
            var registry = server.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            var table = registry.getTag(EnchantmentTags.IN_ENCHANTING_TABLE).orElseThrow();
            List<Holder<Enchantment>> candidates = table.stream()
                .filter(h -> h.unwrapKey().map(k -> k.location().getNamespace().equals("minecraft")).orElse(false))
                .sorted(java.util.Comparator.comparing(h -> h.unwrapKey().orElseThrow().location().toString()))
                .toList();
            for (String slot : SLOTS) {
                var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("minecraft:diamond_" + slot));
                ItemStack stack = item.getDefaultInstance();
                long base = EMCMappingHandler.getStoredEmcValue(ItemInfo.fromItem(item));
                boolean premium = random.nextBoolean();
                int multiplier = premium ? 4 : 2;
                int price = DiamondStockPricing.quote(base, multiplier, coinValue).orElseThrow();
                List<Holder<Enchantment>> possible = new ArrayList<>(candidates.stream()
                    .filter(h -> h.value().canEnchant(stack) && !h.is(EnchantmentTags.CURSE)).toList());
                Collections.shuffle(possible, random);
                List<Holder<Enchantment>> chosen = new ArrayList<>();
                int wanted = premium ? 2 + random.nextInt(2) : 1;
                for (var h : possible) {
                    if (chosen.stream().anyMatch(other -> !Enchantment.areCompatible(other, h))) continue;
                    int max = Math.min(5, h.value().getMaxLevel());
                    if (max < 1) continue;
                    int level = premium ? Math.min(max, 3 + random.nextInt(3))
                                        : Math.min(max, 1 + random.nextInt(2));
                    stack.enchant(h, level);
                    chosen.add(h);
                    if (chosen.size() >= wanted) break;
                }
                if (chosen.isEmpty() || !stack.isEnchanted()) throw new IllegalStateException("No legal enchantment: " + slot);
                // Actual provider codec, not just a guessed data shape.
                String encoded = ShopJson.stackToBase64(stack);
                ItemStack restored = ShopJson.stackFromBase64(encoded);
                if (restored.isEmpty() || restored.getCount() != 1
                        || !ItemStack.isSameItemSameComponents(stack, restored)
                        || !stack.getComponentsPatch().equals(restored.getComponentsPatch()))
                    throw new IllegalStateException("Q Shop enchantment codec mismatch: " + slot);
                ShopEntry e = new ShopEntry();
                e.uuid = prefix + slot;
                e.type = ShopEntryType.BUY;
                e.item = stack;
                e.currencyId = "coins";
                e.price = price;
                // No custom displayItem or description: show actual native item tooltip.
                next.add(e);
            }
            // All seven entries validated before any live mutation. Save once
            // using native provider persistence, only while no clients are present.
            tab.entries.clear();
            tab.entries.addAll(next);
            tab.description = DESCRIPTION;
            ShopManager.save(shop);
            LOG.info("TMM shop: refreshed seven enchanted diamond offers for period {}", period);
        } catch (RuntimeException ex) {
            LOG.warn("TMM shop: enchanted diamond rotation held: {}", ex.toString());
        }
    }
}
