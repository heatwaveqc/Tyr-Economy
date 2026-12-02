package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.compat.EconomyMixinRequirements;
import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Decide before resolving optional target types, not after injection. */
public final class EconomyEnchantingMixinPlugin implements IMixinConfigPlugin {
    private static final String PREFIX = "io.github.heatwaveqc.tmm.economy.mixin.";
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return mixinClassName.startsWith(PREFIX)
            && EconomyMixinRequirements.enabled(mixinClassName.substring(PREFIX.length()),
                NeoForgeProviderVersions.early());
    }
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
