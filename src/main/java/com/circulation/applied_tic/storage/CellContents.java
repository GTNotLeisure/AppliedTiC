package com.circulation.applied_tic.storage;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Predicate;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

import com.circulation.applied_tic.AppliedTiC;

import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.util.item.AEItemStack;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

public class CellContents {

    public static final String ID = "CellId";
    private final UUID id;
    private final CellFile file;
    private final IAEItemStack[] slots = new IAEItemStack[CellStats.MAX_TYPES];
    private final Object2IntOpenHashMap<IAEItemStack> index = new Object2IntOpenHashMap<>();
    private long occupied;
    private long count;
    private volatile boolean initialized;
    private int previousRevision;
    private int changedSlot = -1;

    public CellContents(Path directory, UUID id) throws IOException {
        this.id = id;
        file = new CellFile(directory.resolve(id + ".atc"));
        index.defaultReturnValue(-1);
        var data = file.read();
        if (data != null) {
            load(data);
            initialized = true;
        }
    }

    public UUID id() {
        return id;
    }

    public boolean initialized() {
        return initialized;
    }

    public synchronized long count() {
        return count;
    }

    public synchronized int types() {
        return index.size();
    }

    public synchronized long amountOf(IAEItemStack item) {
        int slot = index.getInt(item);
        return slot < 0 ? 0 : slots[slot].getStackSize();
    }

    public synchronized long remainingInSlots(long limit) {
        long remaining = 0;
        for (long bits = occupied; bits != 0; bits &= bits - 1) {
            remaining += Math.max(0, limit - slots[Long.numberOfTrailingZeros(bits)].getStackSize());
        }
        return remaining;
    }

    public synchronized boolean sync(NBTTagCompound tag) {
        if (!initialized) return false;
        int types = index.size();
        if (tag.getLong("ic") == count && tag.hasKey("CellTypes")
            && tag.getInteger("CellTypes") == types
            && !tag.hasKey("it")
            && CellPreview.matches(tag, file.revision(), types)) return false;
        tag.setLong("ic", count);
        // AE2 uses "it" to scan inline entries when checking nested cells. Only the item count is shared.
        tag.removeTag("it");
        tag.setInteger("CellTypes", types);
        try {
            if (types == 0) {
                tag.removeTag(CellPreview.ENTRIES);
            } else if (changedSlot >= 0 && CellPreview.matches(tag, previousRevision, types)) {
                int position = Long.bitCount(occupied & ((1L << changedSlot) - 1));
                CellPreview.entries(tag)
                    .getCompoundTagAt(position)
                    .setLong("Cnt", slots[changedSlot].getStackSize());
            } else {
                var entries = new NBTTagList();
                for (long bits = occupied; bits != 0; bits &= bits - 1) {
                    int slot = Long.numberOfTrailingZeros(bits);
                    entries.appendTag(CellPreview.entry(slots[slot], slot));
                }
                tag.setTag(CellPreview.ENTRIES, entries);
            }
            tag.setInteger(CellPreview.REVISION, file.revision());
        } catch (IOException | RuntimeException e) {
            // A display failure must never turn a committed transfer into a failed transfer.
            tag.removeTag(CellPreview.ENTRIES);
            tag.removeTag(CellPreview.REVISION);
            AppliedTiC.LOG.warn("Unable to prepare a display preview for cell {}", id, e);
        }
        return true;
    }

    public synchronized void collect(IItemList<IAEItemStack> out, Predicate<IAEItemStack> filter) {
        for (long bits = occupied; bits != 0; bits &= bits - 1) {
            var item = slots[Long.numberOfTrailingZeros(bits)];
            if (filter.test(item)) out.addStorage(item);
        }
    }

    private void put(int slot, IAEItemStack item) {
        if (item == null) {
            index.removeInt(slots[slot]);
            occupied &= ~(1L << slot);
        } else {
            index.put(item, slot);
            occupied |= 1L << slot;
        }
        slots[slot] = item;
    }

    private void load(NBTTagCompound data) throws IOException {
        if (!id.toString()
            .equals(data.getString(ID)) || !(data.getTag("Items") instanceof NBTTagList entries)
            || entries.tagCount() > slots.length
            || entries.tagCount() > 0 && entries.func_150303_d() != Constants.NBT.TAG_COMPOUND) {
            throw new IOException("Invalid cell identity or contents");
        }
        for (int i = 0; i < entries.tagCount(); i++) {
            var entry = entries.getCompoundTagAt(i);
            int slot = entry.getByte("Slot");
            if (!entry.hasKey("Slot") || slot < 0
                || slot >= slots.length
                || slots[slot] != null
                || file.amount(slot) <= 0) {
                throw new IOException("Invalid cell slot");
            }
            String name = entry.getString("Name");
            if (!(Item.itemRegistry.getObject(name) instanceof Item item))
                throw new IOException("Missing item " + name);
            var stack = new ItemStack(item, 1, entry.getInteger("Damage"));
            if (entry.hasKey("tag", Constants.NBT.TAG_COMPOUND)) stack.setTagCompound(entry.getCompoundTag("tag"));
            var stored = AEItemStack.create(stack);
            if (index.containsKey(stored)) throw new IOException("Duplicate item " + name);
            put(
                slot,
                stored.empty()
                    .setStackSize(file.amount(slot)));
            count = Math.addExact(count, file.amount(slot));
        }
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == null && file.amount(i) != 0) throw new IOException("Missing item definition");
        }
    }

    private NBTTagCompound definitions(ItemStack cell, int changed, IAEItemStack replacement) throws IOException {
        var data = new NBTTagCompound();
        data.setString(ID, id.toString());
        data.setTag(CellStats.TOOL_TAG, CellStats.toolTag(cell));
        var entries = new NBTTagList();
        for (int slot = 0; slot < slots.length; slot++) {
            var item = slot == changed ? replacement : slots[slot];
            if (item == null) continue;
            String name = Item.itemRegistry.getNameForObject(item.getItem());
            if (name == null) throw new IOException("Cannot store unregistered item");
            var entry = new NBTTagCompound();
            entry.setInteger("Damage", item.getItemDamage());
            var tag = item.getTagCompound();
            if (tag != null) entry.setTag("tag", tag.getNBTTagCompoundCopy());
            entry.setByte("Slot", (byte) slot);
            entry.setString("Name", name);
            entries.appendTag(entry);
        }
        data.setTag("Items", entries);
        return data;
    }

    public synchronized void change(ItemStack cell, IAEItemStack item, long delta) throws IOException {
        int slot = index.getInt(item);
        boolean insert = slot < 0;
        if (insert) slot = Long.numberOfTrailingZeros(~occupied);
        long amount = Math.addExact(insert ? 0 : slots[slot].getStackSize(), delta);
        long total = Math.addExact(count, delta);
        if (slot >= slots.length || amount < 0 || insert && amount == 0) throw new IOException("Invalid cell change");
        int revision = file.revision();
        if (insert || amount == 0) {
            var replacement = insert ? item.empty()
                .setStackSize(amount) : null;
            file.write(slot, amount, definitions(cell, slot, replacement));
            put(slot, replacement);
        } else {
            file.write(slot, amount, null);
            slots[slot].setStackSize(amount);
        }
        previousRevision = revision;
        changedSlot = insert || amount == 0 ? -1 : slot;
        count = total;
        initialized = true;
    }
}
