package com.circulation.applied_tic.items;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;

import com.circulation.applied_tic.AppliedTiC;
import com.circulation.applied_tic.part.MEPartMaterial;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import tconstruct.library.TConstructRegistry;
import tconstruct.library.tools.DynamicToolPart;

public class StoragePart extends DynamicToolPart {

    private final Set<Integer> materials = new TreeSet<>();

    public StoragePart(String name, boolean component) {
        super("_me_cell_" + name, "applied_tic." + name, AppliedTiC.MODID, component ? MEPartMaterial.class : null);
    }

    public ItemStack registerMaterial(int id) {
        materials.add(id);
        return new ItemStack(this, 1, id);
    }

    @Override
    public int getMaterialID(ItemStack stack) {
        int id = stack.getItemDamage();
        return materials.contains(id) ? id : -1;
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        int id = getMaterialID(stack);
        if (id < 0) return StatCollector.translateToLocal("applied_tic.unknown_part");
        if (customMaterialClass != null) {
            return StatCollector.translateToLocalFormatted(
                "applied_tic.component",
                MEPartMaterial.getMaterial(id)
                    .kilobytes());
        }
        return StatCollector.translateToLocal("toolpart." + partName)
            .replace(
                "%%material",
                TConstructRegistry.getMaterial(id)
                    .prefixName());
    }

    @Override
    @SuppressWarnings("unchecked")
    public void getSubItems(Item item, CreativeTabs tab, List list) {
        for (int id : materials) list.add(new ItemStack(item, 1, id));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        defaultIcon = register.registerIcon(AppliedTiC.MODID + ":parts/" + texture);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconFromDamage(int meta) {
        return defaultIcon;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getColorFromItemStack(ItemStack stack, int pass) {
        int id = getMaterialID(stack);
        if (id < 0) return 0xFFFFFFFF;
        if (customMaterialClass != null) return MEPartMaterial.getMaterial(id).color;
        return TConstructRegistry.getMaterial(id)
            .primaryColor();
    }
}
