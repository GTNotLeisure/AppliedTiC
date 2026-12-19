package com.circulation.applied_tic.proxy;

import java.util.List;
import java.util.function.ObjLongConsumer;

import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;

import com.circulation.applied_tic.compat.IguanaExperience;
import com.circulation.applied_tic.handler.StorageHandler;
import com.circulation.applied_tic.registry.CellRecipes;
import com.circulation.applied_tic.registry.ItemRegistry;
import com.circulation.applied_tic.storage.TiCCellHandler;

import appeng.api.AEApi;
import appeng.api.config.Upgrades;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLLoadCompleteEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        ItemRegistry.preInit();
        MinecraftForge.EVENT_BUS.register(StorageHandler.INSTANCE);
    }

    public void init(FMLInitializationEvent event) {
        CellRecipes.registerPatterns();
        CellRecipes.registerComponents();
        ObjLongConsumer<ItemStack> experience = Loader.isModLoaded("IguanaTweaksTConstruct") ? new IguanaExperience()
            : (_, _) -> {};
        AEApi.instance()
            .registries()
            .cell()
            .addCellHandler(new TiCCellHandler(experience));
        for (var upgrade : List.of(
            Upgrades.FUZZY,
            Upgrades.INVERTER,
            Upgrades.ORE_FILTER,
            Upgrades.STICKY,
            Upgrades.VOID_OVERFLOW,
            Upgrades.DISTRIBUTION)) {
            upgrade.registerItem(new ItemStack(ItemRegistry.itemCell), 1);
        }
    }

    public void loadComplete(FMLLoadCompleteEvent event) {
        // Iguana populates its material restrictions during post-init with an after-all dependency.
        CellRecipes.registerParts();
    }
}
