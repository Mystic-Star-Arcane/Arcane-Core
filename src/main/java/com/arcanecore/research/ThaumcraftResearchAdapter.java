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

/** Direct Thaumcraft 6 API operations used by the research-table Mixin. */
public final class ThaumcraftResearchAdapter {
    private static final String OBSERVATION_REMAINDER = "arcane_core_observation_remainder_tenths";
    private static final String THEORY_REMAINDER = "arcane_core_theory_remainder_tenths";

    private ThaumcraftResearchAdapter() {
    }

    public static int getMaximumAvailableInspiration(EntityPlayer player) {
        return Math.max(0, ResearchTableData.getAvailableInspiration(player));
    }

    public static void grantRandomKnowledge(EntityPlayer player, int inspirations) {
        if (inspirations <= 0) {
            return;
        }

        NBTTagCompound data = player.getEntityData();
        for (int index = 0; index < inspirations; index++) {
            boolean theory = player.world.rand.nextBoolean();
            String remainderKey = theory ? THEORY_REMAINDER : OBSERVATION_REMAINDER;
            int pendingTenths = Math.max(0, data.getInteger(remainderKey)) + 6;
            int wholePoints = pendingTenths / 10;
            if (wholePoints > 0) {
                ResearchCategory category = chooseCategory(player);
                if (category != null && ThaumcraftApi.internalMethods.addKnowledge(
                        player,
                        theory ? IPlayerKnowledge.EnumKnowledgeType.THEORY : IPlayerKnowledge.EnumKnowledgeType.OBSERVATION,
                        category,
                        wholePoints)) {
                    pendingTenths %= 10;
                }
            }
            data.setInteger(remainderKey, pendingTenths);
        }
    }

    private static ResearchCategory chooseCategory(EntityPlayer player) {
        List<ResearchCategory> categories = new ArrayList<ResearchCategory>(ResearchCategories.researchCategories.values());
        if (categories.isEmpty()) {
            return ResearchCategories.getResearchCategory("BASICS");
        }
        return categories.get(player.world.rand.nextInt(categories.size()));
    }
}
