package io.github.heatwaveqc.tmm.economy.runtime.curios.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Exact audited ABI only. If a participating provider changes, do not
 * enable the layout while its compatibility adapter is unavailable. */
public final class CuriousLayoutMixinPlugin implements IMixinConfigPlugin {
    private static boolean pinned(LoadingModList list, String id, String version) {
        return list.getMods().stream().anyMatch(m -> m.getModId().equals(id)
            && m.getVersion().toString().equals(version));
    }
    private static boolean absentOrPinned(LoadingModList list, String id, String version) {
        return list.getMods().stream().noneMatch(m -> m.getModId().equals(id)) || pinned(list, id, version);
    }
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        LoadingModList list = LoadingModList.get();
        if (list == null || !pinned(list, "curios", "9.6.1+1.21.1")
            || !absentOrPinned(list, "cataclysm", "3.33")
            || !absentOrPinned(list, "enigmaticlegacyplus", "1.21.1-1.1.2")
            || !absentOrPinned(list, "goety", "3.2.3")) return false;
        String name = mixin.substring(mixin.lastIndexOf('.') + 1);
        return switch (name) {
            case "CuriosPlayerDefinitionsMixin", "CuriosLegacyInventoryMixin" -> true;
            case "CataclysmCuriousAliasMixin" -> pinned(list, "cataclysm", "3.33");
            default -> false;
        };
    }
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
