package io.github.heatwaveqc.tmm.economy.valuation;

import moze_intel.projecte.api.ItemInfo;
import moze_intel.projecte.api.proxy.IEMCProxy;
import moze_intel.projecte.config.MappingConfig;
import moze_intel.projecte.emc.EMCMappingHandler;
import moze_intel.projecte.emc.components.DataComponentManager;
import moze_intel.projecte.emc.components.processor.DamageProcessor;
import moze_intel.projecte.emc.components.processor.EnchantmentProcessor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import static io.github.heatwaveqc.tmm.economy.valuation.StackEmcValue.Status.*;

/**
 * Canonical server-thread consumer of ProjectE's actual component-aware EMC.
 * No independent rates, normalization, sell-loss adjustment, or merchant math.
 * Unknown modified stacks are held even when PE can fall back to their bare
 * item value. An exact component mapping or explicitly audited native
 * processor is required. Existing native and TMM guards retain authority.
 */
public final class EffectiveStackEmc {
    private EffectiveStackEmc() {}

    public static StackEmcValue evaluate(ItemStack stack) {
        long generation = -1;
        try {
            if (stack == null || stack.isEmpty()) return StackEmcValue.held(EMPTY, generation);
            generation = EMCMappingHandler.getLoadIndex();
            if (generation < 0 || EMCMappingHandler.getEmcMapSize() == 0)
                return StackEmcValue.held(MAP_NOT_READY, generation);
            int count = stack.getCount();
            if (count <= 0 || count > stack.getMaxStackSize())
                return StackEmcValue.held(INVALID_COUNT, generation);
            ItemInfo info = ItemInfo.fromStack(stack);
            long stored = EMCMappingHandler.getStoredEmcValue(info);
            long base = EMCMappingHandler.getStoredEmcValue(info.itemOnly());
            // Query original components through the native processor chain,
            // never substitute the bare stack or retry after a guard returns zero.
            long effective = IEMCProxy.INSTANCE.getValue(info);
            if (effective <= 0) return StackEmcValue.held(
                stored > 0 || base > 0 ? NATIVE_ZERO : NO_POSITIVE_MAPPING, generation);
            if (info.hasModifiedComponents() && stored <= 0 && !nativeComponentsCovered(info))
                return StackEmcValue.held(UNSUPPORTED_COMPONENTS, generation);
            if (generation != EMCMappingHandler.getLoadIndex())
                return StackEmcValue.held(MAP_NOT_READY, generation);
            return StackEmcValue.fromPositiveUnit(effective, count, generation);
        } catch (RuntimeException | LinkageError ex) {
            return StackEmcValue.held(PROVIDER_FAILURE, generation);
        }
    }

    private static boolean nativeComponentsCovered(ItemInfo info) {
        var processors = DataComponentManager.loadProcessors();
        for (var entry : info.getComponentsPatch().entrySet()) {
            var type = entry.getKey();
            // Removal of a default component is not a known ordinary variant.
            if (entry.getValue().isEmpty()) return false;
            if (type == DataComponents.DAMAGE) {
                if (processors.stream().noneMatch(p -> p instanceof DamageProcessor && MappingConfig.isEnabled(p)))
                    return false;
            } else if (type == DataComponents.ENCHANTMENTS || type == DataComponents.STORED_ENCHANTMENTS) {
                if (processors.stream().noneMatch(p -> p instanceof EnchantmentProcessor && MappingConfig.isEnabled(p)))
                    return false;
            } else {
                return false;
            }
        }
        return true;
    }
}
