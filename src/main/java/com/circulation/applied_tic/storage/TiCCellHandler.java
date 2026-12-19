package com.circulation.applied_tic.storage;

import static appeng.util.item.AEItemStackType.ITEM_STACK_TYPE;

import java.util.function.ObjLongConsumer;

import net.minecraft.item.ItemStack;

import com.circulation.applied_tic.items.TiCStorageCell;

import appeng.api.storage.ISaveProvider;
import appeng.api.storage.data.IAEStackType;
import appeng.core.features.registries.entries.BasicCellHandler;
import appeng.me.storage.ItemCellInventoryHandler;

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
        return new ItemCellInventoryHandler(new TiCCellInventory(stack, host, onStored));
    }
}
