package com.circulation.applied_tic.storage;

import static com.circulation.applied_tic.part.CellModifier.COMPRESSION;
import static com.circulation.applied_tic.part.CellModifier.EFFICIENCY;
import static com.circulation.applied_tic.part.CellModifier.INDEXING;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.circulation.applied_tic.part.MEPartMaterial;

import tconstruct.library.TConstructRegistry;

public record CellStats(long bytes, int types, int bytesPerType, int itemsPerByte, double idleDrain, int baseBytes,
    int multiplier) {

    public static final String TOOL_TAG = "InfiTool";
    public static final int MAX_TYPES = 63;
    public static final int UPGRADE_SLOTS = 5;
    private static final CellStats EMPTY = new CellStats(0, 0, 0, 8, 0, 0, 0);
    private static final int AE_1K_ITEMS = (1024 - 8) * 8;
    private static final double LOG_FOUR = Math.log(4);

    public static int storedTypes(NBTTagCompound tag) {
        return Math.max(0, tag.getInteger("CellTypes"));
    }

    public static NBTTagCompound toolTag(ItemStack stack) {
        return stack != null && stack.hasTagCompound() ? stack.getTagCompound()
            .getCompoundTag(TOOL_TAG) : new NBTTagCompound();
    }

    public static MEPartMaterial component(ItemStack stack) {
        return MEPartMaterial.getMaterial(toolTag(stack).getInteger("Accessory"));
    }

    public static CellStats of(ItemStack stack) {
        var tag = toolTag(stack);
        var component = MEPartMaterial.getMaterial(tag.getInteger("Accessory"));
        if (component == null || !tag.hasKey("Head") || !tag.hasKey("Handle")) return EMPTY;

        var head = TConstructRegistry.toolMaterials.get(tag.getInteger("Head"));
        var handle = TConstructRegistry.toolMaterials.get(tag.getInteger("Handle"));
        if (head == null || handle == null) return EMPTY;

        // A normal TiC tool combines the head durability and handle modifier. GTNH ranges from flint
        // to hundreds of millions of durability, so each additional point gives a smaller capacity gain.
        long durability = Math.max(1L, (long) (head.durability() * (double) handle.handleDurability()));
        double root = Math.sqrt(durability);
        // AE2 requires the final capacity to be a multiple of eight bytes.
        int baseBytes = 512 + 8 * (int) Math.round(144 * root / (root + 24));
        long bytes = (long) baseBytes * component.multiplier();
        int levels = Math.max(0, head.harvestLevel()) + Math.max(0, handle.harvestLevel());
        int types = Math.min(MAX_TYPES, 27 + 3 * levels);
        int perType = (int) Math.ceilDiv(bytes * (8 - INDEXING.level(tag)), 1024L);
        int perByte = 8 + COMPRESSION.level(tag);

        // Stock AE2 draws 0.5 AE/t at 8,128 items and another 0.5 for each fourfold capacity increase.
        long singleTypeItems = (bytes - perType) * perByte;
        double ratio = (double) singleTypeItems / AE_1K_ITEMS;
        double drain = Math.max(0.25, 0.5 + 0.5 * Math.log(ratio) / LOG_FOUR);
        drain = Math.round(drain * (10 - EFFICIENCY.level(tag)) * 10) / 100.0;
        return new CellStats(bytes, types, perType, perByte, drain, baseBytes, component.multiplier());
    }

    public long itemsPerXp() {
        // A full single-type fill earns about as much XP as 127 stacks in an AE2 1k cell.
        return Math.max(1L, Math.round(capacity(1) / (AE_1K_ITEMS / 64.0)));
    }

    public long usedBytes(long items, long storedTypes) {
        return storedTypes * bytesPerType + Math.ceilDiv(items, itemsPerByte);
    }

    public long capacity(long storedTypes) {
        return Math.max(0, bytes - storedTypes * bytesPerType) * itemsPerByte;
    }
}
