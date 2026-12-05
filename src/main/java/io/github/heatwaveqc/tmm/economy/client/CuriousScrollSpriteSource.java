package io.github.heatwaveqc.tmm.economy.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollInk;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;

/** Compose the actual installed provider's slot sprite during CLIENT atlas reload.
 * No third-party PNGs in the shipped module, no files written, no server linkage.
 * Missing/invalid resources degrade to the generic installed glyph, then blank. */
@EventBusSubscriber(modid = "tmm_economy", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public record CuriousScrollSpriteSource(ResourceLocation resource, ResourceLocation sprite, boolean greyBackground)
        implements SpriteSource {
    private static final ResourceLocation GENERIC =
        ResourceLocation.fromNamespaceAndPath("curios", "slot/empty_curio_slot");
    public static final MapCodec<CuriousScrollSpriteSource> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            ResourceLocation.CODEC.fieldOf("resource").forGetter(CuriousScrollSpriteSource::resource),
            ResourceLocation.CODEC.fieldOf("sprite").forGetter(CuriousScrollSpriteSource::sprite),
            Codec.BOOL.optionalFieldOf("grey_background", false).forGetter(CuriousScrollSpriteSource::greyBackground)
        ).apply(instance, CuriousScrollSpriteSource::new));
    private static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);
    @SubscribeEvent
    public static void register(RegisterSpriteSourceTypesEvent event) {
        event.register(ResourceLocation.fromNamespaceAndPath("tyr_progression", "curious_scroll_ink"), TYPE);
    }
    @Override public SpriteSourceType type() { return TYPE; }
    @Override public void run(ResourceManager manager, Output output) {
        // Restrict output to this module's scroll atlas namespace. Resource packs
        // can replace the source art through ordinary resource-manager precedence.
        if (!sprite.getNamespace().equals("tyr_progression")
                || !sprite.getPath().matches("item/curious_scroll/[a-z0-9_]{1,64}")
                || sprite.getPath().endsWith("/parchment")) return;
        output.add(sprite, loader -> compose(manager));
    }
    private SpriteContents compose(ResourceManager manager) {
        int[] pixels;
        try { pixels = read(manager, resource, greyBackground); }
        catch (Exception e) {
            com.mojang.logging.LogUtils.getLogger().warn("Missing or invalid native Curious Scroll glyph {}; using installed generic glyph", resource, e);
            try { pixels = read(manager, GENERIC, false); }
            catch (Exception ignored) { pixels = new int[CuriousScrollInk.SIDE*CuriousScrollInk.SIDE]; }
        }
        int side = CuriousScrollInk.SIDE;
        NativeImage result = new NativeImage(side, side, true);
        try {
            for (int y=0;y<side;y++) for(int x=0;x<side;x++) result.setPixelRGBA(x,y,pixels[y*side+x]);
            return new SpriteContents(sprite, new FrameSize(side,side), result, ResourceMetadata.EMPTY);
        } catch (RuntimeException e) { result.close(); throw e; }
    }
    private static int[] read(ResourceManager manager, ResourceLocation id, boolean grey) throws java.io.IOException {
        var resource = manager.getResource(SpriteSource.TEXTURE_ID_CONVERTER.idToFile(id))
            .orElseThrow(() -> new java.io.IOException("Slot sprite absent: "+id));
        try (var stream=resource.open(); var image=NativeImage.read(stream)) {
            int w=image.getWidth(), h=image.getHeight();
            if(w<1||h<1||w>256||h>256) throw new java.io.IOException("Unexpected slot sprite size");
            int[] pixels=new int[w*h];
            for(int y=0;y<h;y++) for(int x=0;x<w;x++) pixels[y*w+x]=image.getPixelRGBA(x,y);
            return CuriousScrollInk.project(w,h,pixels,grey);
        }
    }
}
