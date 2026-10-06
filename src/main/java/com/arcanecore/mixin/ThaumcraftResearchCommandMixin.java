package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralKnowledgeShareCompat;
import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thaumcraft.api.capabilities.IPlayerKnowledge;
import thaumcraft.api.capabilities.ThaumcraftCapabilities;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchEntry;

/** Expands /tc research so its prerequisite tree is unlocked for testing. */
@Mixin(value = thaumcraft.common.lib.CommandThaumcraft.class, remap = false)
public abstract class ThaumcraftResearchCommandMixin {
    @Inject(method = "func_184881_a", at = @At("HEAD"), require = 0, remap = false)
    private void arcaneCore$unlockResearchTree(MinecraftServer server, ICommandSender sender,
            String[] args, CallbackInfo callbackInfo) {
        if (server == null || sender == null || args == null || args.length < 3
                || !"research".equalsIgnoreCase(args[0])
                || "*".equals(args[2])) {
            return;
        }
        EntityPlayer player;
        try {
            player = CommandBase.getPlayer(server, sender, args[1]);
        } catch (Throwable ignored) {
            return;
        }
        if (player == null) {
            return;
        }
        unlockResearchTree(player, normalizeResearchKey(args[2]), new LinkedHashSet<String>());
    }

    private static void unlockResearchTree(EntityPlayer player, String key, Set<String> visiting) {
        if (player == null || key == null || key.isEmpty() || !visiting.add(key)) {
            return;
        }
        ResearchEntry entry = ResearchCategories.getResearch(key);
        if (entry == null) {
            return;
        }
        String[] parents = entry.getParents();
        if (parents != null) {
            for (String parent : parents) {
                if (parent != null && !parent.startsWith("!")) {
                    unlockResearchTree(player, normalizeResearchKey(parent), visiting);
                }
            }
        }
        String[] siblings = entry.getSiblings();
        if (siblings != null) {
            for (String sibling : siblings) {
                unlockResearchTree(player, normalizeResearchKey(sibling), visiting);
            }
        }
        completeResearch(player, key);
    }

    private static void completeResearch(EntityPlayer player, String key) {
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge == null || knowledge.isResearchComplete(key)) {
            return;
        }
        ResearchEntry entry = ResearchCategories.getResearch(key);
        knowledge.addResearch(key);
        knowledge.setResearchFlag(key, IPlayerKnowledge.EnumResearchFlag.RESEARCH);
        int completedStage = entry != null && entry.getStages() != null
                ? entry.getStages().length + 1 : 3;
        knowledge.setResearchStage(key, completedStage);
        if (player instanceof EntityPlayerMP) {
            knowledge.sync((EntityPlayerMP) player);
        }
        AstralKnowledgeShareCompat.syncNativeProgressionFromResearch(player, key);
    }

    private static String normalizeResearchKey(String key) {
        if (key == null) {
            return "";
        }
        String normalized = key.trim();
        if (normalized.startsWith("research.")) {
            normalized = normalized.substring("research.".length());
        }
        if (normalized.endsWith(".name") || normalized.endsWith(".text")) {
            normalized = normalized.substring(0, normalized.length() - 5);
        }
        return normalized;
    }
}
