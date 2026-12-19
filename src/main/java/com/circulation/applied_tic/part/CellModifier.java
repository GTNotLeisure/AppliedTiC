package com.circulation.applied_tic.part;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.circulation.applied_tic.items.TiCStorageCell;

import appeng.api.definitions.IItemDefinition;
import appeng.api.definitions.IMaterials;
import tconstruct.library.crafting.ModifyBuilder;
import tconstruct.library.modifier.IModifyable;
import tconstruct.library.modifier.ItemModifier;

public class CellModifier extends ItemModifier {

    public static final Upgrade INDEXING = new Upgrade("CellIndexing", 2);
    public static final Upgrade COMPRESSION = new Upgrade("CellCompression", 2);
    public static final Upgrade EFFICIENCY = new Upgrade("CellEfficiency", 2);

    private final Upgrade upgrade;

    private CellModifier(Upgrade upgrade, ItemStack processor, ItemStack ingredient) {
        super(new ItemStack[] { processor, ingredient }, 0, upgrade.key());
        this.upgrade = upgrade;
    }

    public static void register(IMaterials materials) {
        INDEXING.register(materials.calcProcessor(), materials.cell1kPart());
        COMPRESSION.register(materials.engProcessor(), materials.cell4kPart());
        EFFICIENCY.register(materials.logicProcessor(), materials.fluixPearl());
    }

    @Override
    public boolean validType(IModifyable item) {
        return item instanceof TiCStorageCell;
    }

    @Override
    protected boolean canModify(ItemStack stack, ItemStack[] recipe) {
        return stack.getItem() instanceof TiCStorageCell && stack.hasTagCompound()
            && super.canModify(stack, recipe)
            && upgrade.level(getModifierTag(stack)) < upgrade.limit();
    }

    @Override
    public void addMatchingEffect(ItemStack input) {
        // Cell upgrades have no weapon or mining effect texture.
    }

    @Override
    public void modify(ItemStack[] recipe, ItemStack input) {
        var tag = getModifierTag(input);
        tag.setInteger(key, upgrade.level(tag) + 1);
        tag.setInteger("Modifiers", tag.getInteger("Modifiers") - 1);
    }

    public record Upgrade(String key, int limit) {

        public int level(NBTTagCompound tag) {
            return Math.min(limit, Math.max(0, tag.getInteger(key)));
        }

        private void register(IItemDefinition processor, IItemDefinition ingredient) {
            for (var first : processor.maybeStack(1)
                .asSet()) {
                for (var second : ingredient.maybeStack(1)
                    .asSet()) {
                    ModifyBuilder.registerModifier(new CellModifier(this, first, second));
                }
            }
        }
    }
}
