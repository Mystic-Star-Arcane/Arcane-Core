import com.arcanecore.compat.ffd.OsvDeepslateNames;

public final class OsvDeepslateNamesSmoke {
    private static void expect(String actual, String expected) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    public static void main(String[] args) {
        expect(OsvDeepslateNames.targetPath("osv", "coal_ore_cavesnotcliffs_deepslate"),
                "deepslate_coal_ore");
        expect(OsvDeepslateNames.targetPath("osv", "nuclearcraft_boron_ore_cavesnotcliffs_deepslate"),
                "deepslate_compat_boron_ore");
        expect(OsvDeepslateNames.targetPath("osv", "immersiveengineering_aluminum_ore_cavesnotcliffs_deepslate"),
                "deepslate_compat_aluminium_ore");
        expect(OsvDeepslateNames.targetPath("osv", "mekanism_copper_ore_cavesnotcliffs_deepslate"),
                "deepslate_copper_ore");
        expect(OsvDeepslateNames.targetPath("osv", "mekanism_fluorite_ore_cavesnotcliffs_deepslate"),
                "deepslate_compat_fluorite_ore");
        expect(OsvDeepslateNames.targetPath("osv", "coal_ore_stone"), null);
        expect(OsvDeepslateNames.targetPath("other", "coal_ore_cavesnotcliffs_deepslate"), null);
        expect(OsvDeepslateNames.targetPath("osv", "unknown_ore_cavesnotcliffs_deepslate"), null);
        String[] installedOres = {
                "coal", "diamond", "emerald", "gold", "iron", "lapis", "redstone",
                "immersiveengineering_aluminum", "immersiveengineering_copper",
                "immersiveengineering_lead", "immersiveengineering_nickel",
                "immersiveengineering_silver", "immersiveengineering_uranium",
                "mekanism_copper", "mekanism_fluorite", "mekanism_lead",
                "mekanism_osmium", "mekanism_tin", "mekanism_uranium",
                "nuclearcraft_boron", "nuclearcraft_copper", "nuclearcraft_lead",
                "nuclearcraft_lithium", "nuclearcraft_magnesium", "nuclearcraft_thorium",
                "nuclearcraft_tin", "nuclearcraft_uranium", "thaumcraft_amber",
                "thaumcraft_cinnabar", "thermalfoundation_copper", "thermalfoundation_lead",
                "thermalfoundation_nickel", "thermalfoundation_silver", "thermalfoundation_tin"
        };
        for (String ore : installedOres) {
            if (OsvDeepslateNames.targetPath("osv", ore + "_ore_cavesnotcliffs_deepslate") == null) {
                throw new AssertionError("Missing migration for " + ore);
            }
        }
        System.out.println("Checked " + installedOres.length + " installed ore variants");
        System.out.println("OSV deepslate name smoke test passed");
    }
}
