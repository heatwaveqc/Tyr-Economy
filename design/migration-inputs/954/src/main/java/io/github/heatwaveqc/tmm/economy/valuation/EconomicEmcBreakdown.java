package io.github.heatwaveqc.tmm.economy.valuation;

/** Checked per-unit composition, economic reference only. */
public record EconomicEmcBreakdown(long base, long enchantments, long reforge, long gems, long unit, long total) {
    public static EconomicEmcBreakdown of(long base, long enchantments, long reforge, long gems, int count) {
        if (base <= 0 || enchantments < 0 || reforge < 0 || gems < 0 || count <= 0)
            throw new IllegalArgumentException("Unpriced substrate or invalid premium");
        long unit = Math.addExact(Math.addExact(base, enchantments), Math.addExact(reforge, gems));
        return new EconomicEmcBreakdown(base, enchantments, reforge, gems, unit, Math.multiplyExact(unit, (long) count));
    }
}
