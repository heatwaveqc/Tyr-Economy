package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Source-aligned 2-base-EMC fuel quote, debit, admission, and buffer.
 * Exact binary count checks keep native time and physical fuel unchanged. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.gameObjs.block_entities.DMFurnaceBlockEntity", remap = false)
public abstract class DenominationMatterFurnaceMixin {
    @ModifyConstant(method = {
        "getEmcInsertLimit()J",
        "tickServer(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lmoze_intel/projecte/gameObjs/block_entities/DMFurnaceBlockEntity;)V"
    }, constant = @Constant(longValue = 2L), require = 5, expect = 5, allow = 5)
    private static long tmm$scaleFuelCost(long baseCost) {
        return ResourceRateConfig.denomination().fixedCost(baseCost);
    }
    @ModifyConstant(method = "<init>(Lmoze_intel/projecte/gameObjs/registration/impl/BlockEntityTypeRegistryObject;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)V",
        constant = @Constant(longValue = 64L), require = 1)
    private static long tmm$scaleBuffer(long baseCapacity) {
        return ResourceRateConfig.denomination().longCapacity(baseCapacity);
    }
}
