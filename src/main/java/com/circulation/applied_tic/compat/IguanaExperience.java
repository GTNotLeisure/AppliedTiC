package com.circulation.applied_tic.compat;

import java.lang.ref.WeakReference;
import java.util.UUID;
import java.util.function.ObjLongConsumer;

import net.minecraft.item.ItemStack;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.FakePlayer;

import com.circulation.applied_tic.storage.CellStats;
import com.mojang.authlib.GameProfile;

import iguanaman.iguanatweakstconstruct.leveling.LevelingLogic;
import iguanaman.iguanatweakstconstruct.reference.Config;
import tconstruct.library.TConstructRegistry;

public class IguanaExperience implements ObjLongConsumer<ItemStack> {

    private static final GameProfile PROFILE = new GameProfile(
        UUID.fromString("cc1f4976-9c89-4ad4-bfa1-ad167f9b2d4f"),
        "[AppliedTiCCell]");
    private static final String REMAINDER = "CellXpRemainder";

    private WeakReference<FakePlayer> player = new WeakReference<>(null);

    @Override
    public void accept(ItemStack stack, long inserted) {
        if (inserted <= 0 || !Config.toolLeveling || !Config.allowFakePlayerLeveling) return;
        var tag = CellStats.toolTag(stack);
        if (!LevelingLogic.hasXp(tag) || LevelingLogic.getLevel(tag) < 1
            || LevelingLogic.getXp(tag) < 0
            || LevelingLogic.isMaxLevel(tag)) return;

        var world = DimensionManager.getWorld(0);
        if (world == null) return;
        var stats = CellStats.of(stack);
        if (stats.bytes() == 0) return;
        long interval = stats.itemsPerXp();
        long progress = inserted + Math.max(0, tag.getLong(REMAINDER) % interval);
        tag.setLong(REMAINDER, progress % interval);
        long xp = progress / interval;
        if (xp == 0) return;
        // Iguana scales the XP target with mining speed, even for non-mining tools.
        int speed = TConstructRegistry.getMaterial(tag.getInteger("Head"))
            .toolSpeed();
        xp *= Math.max(1L, Math.ceilDiv(speed, 1600L));

        var actor = player.get();
        if (actor == null || actor.worldObj != world) {
            actor = new FakePlayer(world, PROFILE) {

                @Override
                public void addChatMessage(IChatComponent message) {
                    // This automation player has no network connection.
                }
            };
            player = new WeakReference<>(actor);
        }

        // Iguana resets XP on level-up. Preserve the rest of a bulk insert for the next level.
        while (xp > 0 && !LevelingLogic.isMaxLevel(tag)) {
            int required = LevelingLogic.getRequiredXp(stack, tag);
            long needed = required - LevelingLogic.getXp(tag);
            // Iguana replaces a flagged tool in place on level-up. Preserve the storage host instead.
            if (needed <= 0 || 2L * tag.getInteger("CheatyXP") >= required) return;
            long award = Math.min(needed, xp);
            LevelingLogic.addXP(stack, actor, award);
            xp -= award;
        }
    }
}
