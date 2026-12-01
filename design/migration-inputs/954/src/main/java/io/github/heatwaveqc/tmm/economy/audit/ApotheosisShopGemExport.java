package io.github.heatwaveqc.tmm.economy.audit;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import io.github.heatwaveqc.tmm.economy.ApotheosisGemComponentGuard;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import moze_intel.projecte.api.ItemInfo;
import moze_intel.projecte.emc.EMCMappingHandler;
import io.github.heatwaveqc.tmm.economy.valuation.EffectiveStackEmc;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.item.ItemStack;

/** Read-only, optional-provider adapter. No new mapper or transaction path.
 * Mirrors the pinned Q Shop 1.8.5 ShopJson stack codec (built-in registry
 * access, compressed NBT, base64); exact provider reload remains runtime QA.
 */
final class ApotheosisShopGemExport {
    private ApotheosisShopGemExport() {}

    static JsonArray capture() {
        JsonArray result = new JsonArray();
        var gems = GemRegistry.INSTANCE.getValues().stream()
            .sorted(Comparator.comparing(g -> g.getId().toString())).toList();
        for (Gem gem : gems) {
            for (int i = gem.getMinPurity().ordinal(); i <= Purity.PERFECT.ordinal(); i++) {
                Purity purity = Purity.values()[i];
                JsonObject row = new JsonObject();
                row.addProperty("gem_id", gem.getId().toString());
                row.addProperty("purity", purity.name().toLowerCase(Locale.ROOT));
                row.addProperty("item", BuiltInRegistries.ITEM.getKey(Apoth.Items.GEM.value()).toString());
                row.addProperty("status", "invalid_stack");
                row.addProperty("unit_emc", 0L);
                row.addProperty("max_stack", 1);
                row.add("lots", new JsonObject());
                try {
                    captureVariant(gem, purity, row);
                } catch (IOException | RuntimeException ex) {
                    row.addProperty("status", "codec_or_provider_error");
                    row.addProperty("detail", ex.getClass().getSimpleName());
                    row.add("lots", new JsonObject());
                }
                result.add(row);
            }
        }
        return result;
    }

    private static void captureVariant(Gem gem, Purity purity, JsonObject row) throws IOException {
        ItemStack stack = gem.toStack(purity);
        if (stack.isEmpty() || !stack.is(Apoth.Items.GEM.value())) return;
        var holder = GemItem.getGem(stack);
        if (!holder.isBound() || !holder.get().getId().equals(gem.getId())
                || GemItem.getPurity(stack) != purity
                || !purity.isAtLeast(gem.getMinPurity())) return;
        ItemInfo info = ItemInfo.fromStack(stack);
        int max = stack.getMaxStackSize();
        row.addProperty("max_stack", max);
        // Require an actual component-key mapping, not a fallback to bare item.
        if (!info.hasModifiedComponents() || !EMCMappingHandler.hasEmcValue(info)
                || EMCMappingHandler.getStoredEmcValue(info) <= 0) {
            row.addProperty("status", "missing_emc");
            return;
        }
        var valuation = EffectiveStackEmc.evaluate(stack);
        long effective = valuation.unitEmc();
        row.addProperty("unit_emc", effective);
        if (effective <= 0 || new ApotheosisGemComponentGuard().recalculateEMC(info, effective) != effective) {
            row.addProperty("status", "invalid_emc");
            return;
        }
        var access = io.github.heatwaveqc.tmm.economy.shop.ShopRegistryAccess.forCodec(
            RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        var counts = new TreeSet<>(List.of(1, 2, 4, 8, 16, 32, 64, max));
        JsonObject lots = new JsonObject();
        for (int n : counts) {
            if (n <= 0 || n > max) continue;
            ItemStack lot = stack.copy();
            lot.setCount(n);
            // Q Shop drops empty custom_data on encode/decode. Canonical gem
            // templates must be unaffected by that normalization.
            var custom = lot.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            if (custom != null && custom.copyTag().isEmpty())
                lot.remove(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            if (!ItemStack.isSameItemSameComponents(stack, lot)
                    || !stack.getComponentsPatch().equals(lot.getComponentsPatch())) {
                row.addProperty("status", "noncanonical_normalization");
                return;
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            NbtIo.writeCompressed((CompoundTag) lot.save(access), bytes);
            String encoded = Base64.getEncoder().encodeToString(bytes.toByteArray());
            if (!encoded.startsWith("H4sI")) throw new IOException("Unexpected Q Shop encoding");
            CompoundTag decoded = NbtIo.readCompressed(
                new ByteArrayInputStream(Base64.getDecoder().decode(encoded)), NbtAccounter.unlimitedHeap());
            ItemStack restored = ItemStack.parseOptional(access, decoded);
            if (restored.isEmpty() || restored.getCount() != n
                    || !ItemStack.isSameItemSameComponents(lot, restored)
                    || !lot.getComponentsPatch().equals(restored.getComponentsPatch())
                    || !info.equals(ItemInfo.fromStack(restored))
                    || EffectiveStackEmc.evaluate(restored).unitEmc() != effective) {
                row.addProperty("status", "codec_mismatch");
                return;
            }
            lots.addProperty(Integer.toString(n), encoded);
        }
        row.add("lots", lots);
        row.addProperty("status", "roundtrip_ok");
    }
}
