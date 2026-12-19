package com.circulation.applied_tic.compat;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import com.circulation.applied_tic.items.TiCPattern;
import com.circulation.applied_tic.registry.ItemRegistry;
import com.gtnewhorizon.gtnhlib.item.ItemStackNBT;

import cpw.mods.fml.common.registry.GameRegistry;
import tconstruct.library.TConstructRegistry;
import tconstruct.library.util.IToolPart;

public class GregPartRecipe extends ShapelessOreRecipe {

    private final int material;

    private GregPartRecipe(ItemStack output, Object... recipe) {
        super(output, recipe);
        material = output.getItemDamage();
    }

    public static void register() {
        var head = GameRegistry.findItem("TGregworks", "tGregToolPartPickaxeHead");
        if (!(head instanceof IToolPart part)) return;

        var shellPattern = new ItemStack(ItemRegistry.pattern, 1, TiCPattern.HOUSING);
        var corePattern = new ItemStack(ItemRegistry.pattern, 1, TiCPattern.CORE);
        TConstructRegistry.toolMaterials.forEach((id, toolMaterial) -> {
            if (id <= 0) return;
            var input = new ItemStack(head, 1, id);
            ItemStackNBT.setString(input, "material", toolMaterial.name());
            if (part.getMaterialID(input) != id) return;
            GameRegistry
                .addRecipe(new GregPartRecipe(ItemRegistry.housing.registerMaterial(id), shellPattern, input, input));
            GameRegistry.addRecipe(new GregPartRecipe(ItemRegistry.core.registerMaterial(id), corePattern, input));
        });
    }

    @Override
    public boolean matches(InventoryCrafting grid, World world) {
        if (!super.matches(grid, world)) return false;
        // TGregworks resolves material by NBT even if two heads have identical metadata.
        for (int i = 0; i < grid.getSizeInventory(); i++) {
            var stack = grid.getStackInSlot(i);
            if (stack != null && stack.getItem() instanceof IToolPart part
                && (!stack.hasTagCompound() || part.getMaterialID(stack) != material)) return false;
        }
        return true;
    }
}
