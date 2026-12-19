package com.circulation.applied_tic.mixins.tic;

import net.minecraft.client.gui.GuiScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import tconstruct.tools.gui.GuiButtonStencil;
import tconstruct.tools.gui.StencilTableGui;

@Mixin(StencilTableGui.class)
public abstract class MixinStencilTableGui extends GuiScreen {

    // Registry IDs are sparse. The GUI restores its selection by button index.
    @ModifyExpressionValue(
        method = "initGui",
        at = @At(
            value = "INVOKE",
            target = "Ltconstruct/library/crafting/StencilBuilder;getId(Lnet/minecraft/item/ItemStack;)I",
            remap = false))
    private int appliedTiC$buttonIndex(int stencilId) {
        for (int i = 0; i < buttonList.size(); i++) {
            if (buttonList.get(i) instanceof GuiButtonStencil button && button.element.stencilIndex == stencilId)
                return i;
        }
        return -1;
    }
}
