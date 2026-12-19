package com.circulation.applied_tic.proxy;

import static com.circulation.applied_tic.items.TiCPattern.COMPONENT;
import static com.circulation.applied_tic.items.TiCPattern.FIRST_STENCIL;
import static com.circulation.applied_tic.items.TiCPattern.HOUSING;

import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

import com.circulation.applied_tic.AppliedTiC;
import com.circulation.applied_tic.items.StoragePart;
import com.circulation.applied_tic.registry.ItemRegistry;

import cpw.mods.fml.common.event.FMLLoadCompleteEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import tconstruct.client.FlexibleToolRenderer;
import tconstruct.library.client.TConstructClientRegistry;

public class ClientProxy extends CommonProxy {

    public static final String ICONS = "textures/gui/icons.png";

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        MinecraftForgeClient.registerItemRenderer(ItemRegistry.itemCell, new FlexibleToolRenderer());
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override
    public void loadComplete(FMLLoadCompleteEvent event) {
        super.loadComplete(event);
        for (int meta = HOUSING; meta <= COMPONENT; meta++) {
            TConstructClientRegistry.addStencilButton(meta + 1, 0, FIRST_STENCIL + meta, AppliedTiC.MODID, ICONS);
        }
        TConstructClientRegistry.addTierTwoButton(
            7,
            0,
            0,
            new int[] { 1, 2, 3, 13 },
            new int[] { 0, 0, 0, 13 },
            "tool.ticstoragecell",
            "tool.ticstoragecell.desc",
            AppliedTiC.MODID,
            ICONS);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void keepCellTooltip(ItemTooltipEvent event) {
        if (event.itemStack == null) return;
        var item = event.itemStack.getItem();
        if (item == ItemRegistry.itemCell || item instanceof StoragePart) {
            // Mining stats and Iguana's part replacement hints do not apply to storage parts.
            event.setResult(Event.Result.DENY);
        }
    }
}
