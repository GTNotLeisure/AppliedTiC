package com.circulation.applied_tic.mixins.tic;

import static org.objectweb.asm.Opcodes.GETSTATIC;

import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import tconstruct.library.client.StencilGuiElement;
import tconstruct.tools.gui.GuiButtonStencil;

@Mixin(GuiButtonStencil.class)
public abstract class MixinGuiButtonStencil {

    @Shadow(remap = false)
    public StencilGuiElement element;

    @Unique
    private ResourceLocation appliedTiC$texture;

    // The upstream static background otherwise gives every stencil the last button's texture atlas.
    @ModifyExpressionValue(
        method = "drawButton",
        at = @At(
            value = "FIELD",
            target = "Ltconstruct/tools/gui/GuiButtonStencil;background:Lnet/minecraft/util/ResourceLocation;",
            opcode = GETSTATIC,
            remap = false))
    private ResourceLocation appliedTiC$stencilTexture(ResourceLocation original) {
        if (appliedTiC$texture == null) appliedTiC$texture = new ResourceLocation(element.domain, element.texture);
        return appliedTiC$texture;
    }
}
