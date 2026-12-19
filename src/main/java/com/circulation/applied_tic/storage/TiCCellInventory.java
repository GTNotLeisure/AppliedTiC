package com.circulation.applied_tic.storage;

import static appeng.util.item.AEItemStackType.ITEM_STACK_TYPE;

import java.util.EnumSet;
import java.util.Optional;
import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;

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
        this.onStored = onStored;
        this.stack = stack;
        this.cell = (TiCStorageCell) stack.getItem();
        this.host = host;
        tag = stack.getTagCompound();
        stats = CellStats.of(stack);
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
        if (contents != null && StorageHandler.INSTANCE.sync(tag, contents)) notifyHost();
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
        if (newType && !canHoldNewItem()) return input;

        long space = remaining(getStoredItemTypes() + (newType ? 1 : 0));
        if (isDistribution()) space = Math.min(space, Math.max(0, distributionLimit - current));
        long accepted = Math.min(space, input.getStackSize());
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
        if (StorageHandler.INSTANCE.active(tag, contents)) contents.collect(out, filter);
        return out;
    }

    @Override
    public IAEItemStack getAvailableItem(IAEItemStack request, int iteration) {
        if (!StorageHandler.INSTANCE.active(tag, contents)) return null;
        long amount = contents.amountOf(request);
        return amount > 0 ? request.empty()
            .setStackSize(amount) : null;
    }

    @Override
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
        return Math.max(0, Math.min(getRemainingItemCount(), Math.min(slots, byStorage)));
    }

    @Override
    public boolean canHoldNewItem() {
        return (!server || StorageHandler.INSTANCE.active(tag, contents)) && getStoredItemTypes() < typeLimit
            && remaining(getStoredItemTypes() + 1) > 0
            && (!isDistribution() || distributionLimit > 0);
    }

    private long remaining(long types) {
        return Math.max(0, Math.min(itemLimit, stats.capacity(types)) - getStoredItemCount());
    }

    @Override
    public long getRemainingItemCount() {
        return remaining(getStoredItemTypes());
    }

    @Override
    public long getRemainingItemsCountDist(IAEItemStack item) {
        long current = item == null || contents == null ? 0 : contents.amountOf(item);
        if (current == 0 && !canHoldNewItem()) return 0;
        long total = remaining(getStoredItemTypes() + (current == 0 ? 1 : 0));
        return Math.min(total, Math.max(0, distributionLimit - current));
    }

    @Override
    public int getUnusedItemCount() {
        return (int) ((stats.itemsPerByte() - getStoredItemCount() % stats.itemsPerByte()) % stats.itemsPerByte());
    }

    @Override
    public int getStatusForCell() {
        if (server && !StorageHandler.INSTANCE.active(tag, contents)) return 4;
        if (getStoredItemCount() == 0) return 1;
        if (canHoldNewItem()) return 2;
        return getRemainingItemCount() > 0 ? 3 : 4;
    }
}
