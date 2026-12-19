package com.circulation.applied_tic.mixins.tic;

import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.circulation.applied_tic.items.TiCStorageCell;

import tconstruct.library.modifier.IModifyable;
import tconstruct.tools.logic.ToolStationLogic;

@Mixin(ToolStationLogic.class)
public abstract class MixinToolStationLogic implements IInventory {

    @Inject(method = "tryRenameTool", at = @At("HEAD"), cancellable = true, remap = false)
    private void appliedTiC$guardRename(ItemStack output, String name, CallbackInfoReturnable<ItemStack> callback) {
        if (output != null) return;
        var tool = getStackInSlot(1);
        if (tool == null || !(tool.getItem() instanceof IModifyable)) return;

        // A failed modification can fall back to a rename that consumes every ingredient.
        // The station uses slots 2 and 3. The forge also uses slot 4, leaving slot 5 unused.
        boolean cell = tool.getItem() instanceof TiCStorageCell;
        int end = Math.min(getSizeInventory(), 5);
        for (int slot = 2; slot < end; slot++) {
            var ingredient = getStackInSlot(slot);
            if (ingredient == null || ingredient.getItem() == Items.name_tag) continue;
            if (cell || ingredient.getItem() instanceof TiCStorageCell) {
                callback.setReturnValue(null);
                return;
            }
        }
    }
}
