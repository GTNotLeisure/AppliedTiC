package com.circulation.applied_tic;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.circulation.applied_tic.handler.StorageHandler;
import com.circulation.applied_tic.proxy.CommonProxy;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLLoadCompleteEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;

@Mod(
    modid = AppliedTiC.MODID,
    version = Tags.VERSION,
    name = "Applied TiC",
    acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "required-after:gtnhlib@[0.11.54,);required-after:TConstruct;required-after:appliedenergistics2")
public class AppliedTiC {

    public static final String MODID = "applied_tic";
    public static final Logger LOG = LogManager.getLogger(MODID);

    @SidedProxy(
        clientSide = "com.circulation.applied_tic.proxy.ClientProxy",
        serverSide = "com.circulation.applied_tic.proxy.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        proxy.preInit(event);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init(event);
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        proxy.loadComplete(event);
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        StorageHandler.INSTANCE.close();
    }
}
