package io.github.heatwaveqc.tmm.economy.foundation;

/** Pure ABGR glyph projection, no provider assets or graphics context required.
 * Trim transparent padding, key out the reviewed gray GUI backing if requested,
 * scale down only, center on a 32px transparent canvas. */
public final class CuriousScrollInk {
    private CuriousScrollInk() {}
    public static final int SIDE = 32;
    private static final int INK = 0x00303e4b;
    private static int alpha(int pixel, boolean greyBackground) {
        return greyBackground && (pixel & 0xffffff) == 0x8b8b8b ? 0 : pixel >>> 24;
    }
    public static int[] project(int width, int height, int[] abgr, boolean greyBackground) {
        if (width < 1 || height < 1 || width > 256 || height > 256 || abgr.length != width * height)
            throw new IllegalArgumentException("Unexpected native slot sprite dimensions");
        int left = width, top = height, right = -1, bottom = -1;
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            if (alpha(abgr[y*width+x], greyBackground) == 0) continue;
            left = Math.min(left, x); right = Math.max(right, x);
            top = Math.min(top, y); bottom = Math.max(bottom, y);
        }
        if (right < left || bottom < top) throw new IllegalArgumentException("Empty native slot sprite");
        int w = right-left+1, h = bottom-top+1;
        double scale = Math.min(1, 16.0/Math.max(w,h));
        int dw = Math.max(1,(int)Math.round(w*scale)), dh = Math.max(1,(int)Math.round(h*scale));
        int[] out = new int[SIDE*SIDE];
        int ox = (SIDE-dw)/2, oy = (SIDE-dh)/2;
        for (int y = 0; y < dh; y++) for (int x = 0; x < dw; x++) {
            int sy = top + (2*y+1)*h/(2*dh), sx = left + (2*x+1)*w/(2*dw);
            int a = alpha(abgr[sy*width+sx], greyBackground);
            if (a != 0) out[(oy+y)*SIDE+ox+x] = (a<<24)|INK;
        }
        return out;
    }
}
