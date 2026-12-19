package com.circulation.applied_tic.registry;

import com.circulation.applied_tic.items.StoragePart;
import com.circulation.applied_tic.items.TiCPattern;
import com.circulation.applied_tic.items.TiCStorageCell;

import cpw.mods.fml.common.registry.GameRegistry;

public class ItemRegistry {

    public static final TiCStorageCell itemCell = new TiCStorageCell();
    public static final TiCPattern pattern = new TiCPattern(false);
    public static final TiCPattern cast = new TiCPattern(true);
    public static final StoragePart housing = new StoragePart("housing", false);
    public static final StoragePart core = new StoragePart("core", false);
    public static final StoragePart part = new StoragePart("part", true);

    private ItemRegistry() {}

    public static void preInit() {
        GameRegistry.registerItem(itemCell, "item_cell");
        GameRegistry.registerItem(pattern, "pattern");
        GameRegistry.registerItem(cast, "cast");
        GameRegistry.registerItem(housing, "me_cell_housing");
        GameRegistry.registerItem(core, "me_cell_core");
        GameRegistry.registerItem(part, "me_cell_part");
    }
}
