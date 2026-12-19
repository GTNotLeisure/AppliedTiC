package com.circulation.applied_tic.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

import net.minecraft.item.ItemStack;

import com.circulation.applied_tic.items.TiCPattern;
import com.circulation.applied_tic.part.MEPartMaterial;
import com.circulation.applied_tic.registry.ItemRegistry;

import iguanaman.iguanatweakstconstruct.IguanaTweaksTConstruct;
import iguanaman.iguanatweakstconstruct.reference.Reference;
import iguanaman.iguanatweakstconstruct.restriction.RestrictionHelper;
import mantle.utils.ItemMetaWrapper;
import tconstruct.library.TConstructRegistry;
import tconstruct.library.tools.ToolMaterial;

public class IguanaMaterials {

    private IguanaMaterials() {}

    public static boolean enabled() {
        return IguanaTweaksTConstruct.pulsar.isPulseLoaded(Reference.PULSE_RESTRICTIONS);
    }

    public static IntPredicate inherit(ItemStack original, ItemStack target) {
        var allowed = RestrictionHelper.getPatternMaterials(original);
        var materials = allowed == null ? List.<ToolMaterial>of() : allowed;
        RestrictionHelper.patternMaterialLookup.put(new ItemMetaWrapper(target), new ArrayList<>(materials));
        return id -> materials.contains(TConstructRegistry.getMaterial(id));
    }

    public static void registerComponents() {
        var stencil = new ItemStack(ItemRegistry.pattern, 1, TiCPattern.COMPONENT);
        RestrictionHelper.patternCustomMaterialLookup
            .put(new ItemMetaWrapper(stencil), new ArrayList<>(MEPartMaterial.all()));
    }
}
