package io.github.heatwaveqc.tmm.economy.valuation;

import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.reforging.ReforgingRecipe;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.util.ApothMiscUtil;
import io.github.heatwaveqc.tmm.economy.ApotheosisGemComponentGuard;
import moze_intel.projecte.api.ItemInfo;
import moze_intel.projecte.emc.EMCMappingHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Optional Apotheosis 8.9.0 economic upgrade supplement, not a full item quote.
 * Use live loaded recipes and exact canonical gem EMC. Never alter the input,
 * the PE registry, the existing conversion guard or transmutation knowledge.
 */
public final class ApotheosisUpgradeEmc {
    private ApotheosisUpgradeEmc() {}
    public enum Status { VALUED, NOT_UPGRADED, MAP_NOT_READY, INVALID_COMPONENT,
        MISSING_RECIPE, UNPRICED_RESOURCE, OVERFLOW, PROVIDER_FAILURE }
    public record Result(Status status, long reforgeEmc, long gemEmc, long totalPremium, long generation) {
        public boolean valued() { return status == Status.VALUED; }
        private static Result held(Status status, long generation) {
            return new Result(status, 0, 0, 0, generation);
        }
    }

    public static Result evaluate(ItemStack original, RecipeManager recipes) {
        long generation = -1;
        try {
            if (original == null || original.isEmpty()) return Result.held(Status.NOT_UPGRADED, generation);
            generation = EMCMappingHandler.getLoadIndex();
            if (generation < 0 || EMCMappingHandler.getEmcMapSize() == 0)
                return Result.held(Status.MAP_NOT_READY, generation);
            // Cache/native query helpers only see a detached copy.
            ItemStack stack = original.copy();
            var affixes = stack.get(Apoth.Components.AFFIXES);
            var contents = stack.getOrDefault(Apoth.Components.SOCKETED_GEMS, ItemContainerContents.EMPTY);
            boolean affixed = affixes != null && !affixes.isEmpty();
            boolean socketed = contents.stream().anyMatch(gem -> !gem.isEmpty());
            if (!affixed && !socketed) return Result.held(Status.NOT_UPGRADED, generation);
            if (stack.getCount() != 1) return Result.held(Status.INVALID_COMPONENT, generation);

            long reforge = 0;
            if (affixed) {
                var rarity = AffixHelper.getRarity(stack);
                if (!rarity.isBound() || AffixHelper.getAffixes(stack).size() != affixes.keySet().size())
                    return Result.held(Status.INVALID_COMPONENT, generation);
                long material = EffectiveStackEmc.evaluate(rarity.get().getMaterial().getDefaultInstance()).unitEmc();
                if (material <= 0) return Result.held(Status.UNPRICED_RESOURCE, generation);
                boolean found = false;
                long cheapest = Long.MAX_VALUE;
                for (var holder : recipes.getAllRecipesFor(Apoth.RecipeTypes.REFORGING)) {
                    ReforgingRecipe recipe = holder.value();
                    if (!recipe.rarity().isBound() || !recipe.rarity().get().equals(rarity.get())
                            || recipe.tables().size() == 0) continue;
                    found = true;
                    long sigil = recipe.sigilCost() == 0 ? 0 :
                        EffectiveStackEmc.evaluate(Apoth.Items.SIGIL_OF_REBIRTH.value().getDefaultInstance()).unitEmc();
                    if (recipe.sigilCost() > 0 && sigil <= 0)
                        return Result.held(Status.UNPRICED_RESOURCE, generation);
                    // Native first result slot: one material/sigil cost and
                    // actual raw-point charge, not cumulative XP to level L.
                    int points = recipe.levelCost() == 0 ? 0 : ApothMiscUtil.getExpCostForSlot(recipe.levelCost(), 0);
                    if (points < 0) return Result.held(Status.INVALID_COMPONENT, generation);
                    cheapest = Math.min(cheapest, UpgradeResourceEmc.reforge(material, recipe.matCost(),
                        sigil, recipe.sigilCost(), points));
                }
                if (!found) return Result.held(Status.MISSING_RECIPE, generation);
                reforge = cheapest;
            }

            long gemValue = 0;
            if (socketed) {
                var gems = SocketHelper.getGems(stack);
                for (int i = 0; i < contents.getSlots(); i++) {
                    ItemStack gem = contents.getStackInSlot(i);
                    if (gem.isEmpty()) continue;
                    if (gem.getCount() != 1 || i >= gems.size() || !gems.get(i).isValid()
                            || !gem.is(Apoth.Items.GEM.value()))
                        return Result.held(Status.INVALID_COMPONENT, generation);
                    ItemInfo info = ItemInfo.fromStack(gem);
                    if (!info.hasModifiedComponents() || EMCMappingHandler.getStoredEmcValue(info) <= 0)
                        return Result.held(Status.UNPRICED_RESOURCE, generation);
                    long value = EffectiveStackEmc.evaluate(gem).unitEmc();
                    if (value <= 0) return Result.held(Status.UNPRICED_RESOURCE, generation);
                    if (new ApotheosisGemComponentGuard().recalculateEMC(info, value) != value)
                        return Result.held(Status.INVALID_COMPONENT, generation);
                    gemValue = UpgradeResourceEmc.addGem(gemValue, value);
                }
            }
            if (generation != EMCMappingHandler.getLoadIndex())
                return Result.held(Status.MAP_NOT_READY, generation);
            return new Result(Status.VALUED, reforge, gemValue, Math.addExact(reforge, gemValue), generation);
        } catch (ArithmeticException ex) {
            return Result.held(Status.OVERFLOW, generation);
        } catch (RuntimeException | LinkageError ex) {
            return Result.held(Status.PROVIDER_FAILURE, generation);
        }
    }
}
