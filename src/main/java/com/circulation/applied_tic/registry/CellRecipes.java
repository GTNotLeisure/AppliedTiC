package com.circulation.applied_tic.registry;

import static com.circulation.applied_tic.items.TiCPattern.COMPONENT;
import static com.circulation.applied_tic.items.TiCPattern.CORE;
import static com.circulation.applied_tic.items.TiCPattern.FIRST_STENCIL;
import static com.circulation.applied_tic.items.TiCPattern.HOUSING;
import static com.circulation.applied_tic.registry.ItemRegistry.cast;
import static com.circulation.applied_tic.registry.ItemRegistry.core;
import static com.circulation.applied_tic.registry.ItemRegistry.housing;
import static com.circulation.applied_tic.registry.ItemRegistry.itemCell;
import static com.circulation.applied_tic.registry.ItemRegistry.part;
import static com.circulation.applied_tic.registry.ItemRegistry.pattern;

import java.util.List;
import java.util.function.IntPredicate;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.circulation.applied_tic.compat.GregPartRecipe;
import com.circulation.applied_tic.compat.IguanaMaterials;
import com.circulation.applied_tic.items.StoragePart;
import com.circulation.applied_tic.part.CellModifier;
import com.circulation.applied_tic.part.MEPartMaterial;

import appeng.api.AEApi;
import appeng.api.definitions.IItemDefinition;
import appeng.api.features.InscriberProcessType;
import cpw.mods.fml.common.Loader;
import tconstruct.library.TConstructRegistry;
import tconstruct.library.crafting.PatternBuilder;
import tconstruct.library.crafting.StencilBuilder;
import tconstruct.smeltery.TinkerSmeltery;
import tconstruct.tools.TinkerTools;

public class CellRecipes {

    private CellRecipes() {}

    public static void registerPatterns() {
        PatternBuilder.instance.addToolPattern(pattern);
        for (int meta = HOUSING; meta <= COMPONENT; meta++) {
            StencilBuilder.registerStencil(FIRST_STENCIL + meta, pattern, meta);
        }
        TConstructRegistry.addItemToDirectory("TiC Storage Cell", itemCell);
        TConstructRegistry.addToolRecipe(itemCell, housing, core, part);
    }

    public static void registerComponents() {
        var materials = AEApi.instance()
            .definitions()
            .materials();
        // Metadata is persisted in both standalone parts and assembled tools. Disabled tiers must leave gaps.
        // Scale close to the fourfold increase in component cost, with a discount for stronger late-game materials.
        component(704, 1, 1, 0xFFFF8056, materials.cell1kPart());
        component(705, 4, 4, 0xFFFFEA60, materials.cell4kPart());
        component(706, 16, 15, 0xFF72F56B, materials.cell16kPart());
        component(707, 64, 56, 0xFF51F7EF, materials.cell64kPart());
        component(708, 256, 208, 0xFF6CB8FF, materials.cell256kPart());
        component(709, 1024, 768, 0xFFB195FF, materials.cell1024kPart());
        component(710, 4096, 2816, 0xFFFF91D7, materials.cell4096kPart());
        component(711, 16384, 10240, 0xFFF5FAFF, materials.cell16384kPart());
        CellModifier.register(materials);
    }

    private static void component(int id, int kilobytes, int multiplier, int color, IItemDefinition component) {
        var input = component.maybeStack(1)
            .orNull();
        if (input == null) return;
        var material = MEPartMaterial.register(id, kilobytes, multiplier, color, input, part);
        part.registerMaterial(id);
        var inscriber = AEApi.instance()
            .registries()
            .inscriber();
        inscriber.addRecipe(
            inscriber.builder()
                .withProcessType(InscriberProcessType.Inscribe)
                .withInputs(List.of(input))
                .withTopOptional(new ItemStack(pattern, 1, COMPONENT))
                .withOutput(material.craftingItem.copy())
                .build());
    }

    public static void registerParts() {
        boolean restricted = Loader.isModLoaded("IguanaTweaksTConstruct") && IguanaMaterials.enabled();
        if (restricted) IguanaMaterials.registerComponents();
        registerPart(housing, HOUSING, restricted);
        registerPart(core, CORE, restricted);
        GregPartRecipe.register();
    }

    private static void registerPart(StoragePart output, int meta, boolean restricted) {
        IntPredicate canShape = restricted
            ? IguanaMaterials.inherit(new ItemStack(TinkerTools.woodPattern, 1, 2), new ItemStack(pattern, 1, meta))
            : id -> true;
        for (int id : TConstructRegistry.toolMaterials.keySet()) {
            if (canShape.test(id) && TConstructRegistry.getPartMapping(TinkerTools.woodPattern, 2, id) != null) {
                TConstructRegistry.addPartMapping(pattern, meta, id, output.registerMaterial(id));
            }
        }

        var table = TConstructRegistry.getTableCasting();
        if (table == null || TinkerSmeltery.metalPattern == null) return;
        var mold = new ItemStack(cast, 1, meta);
        IntPredicate canCast = restricted
            ? IguanaMaterials.inherit(new ItemStack(TinkerSmeltery.metalPattern, 1, 2), mold)
            : id -> true;
        TinkerSmeltery
            .addMetalPatternCastingTableRecipe(table, mold, new ItemStack(output, 1, OreDictionary.WILDCARD_VALUE), 50);

        // A pickaxe head costs one ingot. Mirror the fluids, quantities and cooling times enabled by the pack.
        for (var recipe : List.copyOf(table.getCastingRecipes())) {
            if (recipe.output.getItem() != TinkerTools.pickaxeHead || recipe.cast == null
                || recipe.cast.getItem() != TinkerSmeltery.metalPattern
                || recipe.consumeCast) continue;
            int id = recipe.output.getItemDamage();
            if (!TConstructRegistry.toolMaterials.containsKey(id) || !canCast.test(id)) continue;
            int amount = recipe.castingMetal.amount * cast.getPatternCost(mold) / 2;
            table.addCastingRecipe(
                output.registerMaterial(id),
                new FluidStack(recipe.castingMetal, amount),
                mold,
                recipe.coolTime);
        }
    }
}
