package com.arcanecore.research;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.capabilities.IPlayerKnowledge;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchCategory;
import thaumcraft.api.research.theorycraft.ResearchTableData;

import java.util.ArrayList;
import java.util.List;

/** Direct Thaumcraft 6 API operations used by the research-table Mixins. */
public final class ThaumcraftResearchAdapter {
    private static final String OBSERVATION_REMAINDER = "arcane_core_observation_raw_tenths";
    private static final String THEORY_REMAINDER = "arcane_core_theory_raw_tenths";

    private ThaumcraftResearchAdapter() {
    }

    public static int getMaximumAvailableInspiration(EntityPlayer player) {
        return Math.max(0, ResearchTableData.getAvailableInspiration(player));
    }

    /** Each inspiration contributes 0.6 knowledge points of a random type. */
    public static void grantRandomKnowledge(EntityPlayer player, int inspirations) {
        if (inspirations <= 0) {
            return;
        }

        NBTTagCompound persistent = player.getEntityData();
        for (int index = 0; index < inspirations; index++) {
            boolean theory = player.world.rand.nextBoolean();
            IPlayerKnowledge.EnumKnowledgeType type = theory
                    ? IPlayerKnowledge.EnumKnowledgeType.THEORY
                    : IPlayerKnowledge.EnumKnowledgeType.OBSERVATION;
            String remainderKey = theory ? THEORY_REMAINDER : OBSERVATION_REMAINDER;
            int pendingRawTenths = Math.max(0, persistent.getInteger(remainderKey))
                    + type.getProgression() * 6;
            int wholeRawKnowledge = pendingRawTenths / 10;
            if (wholeRawKnowledge > 0) {
                ResearchCategory category = chooseCategory(player);
                if (category != null && ThaumcraftApi.internalMethods.addKnowledge(
                        player, type, category, wholeRawKnowledge)) {
                    pendingRawTenths %= 10;
                }
            }
            persistent.setInteger(remainderKey, pendingRawTenths);
        }
    }

    private static ResearchCategory chooseCategory(EntityPlayer player) {
        List<ResearchCategory> categories = new ArrayList<ResearchCategory>(
                ResearchCategories.researchCategories.values());
        if (categories.isEmpty()) {
            return ResearchCategories.getResearchCategory("BASICS");
        }
        return categories.get(player.world.rand.nextInt(categories.size()));
    }
}
