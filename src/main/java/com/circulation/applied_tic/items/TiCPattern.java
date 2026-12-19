package com.circulation.applied_tic.items;

import java.util.List;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import tconstruct.tools.items.Pattern;

public class TiCPattern extends Pattern {

    public static final int HOUSING = 0;
    public static final int CORE = 1;
    public static final int COMPONENT = 2;
    public static final int FIRST_STENCIL = 704;
    private static final String[] NAMES = { "housing", "core", "part" };
    private static final String[] CASTS = { "housing", "core" };

    private final boolean cast;

    public TiCPattern(boolean cast) {
        super(
            cast ? CASTS : NAMES,
            cast ? new String[] { "cast_housing", "cast_core" }
                : new String[] { "pattern_housing", "pattern_core", "pattern_part" },
            "patterns/");
        this.cast = cast;
        setUnlocalizedName(cast ? "applied_tic.cast" : "pattern");
    }

    @Override
    public int getPatternCost(ItemStack stack) {
        return switch (stack.getItemDamage()) {
            case HOUSING -> 4;
            case CORE -> 2;
            default -> 0;
        };
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> lines, boolean advanced) {
        if (!cast && stack.getItemDamage() == COMPONENT) {
            lines.add(StatCollector.translateToLocal("applied_tic.inscriber"));
        } else {
            super.addInformation(stack, player, lines, advanced);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void getSubItems(Item item, CreativeTabs tab, List list) {
        int count = cast ? CASTS.length : NAMES.length;
        for (int i = 0; i < count; i++) list.add(new ItemStack(item, 1, i));
    }
}
