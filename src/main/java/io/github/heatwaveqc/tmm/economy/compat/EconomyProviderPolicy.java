package io.github.heatwaveqc.tmm.economy.compat;

import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;

/** Economy owns these feature requirements; Library supplies metadata only.
 * Presence-only legacy checks are NOT certification of arbitrary provider ABIs.
 * Keep ProjectE required until full optional-linkage and version audit passes.
 */
public final class EconomyProviderPolicy {
    private EconomyProviderPolicy() {}
    public static boolean projectE(ProviderVersions v) { return v.present("projecte"); }
    public static boolean denominationGraph(ProviderVersions v) { return v.exact("projecte", "1.1.0"); }
    public static boolean denominationExpansion(ProviderVersions v) {
        return denominationGraph(v) && v.exact("projectexpansion", "1.0.6");
    }
    public static boolean expansion(ProviderVersions v) { return projectE(v) && v.present("projectexpansion"); }
    public static boolean energy(ProviderVersions v) { return projectE(v) && v.exact("projecte_energy", "0.1.4"); }
    public static boolean manaConverter(ProviderVersions v) { return projectE(v) && v.present("botania"); }
    public static boolean sourceConverter(ProviderVersions v) { return projectE(v) && v.present("ars_nouveau"); }
    public static boolean shopStock(ProviderVersions v) { return projectE(v) && v.present("qshop"); }
    public static boolean shopStages(ProviderVersions v) { return v.present("qshop") && v.present("kubejs"); }
    public static boolean shopCodec(ProviderVersions v) { return v.exact("qshop", "1.8.5"); }
    public static boolean shopToolbar(ProviderVersions v) {
        return v.present("qshop") && v.present("ftbquests") && v.present("ftblibrary");
    }
    public static boolean enchanting(ProviderVersions v) {
        return v.present("improvableskills") && v.present("apotheosis") && v.present("apothic_enchanting");
    }
    public static boolean anvil(ProviderVersions v) {
        return enchanting(v) && v.exact("occultism", "1.227.0");
    }
    public static boolean eidolon(ProviderVersions v) {
        return enchanting(v) && v.exact("eidolon_repraised", "0.5.0.8");
    }
    public static boolean jade(ProviderVersions v) { return v.exact("jade", "15.10.6+neoforge"); }
    public static boolean titanium(ProviderVersions v) { return v.exact("titanium", "4.0.56"); }
}
