package io.github.heatwaveqc.tmm.economy.valuation;

/** Checked component premiums. These figures are economic reference only:
 * no registration in the ProjectE mapping or conversion paths. */
public final class UpgradeResourceEmc {
    private UpgradeResourceEmc() {}

    public static long reforge(long materialUnitEmc, int materialCount,
                               long sigilUnitEmc, int sigilCount, long xpPoints) {
        if (materialCount <= 0 || materialUnitEmc <= 0 || sigilCount < 0
                || sigilUnitEmc < 0 || (sigilCount > 0 && sigilUnitEmc == 0))
            throw new IllegalArgumentException("Unpriced or invalid reforge input");
        long materials = Math.multiplyExact(materialUnitEmc, (long) materialCount);
        long sigils = Math.multiplyExact(sigilUnitEmc, (long) sigilCount);
        return Math.addExact(Math.addExact(materials, sigils), ExperienceEmc.fromPoints(xpPoints));
    }

    public static long addGem(long subtotal, long canonicalGemEmc) {
        if (subtotal < 0 || canonicalGemEmc <= 0)
            throw new IllegalArgumentException("Unpriced or invalid gem");
        return Math.addExact(subtotal, canonicalGemEmc);
    }
}
