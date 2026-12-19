package com.circulation.applied_tic.storage;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.function.Predicate;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.util.item.AEItemStack;

public class CellPreview {

    public static final String ENTRIES = "CellPreview";
    public static final String REVISION = "CellRevision";
    private static final int TAG_BUDGET = 256;
    private static final int MAX_NAME = 64;

    private CellPreview() {}

    // Never mirror a container's entire inventory into its host's network packet.
    private static NBTTagCompound displayTag(NBTTagCompound tag) throws IOException {
        var counter = new DataOutputStream(OutputStream.nullOutputStream());
        CompressedStreamTools.write(tag, counter);
        if (counter.size() <= TAG_BUDGET) return tag;
        var reduced = new NBTTagCompound();
        var name = tag.getCompoundTag("display")
            .getString("Name");
        if (!name.isEmpty()) {
            var display = new NBTTagCompound();
            int end = Math.min(MAX_NAME, name.length());
            if (Character.isHighSurrogate(name.charAt(end - 1))) end--;
            display.setString("Name", name.substring(0, end));
            reduced.setTag("display", display);
        } else if (tag.hasKey(CellStats.TOOL_TAG, Constants.NBT.TAG_COMPOUND)) {
            // Tinkers' Construct derives an unnamed tool's display name from its head.
            var tool = new NBTTagCompound();
            tool.setInteger(
                "Head",
                tag.getCompoundTag(CellStats.TOOL_TAG)
                    .getInteger("Head"));
            reduced.setTag(CellStats.TOOL_TAG, tool);
        }
        return reduced;
    }

    public static NBTTagCompound entry(IAEItemStack item, int slot) throws IOException {
        var entry = new NBTTagCompound();
        entry.setString("Name", Item.itemRegistry.getNameForObject(item.getItem()));
        entry.setInteger("Damage", item.getItemDamage());
        entry.setLong("Cnt", item.getStackSize());
        var tag = item.getTagCompound();
        if (tag != null) {
            var original = tag.getNBTTagCompoundCopy();
            var preview = displayTag(original);
            // Keep distinct large NBT variants separate in the client's AE2 list.
            if (preview != original) preview.setByte("AppliedTiCPreviewSlot", (byte) slot);
            entry.setTag("tag", preview);
        }
        return entry;
    }

    public static boolean matches(NBTTagCompound tag, int revision, int types) {
        if (!tag.hasKey(REVISION, Constants.NBT.TAG_INT) || tag.getInteger(REVISION) != revision) return false;
        return types == 0 ? !tag.hasKey(ENTRIES) : entries(tag).tagCount() == types;
    }

    public static NBTTagList entries(NBTTagCompound tag) {
        return tag.getTagList(ENTRIES, Constants.NBT.TAG_COMPOUND);
    }

    public static long remainingInSlots(NBTTagCompound tag, long limit) {
        var entries = entries(tag);
        long remaining = 0;
        int size = Math.min(CellStats.MAX_TYPES, entries.tagCount());
        for (int i = 0; i < size; i++) {
            long count = entries.getCompoundTagAt(i)
                .getLong("Cnt");
            if (count > 0) remaining += Math.max(0, limit - count);
        }
        return remaining;
    }

    public static void collect(NBTTagCompound tag, IItemList<IAEItemStack> out, Predicate<IAEItemStack> filter) {
        if (tag == null || !tag.hasKey(ENTRIES, Constants.NBT.TAG_LIST)) return;
        var entries = entries(tag);
        int limit = Math.min(CellStats.MAX_TYPES, entries.tagCount());
        for (int i = 0; i < limit; i++) {
            var entry = entries.getCompoundTagAt(i);
            long count = entry.getLong("Cnt");
            if (count <= 0 || !(Item.itemRegistry.getObject(entry.getString("Name")) instanceof Item item)) continue;
            var stack = new ItemStack(item, 1, entry.getInteger("Damage"));
            if (entry.hasKey("tag", Constants.NBT.TAG_COMPOUND)) stack.setTagCompound(entry.getCompoundTag("tag"));
            var stored = AEItemStack.create(stack)
                .setStackSize(count);
            if (filter.test(stored)) out.addStorage(stored);
        }
    }
}
