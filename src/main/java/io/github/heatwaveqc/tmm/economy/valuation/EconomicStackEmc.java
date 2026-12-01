package io.github.heatwaveqc.tmm.economy.valuation;

import moze_intel.projecte.api.ItemInfo;
import moze_intel.projecte.emc.EMCMappingHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.fml.ModList;

/** Merchant-facing economic quote. Conversion must never use this API.
 * Reference-only exceptions expose a number but cannot settle trades.
 */
public final class EconomicStackEmc {
    private EconomicStackEmc() {}
    public enum Status { VALUED, REFERENCE_ONLY, EMPTY, INVALID_COUNT, MAP_NOT_READY,
        UNSUPPORTED_COMPONENTS, BASE_HELD, ENCHANTMENT_HELD, APOTHEOSIS_HELD, OVERFLOW, PROVIDER_FAILURE }
    public record Result(Status status, EconomicEmcBreakdown breakdown, long generation, String detail) {
        public boolean settleable() { return status == Status.VALUED; }
        private static Result held(Status status, long generation, String detail) {
            return new Result(status, null, generation, detail);
        }
    }

    public static Result evaluate(ItemStack stack, RecipeManager recipes) {
        long generation = -1;
        try {
            if (stack == null || stack.isEmpty()) return Result.held(Status.EMPTY, generation, "");
            generation = EMCMappingHandler.getLoadIndex();
            if (generation < 0 || EMCMappingHandler.getEmcMapSize() == 0)
                return Result.held(Status.MAP_NOT_READY, generation, "");
            int count = stack.getCount();
            if (count <= 0 || count > stack.getMaxStackSize())
                return Result.held(Status.INVALID_COUNT, generation, "");
            var projection = UpgradeProjection.inspect(ItemInfo.fromStack(stack));
            if (projection.kind() == UpgradeProjection.Kind.HELD)
                return Result.held(Status.UNSUPPORTED_COMPONENTS, generation, "unknown upgrade state");
            if (projection.kind() == UpgradeProjection.Kind.NONE) {
                var nativeValue = EffectiveStackEmc.evaluate(stack);
                if (!nativeValue.valued()) return Result.held(Status.BASE_HELD, generation, nativeValue.status().name());
                if (generation != nativeValue.mappingGeneration() || generation != EMCMappingHandler.getLoadIndex())
                    return Result.held(Status.MAP_NOT_READY, generation, "");
                return new Result(Status.VALUED, EconomicEmcBreakdown.of(nativeValue.unitEmc(),0,0,0,count), generation, "");
            }
            var base = EffectiveStackEmc.evaluate(projection.valueBase().createStack());
            if (!base.valued()) return Result.held(Status.BASE_HELD, generation, base.status().name());
            var enchantment = EnchantmentUpgradeEmc.evaluate(stack);
            if (!enchantment.valued() && enchantment.status() != EnchantmentUpgradeEmc.Status.NOT_ENCHANTED)
                return Result.held(Status.ENCHANTMENT_HELD, generation, enchantment.status().name());
            long reforge = 0, gems = 0;
            boolean reference = enchantment.status() == EnchantmentUpgradeEmc.Status.REFERENCE_ONLY;
            if (ModList.get().isLoaded("apotheosis")) {
                var apoth = ApotheosisUpgradeEmc.evaluate(stack, recipes);
                if (!apoth.valued() && apoth.status() != ApotheosisUpgradeEmc.Status.NOT_UPGRADED)
                    return Result.held(Status.APOTHEOSIS_HELD, generation, apoth.status().name());
                reforge = apoth.reforgeEmc();
                gems = apoth.gemEmc();
                // No approved separate value for empty sockets or malice state.
                // Keep those quotes reference-only until priced, rather than
                // silently treating a separately purchased upgrade as free.
                reference |= ApotheosisReferenceState.requiresReview(stack);
            }
            if (generation != base.mappingGeneration() || generation != EMCMappingHandler.getLoadIndex())
                return Result.held(Status.MAP_NOT_READY, generation, "");
            return new Result(reference ? Status.REFERENCE_ONLY : Status.VALUED,
                EconomicEmcBreakdown.of(base.unitEmc(), enchantment.premium(), reforge, gems, count),
                generation, reference ? "unresolved benchmark or additional upgrade state" : "");
        } catch (ArithmeticException ex) {
            return Result.held(Status.OVERFLOW, generation, "");
        } catch (RuntimeException | LinkageError ex) {
            return Result.held(Status.PROVIDER_FAILURE, generation, ex.getClass().getSimpleName());
        }
    }
}
