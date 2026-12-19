package com.circulation.applied_tic.storage;

import static appeng.util.item.AEItemStackType.ITEM_STACK_TYPE;

import java.util.EnumSet;
import java.util.Optional;
import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;

import javax.annotation.Nonnull;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.circulation.applied_tic.AppliedTiC;
import com.circulation.applied_tic.handler.StorageHandler;
import com.circulation.applied_tic.items.TiCStorageCell;

import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.config.Upgrades;
import appeng.api.implementations.items.IUpgradeModule;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.ICellInventory;
import appeng.api.storage.ISaveProvider;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStackType;
import appeng.api.storage.data.IItemList;
import appeng.tile.inventory.IAEStackInventory;
import appeng.util.IterationCounter;
import appeng.util.Platform;

public class TiCCellInventory implements ICellInventory<IAEItemStack> {

    private final ItemStack stack;
    private final TiCStorageCell cell;
    private final NBTTagCompound tag;
    private final ISaveProvider host;
    private final CellStats stats;
    private final ObjLongConsumer<ItemStack> onStored;
    private final CellContents contents;
    private final boolean server;
    private final IInventory upgrades;
    private final IAEStackInventory config;
    private final EnumSet<Upgrades> cards = EnumSet.noneOf(Upgrades.class);
    private final int typeLimit;
    private final long itemLimit;
    private final long distributionLimit;

    public TiCCellInventory(ItemStack stack, ISaveProvider host, ObjLongConsumer<ItemStack> onStored) {
        if (stack == null || !(stack.getItem() instanceof TiCStorageCell storageCell) || !stack.hasTagCompound()) {
            throw new IllegalArgumentException("Expected an assembled TiC storage cell");
        }
        this.onStored = onStored;
        this.stack = stack;
        this.cell = storageCell;
        this.host = host;
        tag = stack.getTagCompound();
        stats = CellStats.of(stack);
        if (stats.bytes() == 0 || tag.hasKey("uuid")) throw new IllegalArgumentException("Invalid TiC storage cell");
        server = Platform.isServer();
        contents = server ? StorageHandler.INSTANCE.open(tag) : null;
        upgrades = cell.getUpgradesInventory(stack);
        config = cell.getConfigAEInventory(stack);
        for (int i = 0; i < upgrades.getSizeInventory(); i++) {
            var upgrade = upgrades.getStackInSlot(i);
            if (upgrade != null && upgrade.getItem() instanceof IUpgradeModule module) {
                var type = module.getType(upgrade);
                if (type != null) cards.add(type);
            }
        }

        var restriction = cell.getCellRestrictionData(stack);
        typeLimit = restriction.restrictionTypes > 0 ? restriction.restrictionTypes : stats.types();
        itemLimit = restriction.restrictionAmount > 0 ? restriction.restrictionAmount : Long.MAX_VALUE;
        int partitions = typeLimit;
        if (isDistribution() && restriction.restrictionTypes == 0) {
            int occupied = 0;
            for (int i = 0; i < config.getSizeInventory(); i++) {
                if (config.getAEStackInSlot(i) != null) occupied++;
            }
            if (occupied > 0) partitions = Math.min(partitions, occupied);
        }
        distributionLimit = partitions == 0 ? 0
            : Math.min(
                itemLimit / partitions,
                stats.capacity(partitions) / stats.itemsPerByte() / partitions * stats.itemsPerByte());
        if (contents != null && contents.sync(tag)) notifyHost();
    }

    @Override
    public IAEItemStack injectItems(IAEItemStack input, Actionable mode, BaseActionSource source) {
        if (input == null || input.getStackSize() == 0) return null;
        if (input.getStackSize() < 0 || cell.isBlackListed(input) || !StorageHandler.INSTANCE.active(tag, contents))
            return input;
        synchronized (contents) {
            return insert(input, mode);
        }
    }

    private IAEItemStack insert(IAEItemStack input, Actionable mode) {
        long current = contents.amountOf(input);
        boolean newType = current == 0;
        long accepted = Math.min(spaceFor(current, isDistribution()), input.getStackSize());
        if (accepted > 0 && mode == Actionable.MODULATE) {
            if (!StorageHandler.INSTANCE.change(stack, contents, input, accepted)) return input;
            changed(accepted);
        }

        if (accepted == input.getStackSize() || isOverflow() && (!newType || accepted > 0)) return null;
        if (accepted == 0) return input;
        return input.copy()
            .setStackSize(input.getStackSize() - accepted);
    }

    @Override
    public IAEItemStack extractItems(IAEItemStack request, Actionable mode, BaseActionSource source) {
        if (request == null || request.getStackSize() <= 0 || !StorageHandler.INSTANCE.active(tag, contents))
            return null;
        synchronized (contents) {
            long amount = Math.min(contents.amountOf(request), request.getStackSize());
            if (amount == 0) return null;
            if (mode == Actionable.MODULATE) {
                if (!StorageHandler.INSTANCE.change(stack, contents, request, -amount)) return null;
                changed(0);
            }
            return request.empty()
                .setStackSize(amount);
        }
    }

    private void changed(long inserted) {
        if (inserted > 0) {
            try {
                onStored.accept(stack, inserted);
            } catch (RuntimeException e) {
                AppliedTiC.LOG.error("Failed to award cell experience after storing {} items", inserted, e);
            }
        }
        notifyHost();
    }

    private void notifyHost() {
        if (host == null) return;
        try {
            host.saveChanges(this);
        } catch (RuntimeException e) {
            AppliedTiC.LOG.error("Failed to notify the host after updating its cell", e);
        }
    }

    @Override
    public IItemList<IAEItemStack> getAvailableItems(IItemList<IAEItemStack> out, int iteration) {
        return getAvailableItems(out, iteration, Optional.empty());
    }

    @Override
    public IItemList<IAEItemStack> getAvailableItems(IItemList<IAEItemStack> out, int iteration,
        Optional<Predicate<IAEItemStack>> filter) {
        var predicate = filter.orElse(_ -> true);
        if (server) {
            if (StorageHandler.INSTANCE.active(tag, contents)) contents.collect(out, predicate);
        } else {
            CellPreview.collect(tag, out, predicate);
        }
        return out;
    }

    @Override
    public IAEItemStack getAvailableItem(@Nonnull IAEItemStack request, int iteration) {
        if (!server) return ICellInventory.super.getAvailableItem(request, iteration);
        if (!StorageHandler.INSTANCE.active(tag, contents)) return null;
        long amount = contents.amountOf(request);
        return amount > 0 ? request.empty()
            .setStackSize(amount) : null;
    }

    @Override
    @Nonnull
    public IAEStackType<IAEItemStack> getStackType() {
        return ITEM_STACK_TYPE;
    }

    @Override
    public ItemStack getItemStack() {
        return stack;
    }

    @Override
    public double getIdleDrain() {
        return stats.idleDrain();
    }

    @Override
    public FuzzyMode getFuzzyMode() {
        return cell.getFuzzyMode(stack);
    }

    @Override
    public boolean isDistribution() {
        return cards.contains(Upgrades.DISTRIBUTION);
    }

    @Override
    public boolean isOverflow() {
        return cards.contains(Upgrades.VOID_OVERFLOW);
    }

    @Override
    public String getOreFilter() {
        return cell.getOreFilter(stack);
    }

    @Override
    public IAEStackInventory getConfigAEInventory() {
        return config;
    }

    @Override
    public IInventory getUpgradesInventory() {
        return upgrades;
    }

    @Override
    public int getBytesPerType() {
        return stats.bytesPerType();
    }

    @Override
    public long getTotalBytes() {
        return stats.bytes();
    }

    @Override
    public long getUsedBytes() {
        return stats.usedBytes(getStoredItemCount(), getStoredItemTypes());
    }

    @Override
    public long getFreeBytes() {
        return Math.max(0, getTotalBytes() - getUsedBytes());
    }

    @Override
    public long getTotalItemTypes() {
        return typeLimit;
    }

    @Override
    public long getStoredItemCount() {
        return contents == null ? Math.max(0, tag.getLong("ic")) : contents.count();
    }

    @Override
    public long getStoredItemTypes() {
        return contents == null ? CellStats.storedTypes(tag) : contents.types();
    }

    @Override
    public long getRemainingItemTypes() {
        if (!canHoldNewItem()) return 0;
        long space = stats.capacity(getStoredItemTypes()) - getStoredItemCount();
        long slots = typeLimit - getStoredItemTypes();
        // Each new type needs its index and at least one item, even in a partially occupied byte.
        long byStorage = space / (1L + stats.bytesPerType() * (long) stats.itemsPerByte());
        return Math.clamp(Math.min(slots, byStorage), 0L, getRemainingItemCount());
    }

    @Override
    public boolean canHoldNewItem() {
        return (!server || StorageHandler.INSTANCE.active(tag, contents)) && spaceFor(0, isDistribution()) > 0;
    }

    private long spaceFor(long current, boolean distribute) {
        long types = getStoredItemTypes();
        if (current == 0) {
            if (types >= typeLimit) return 0;
            types++;
        }
        long space = Math.min(itemLimit, stats.capacity(types)) - getStoredItemCount();
        return Math.max(0, distribute ? Math.min(space, distributionLimit - current) : space);
    }

    @Override
    public long getRemainingItemCount() {
        if (server && !StorageHandler.INSTANCE.active(tag, contents)) return 0;
        long types = getStoredItemTypes();
        long count = getStoredItemCount();
        long space = Math.max(0, Math.min(itemLimit, stats.capacity(types)) - count);
        if (!isDistribution() || space == 0) return space;
        if (distributionLimit == 0) return 0;

        // A newly installed card can leave some slots above their share. Those slots cannot absorb more.
        long available = server ? contents.remainingInSlots(distributionLimit)
            : CellPreview.remainingInSlots(tag, distributionLimit);
        while (available < space && types < typeLimit) {
            long withIndex = stats.capacity(++types) - count;
            if (withIndex <= available) break;
            available = Math.min(available + distributionLimit, withIndex);
        }
        return Math.min(space, available);
    }

    @Override
    public long getRemainingItemsCountDist(IAEItemStack item) {
        if (server && !StorageHandler.INSTANCE.active(tag, contents)) return 0;
        if (item == null) return spaceFor(0, true);
        if (server) return spaceFor(contents.amountOf(item), true);
        var stored = getAvailableItem(item, IterationCounter.fetchNewId());
        return spaceFor(stored == null ? 0 : stored.getStackSize(), true);
    }

    @Override
    public int getUnusedItemCount() {
        return (int) ((stats.itemsPerByte() - getStoredItemCount() % stats.itemsPerByte()) % stats.itemsPerByte());
    }

    @Override
    public int getStatusForCell() {
        if (server && !StorageHandler.INSTANCE.active(tag, contents)) return 4;
        if (getStoredItemCount() == 0) return canHoldNewItem() ? 1 : 4;
        if (canHoldNewItem()) return 2;
        return getRemainingItemCount() > 0 ? 3 : 4;
    }
}
