package com.circulation.applied_tic.mixins.tic;

import static org.objectweb.asm.Opcodes.GETSTATIC;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.circulation.applied_tic.AppliedTiC;
import com.circulation.applied_tic.client.CellDisplay;
import com.circulation.applied_tic.items.TiCStorageCell;
import com.circulation.applied_tic.proxy.ClientProxy;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import tconstruct.tools.gui.GuiButtonTool;
import tconstruct.tools.gui.ToolStationGui;

@Mixin(ToolStationGui.class)
public abstract class MixinToolStationGui extends GuiScreen {

    @Shadow(remap = false)
    public int selectedButton;

    @Unique
    private static final ResourceLocation appliedTiC$icons = new ResourceLocation(AppliedTiC.MODID, ClientProxy.ICONS);

    @ModifyExpressionValue(
        method = "drawGuiContainerBackgroundLayer",
        at = @At(
            value = "FIELD",
            target = "Ltconstruct/tools/gui/ToolStationGui;icons:Lnet/minecraft/util/ResourceLocation;",
            opcode = GETSTATIC,
            remap = false))
    private ResourceLocation appliedTiC$slotIcons(ResourceLocation original) {
        if (selectedButton >= 0 && selectedButton < buttonList.size()
            && buttonList.get(selectedButton) instanceof GuiButtonTool button
            && AppliedTiC.MODID.equals(button.element.domain)) return appliedTiC$icons;
        return original;
    }

    @WrapOperation(
        method = "drawGuiContainerForegroundLayer",
        at = @At(
            value = "INVOKE",
            target = "Ltconstruct/tools/gui/ToolStationGuiHelper;drawToolStats(Lnet/minecraft/item/ItemStack;II)V",
            remap = false))
    private void appliedTiC$drawStats(ItemStack stack, int x, int y, Operation<Void> original) {
        if (stack.getItem() instanceof TiCStorageCell) {
            CellDisplay.drawStats(stack, x, y);
        } else {
            original.call(stack, x, y);
        }
    }
}
