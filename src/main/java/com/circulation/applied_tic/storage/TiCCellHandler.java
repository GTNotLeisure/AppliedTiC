package com.circulation.applied_tic.storage;

import static appeng.util.item.AEItemStackType.ITEM_STACK_TYPE;

import java.util.List;
import java.util.function.ObjLongConsumer;

import net.minecraft.item.ItemStack;

import com.circulation.applied_tic.items.TiCStorageCell;

import appeng.api.storage.ISaveProvider;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStackType;
import appeng.core.features.registries.entries.BasicCellHandler;
import appeng.me.storage.ItemCellInventoryHandler;
import appeng.util.prioitylist.OreFilteredList;

public class TiCCellHandler extends BasicCellHandler {

    private final ObjLongConsumer<ItemStack> onStored;

    public TiCCellHandler(ObjLongConsumer<ItemStack> onStored) {
        this.onStored = onStored;
    }

    @Override
    public boolean isCell(ItemStack stack) {
        return stack != null && stack.getItem() instanceof TiCStorageCell cell && cell.isStorageCell(stack);
    }

    @Override
    public ItemCellInventoryHandler getCellInventory(ItemStack stack, ISaveProvider host, IAEStackType<?> type) {
        if (type != ITEM_STACK_TYPE || !isCell(stack)) return null;
        return new ItemCellInventoryHandler(new TiCCellInventory(stack, host, onStored)) {

            @Override
            protected void setOreFilteredList(String filter) {
                setPartitionList(new CellOreFilter(filter));
            }
        };
    }

    private static class CellOreFilter extends OreFilteredList {

        private CellOreFilter(String filter) {
            super(filter);
        }

        @Override
        public Iterable<IAEItemStack> getItems() {
            // NEI and AE2 enumerate explicit partitions. An ore predicate has no fixed entries.
            return List.of();
        }
    }
}
