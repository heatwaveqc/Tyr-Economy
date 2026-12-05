package io.github.heatwaveqc.tmm.economy;

import io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollInk;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;

class CuriousScrollInkTest {
    @Test void trimsPaddingKeepsAlphaAndCentersWithoutUpscaling() {
        int[] pixels = new int[16*16];
        pixels[7*16+5] = 0xff000000;
        pixels[7*16+6] = 0x80000000;
        int[] out = CuriousScrollInk.project(16,16,pixels,false);
        assertEquals(32*32,out.length);
        assertEquals(0xff303e4b,out[15*32+15]);
        assertEquals(0x80303e4b,out[15*32+16]);
        assertEquals(2,Arrays.stream(out).filter(x->x!=0).count());
    }
    @Test void removesOnlyTheDeclaredGuiBackground() {
        int[] pixels={0xff8b8b8b,0xffffffff,0xff8b8b8b,0xff8b8b8b};
        int[] out=CuriousScrollInk.project(2,2,pixels,true);
        assertEquals(1,Arrays.stream(out).filter(x->x!=0).count());
        assertEquals(0xff303e4b,out[15*32+15]);
        assertEquals(4,Arrays.stream(CuriousScrollInk.project(2,2,pixels,false)).filter(x->x!=0).count());
    }
    @Test void downsamplesToSixteenAndRejectsInvalidOrEmptySources() {
        int[] pixels=new int[32*24]; Arrays.fill(pixels,0xff000000);
        int[] out=CuriousScrollInk.project(32,24,pixels,false);
        assertEquals(16*12,Arrays.stream(out).filter(x->x!=0).count());
        assertThrows(IllegalArgumentException.class,()->CuriousScrollInk.project(1,1,new int[1],false));
        assertThrows(IllegalArgumentException.class,()->CuriousScrollInk.project(257,1,new int[257],false));
    }
}
