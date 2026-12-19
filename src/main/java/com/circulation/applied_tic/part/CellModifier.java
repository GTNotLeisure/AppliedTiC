package com.circulation.applied_tic.part;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;

import com.circulation.applied_tic.items.TiCStorageCell;

import appeng.api.definitions.IItemDefinition;
import appeng.api.definitions.IMaterials;
import tconstruct.library.crafting.ModifyBuilder;
import tconstruct.library.modifier.IModifyable;
import tconstruct.library.modifier.ItemModifier;

public class CellModifier extends ItemModifier {

    public static final Upgrade INDEXING = new Upgrade("CellIndexing", 2, EnumChatFormatting.AQUA.toString());
    public static final Upgrade COMPRESSION = new Upgrade("CellCompression", 2, EnumChatFormatting.GREEN.toString());
    public static final Upgrade EFFICIENCY = new Upgrade("CellEfficiency", 2, EnumChatFormatting.YELLOW.toString());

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
        return stack.getItem() instanceof TiCStorageCell cell && stack.hasTagCompound()
            && super.canModify(stack, recipe)
            && upgrade.level(getModifierTag(stack)) < upgrade.limit()
            && cell.isStorageCell(stack);
    }

    @Override
    public void addMatchingEffect(ItemStack input) {
        // Cell upgrades have no weapon or mining effect texture.
    }

    @Override
    public void modify(ItemStack[] recipe, ItemStack input) {
        var tag = getModifierTag(input);
        int next = upgrade.level(tag) + 1;
        tag.setInteger(key, next);
        tag.setInteger("Modifiers", tag.getInteger("Modifiers") - 1);
        updateModifierTip(tag, upgrade.color() + upgrade.key() + " (" + next + "/" + upgrade.limit() + ")");
    }

    private void updateModifierTip(NBTTagCompound tag, String tip) {
        String prefix = upgrade.color() + upgrade.key();
        int tipNum = 1;
        while (tag.hasKey("Tooltip" + tipNum)) {
            String modTip = tag.getString("ModifierTip" + tipNum);
            if (modTip.startsWith(prefix)) {
                tag.setString("ModifierTip" + tipNum, tip);
                return;
            }
            tipNum++;
        }
        tag.setString("Tooltip" + tipNum, "");
        tag.setString("ModifierTip" + tipNum, tip);
    }

    public record Upgrade(String key, int limit, String color) {

        public int level(NBTTagCompound tag) {
            return Math.clamp(tag.getInteger(key), 0, limit);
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
