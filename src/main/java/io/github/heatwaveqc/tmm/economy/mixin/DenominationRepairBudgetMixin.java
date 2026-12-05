package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import java.util.stream.LongStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Dust is already mapped. Prevent a wrapped native sum from being used
 * as a repair budget; preserve legacy behavior at unit denomination. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.gameObjs.customRecipes.RecipesCovalenceRepair", remap = false)
public abstract class DenominationRepairBudgetMixin {
    @Redirect(method = "findIngredients(Lnet/minecraft/world/item/crafting/CraftingInput;)Lmoze_intel/projecte/gameObjs/customRecipes/RecipesCovalenceRepair$RepairTargetInfo;",
        at = @At(value = "INVOKE", target = "Ljava/util/stream/LongStream;sum()J"), require = 1)
    private long tmm$checkedDustBudget(LongStream dust) {
        var scale = ResourceRateConfig.denomination();
        return scale.multiplier() == 1 ? dust.sum() : scale.repairBudget(dust);
    }
}
