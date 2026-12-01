package io.github.heatwaveqc.tmm.economy.valuation;

/** Economic reference: one clean enchanted book applied to a fresh item
 * using vanilla anvil arithmetic. Never used in ProjectE conversion. */
public final class AnvilEnchantmentEmc {
    private AnvilEnchantmentEmc() {}

    public static int applicationLevels(int nativeAnvilCost, int enchantmentLevel) {
        if (nativeAnvilCost < 0 || enchantmentLevel <= 0)
            throw new IllegalArgumentException("Invalid enchantment cost or level");
        return Math.multiplyExact(Math.max(1, nativeAnvilCost / 2), enchantmentLevel);
    }

    /** Minimum exact starting XP balance to pay these levels and end at zero. */
    public static long applicationEmc(int nativeAnvilCost, int enchantmentLevel) {
        return ExperienceEmc.fromPoints(ExperienceEmc.pointsBetweenLevels(
            0, applicationLevels(nativeAnvilCost, enchantmentLevel)));
    }

    public static boolean withinVanillaLimit(int levels) {
        return levels > 0 && levels < 40;
    }
}
